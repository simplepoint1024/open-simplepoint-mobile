# 原生推送与国产厂商通道架构设计

本文档解决 SimplePoint 移动端最核心的工程挑战之一：**在支持“官方独立 App + 私有化多服务器任意切换”的前提下，安全、合规、高到达率地覆盖 Apple APNs、Google FCM 及华为 HMS / 小米 / OPPO / vivo / 荣耀 5 大国产安卓厂商通道。**

---

## 一、核心矛盾与双模式解耦方案

### 1.1 为什么私有化后端不能直接持有官方 App 推送私钥？
- APNs `.p8` 签名私钥与华为/小米/OPPO/vivo/荣耀的 `AppSecret` 强绑定于 **官方 App 的包名（Bundle ID / Application ID）与签名指纹**。
- 如果将官方私钥分发给每一个开源私有化部署的客户后端，任意私有实例都能伪造官方 App 给全球用户发推送，一旦泄露将导致苹果/厂商封禁整个 App 的推送资质。

### 1.2 后端双模式可插拔 `PushTransport` SPI（Phase 0 已落地）
在 `open-simplepoint-dashboard` 的 `notification` 模块中，已新增 `simpoint_notification_mobile_devices`、`simpoint_notification_mobile_push_outbox`（迁移 `V2__mobile_push_devices.sql`）以及 `MobilePushTransport` SPI，支持三种运行模式无缝切换：

```mermaid
flowchart LR
    subgraph SP["任意私有化 SimplePoint 后端 (notification 模块)"]
        DEL["NotificationDeliveryService<br/>(审批/表单/调度/系统通知)"] -->|"同事务幂等入箱"| OB[("simpoint_notification_mobile_push_outbox<br/>仅存脱敏标题 <=120 码点 + 站内路由")]
        OB --> W["MobilePushOutboxService<br/>(5s 轮询 · 指数退避 · 失效Token自动停用)"]
        W --> SPI{"MobilePushTransport SPI<br/>simplepoint.notification.mobile-push.mode"}
    end

    SPI -->|"mode=RELAY (官方 App 默认)"| RELAY["官方无状态 Push Relay 网关<br/>(零落库 · 持有官方包名私钥)"]
    SPI -->|"mode=DIRECT (政企重打包直连)"| DIRECT["企业自有厂商凭据直连<br/>(不经任何外部中继)"]
    SPI -->|"mode=DISABLED (纯内网)"| NOOP["NoopMobilePushTransport<br/>(退化为前台 SSE + 轮询)"]

    RELAY --> V["APNs · FCM · HMS · 小米 · OPPO · vivo · 荣耀"]
    DIRECT --> V
    V --> APP["SimplePoint Mobile App<br/>按 serverId + tenantId + routePath 切环境回源拉详情"]
```

| 模式 | 适用场景 | 凭据归属 | 外网依赖 |
| --- | --- | --- | --- |
| **`RELAY`（默认）** | 开源/私有化部署 + 官方上架 App 多服务器切换 | 仅官方 `Push Relay` 持有官方包名私钥 | 私有后端仅需单向 HTTPS 出站至 Relay |
| **`DIRECT`** | 金融/政企大客户用自有开发者账号与包名重打包（White-label） | 客户自有后端加密保存自有 APNs/厂商凭据 | 客户后端直连厂商网关，零第三方中继 |
| **`DISABLED`** | 完全断网/纯物理隔离内网部署 | 无需任何推送凭据 | 零外网依赖（前台 SSE + 轮询） |

---

## 二、安全与防泄密硬约束（严守 `FieldScope` 与多租户边界）

1. **推送正文严禁携带受 `FieldScope` 管控的敏感业务值**
   - 后端 `MobilePushOutboxService` 在入箱时**强制丢弃通知正文 `content`**，只保留清洗控制字符后截断至 `120` Unicode 码点的 `sanitizedTitle`（如“待办审批：请处理采购申请”）以及经白名单校验的同站相对路由 `routePath`（仅允许 `/` 开头、禁止 `//` 与外链）。
   - App 收到推送并被用户点击后，再携带有效 `Bearer JWT` + `X-Tenant-Id` 回源向目标服务器请求完整授权详情。即使外部厂商日志记录了推送包，也不会泄露金额、成本、手机号或审批明细。
2. **设备转手防串号机制**
   - `MobilePushDeviceServiceImpl.registerCurrentUserDevice` 在注册新设备令牌时，会自动查找并停用历史上持有同一 `pushToken` 的其他用户绑定，确保同一部测试机或交接手机切换账号后绝不收到前任用户的推送。
3. **登出即时停推 + 失效 Token 自清理**
   - App 登出时先调用 `DELETE /common/notifications/devices/{deviceId}` 停用设备绑定，再调用 `/oauth2/revoke` 吊销会话；
   - 后台投递收到 Relay/厂商返回 HTTP `404`/`410` 或 `{"status":"INVALID_TOKEN"}` 时，自动将该设备标记 `active=false`，杜绝向卸载设备无限重试。
4. **令牌脱敏回显**
   - `GET /common/notifications/devices` 仅返回 `tokenPreview`（如 `hms-...7890`），永不向接口回显完整原始 `pushToken`。

---

## 三、Push Relay HTTP v1 协议规范

后端 `RelayMobilePushTransport` 向 Relay 发起 `POST {relayEndpoint}`：

- **请求头**：
  - `Content-Type: application/json`
  - `Authorization: Bearer <relayApiKey>`（可选共享密钥或按部署签发令牌，防滥用）
  - `X-SimplePoint-Server-Id: <serverId>`
- **请求体（黄金契约见 [`contracts/golden/push-relay-v1.json`](../../contracts/golden/push-relay-v1.json)）**：
  ```json
  {
    "schemaVersion": "1",
    "pushId": "01946890-1234-7abc-8def-000000000001",
    "serverId": "sp-9f86d081884c7d659a2feaa0",
    "tenantId": "tenant-acme",
    "platform": "ANDROID",
    "channel": "HMS",
    "pushToken": "<vendor-device-token>",
    "source": "workflow",
    "priority": "HIGH",
    "title": "待办审批：请处理采购申请",
    "routePath": "/my/todos?task=task-001&instance=inst-001"
  }
  ```
- **响应码语义**：
  - `200/202`（且 body `status != INVALID_TOKEN`）：投递成功，出箱标记 `SENT`；
  - `404` / `410` / `{"status":"INVALID_TOKEN"}`：令牌失效，后端立即停用设备绑定；
  - `429` / `5xx`：瞬时故障，出箱按 `30s -> 60s -> 120s -> 240s -> 300s` 指数退避重试（默认最多 5 次）；
  - 其他 `4xx`：永久错误，标记 `DEAD` 不再重试。

---

## 四、客户端推送通道矩阵与路由策略

### 4.1 通道自动探测优先级（Android `VendorPushAdapter`）
Android 启动完成登录且用户授予 `POST_NOTIFICATIONS` 权限后，按设备 ROM 精准选择唯一最优通道（避免一台手机重复注册多条通道造成双推送）：

| 平台 / ROM | 通道枚举 | 原生 SDK | 离线保活要求与国内合规注意事项 |
| --- | --- | --- | --- |
| **iOS** | `APNS` | Apple `UserNotifications` + APNs HTTP/2 (`.p8`) | 开启 `Push Notifications` Capability；前台横幅与角标由 App 统一协调 |
| **华为 / 鸿蒙** | `HMS` | Huawei Push Kit AAR | 需华为开发者企业认证、上架华为应用市场、申请**通知消息-资讯营销外的“服务与通讯/待办审批”类目**避免限额 |
| **荣耀** | `HONOR` | Honor Push SDK AAR | 独立于华为的新荣耀机型需单独对接荣耀开放平台通道 |
| **小米 / Redmi** | `XIAOMI` | MiPush SDK AAR | 需申请**私信消息通道（`extra.channel_id`）**，否则默认公信通道单日受限流 |
| **OPPO / 一加 / 真我** | `OPPO` | HeyTap Push SDK AAR | 需申请**私信通道**并绑定 Android `NotificationChannel` ID |
| **vivo / iQOO** | `VIVO` | vivo Push SDK AAR | 需区分**系统消息（`classification=1`）**与运营消息，审批/预警申请系统消息配额 |
| **海外 / Pixel / 兜底** | `FCM` | Firebase Cloud Messaging | 仅在无上述国产厂商服务且具备 Google Play Services 时启用 |

### 4.2 多服务器 Deep Link 点击路由规则
当用户点击通知栏消息时，App 解析 `PushDeepLinkTarget(serverId, tenantId, routePath)`：
1. 在本地 `ServerProfile` 列表查找匹配 `serverId` 的服务器档案（若未找到则提示用户先添加该服务器）；
2. 检查该服务器是否存在有效 `AuthSession`（未登录则记录 pending deep link，完成 PKCE 登录后自动跳转）；
3. 若通知携带 `tenantId` 且与当前活动租户不同，自动切换 `TenantWorkspace`（刷新 `X-Context-Id` 并清空旧租户视图缓存）；
4. 将 `routePath` 映射至原生导航栈：
   - `/my/todos?task=<taskId>&instance=<instanceId>` → 审批详情与办理页
   - `/my/items?instance=<instanceId>` → 流程进度与我的事项详情页
   - `/app/runtime/<pageId>/records/<recordId>` → 低代码业务单据详情页
   - 兜底未知路径 → 个人消息中心。

### 4.3 工程实施与资质并行节奏
- **代码先行**：Phase 1 先完成 `PUT/GET/DELETE /common/notifications/devices` 联调 + APNs + FCM + Android `VendorPushAdapter` 统一注册/路由抽象 + `Push Relay` 骨架；
- **资质并行**：同步准备企业主体认证、ICP App 备案、软著与各商店首发包；5 大国产厂商通道每批通过审核即按插件方式接入对应 `VendorPushAdapter` 实现与 Relay 厂商 Sender，绝不阻塞主业务交付。

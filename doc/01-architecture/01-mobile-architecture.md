# 移动端总体架构与安全底座设计

本文档定义 **SimplePoint Mobile（`open-simplepoint-mobile`）** 的总体分层架构、多服务器隔离模型、OAuth 2.1 PKCE 长会话认证机制，以及与后端主仓库 `open-simplepoint-dashboard`（单机聚合 `standalone` 与微服务网关 `host` 双形态）的端到端通信契约。

---

## 一、产品边界与设计原则

1. **只做一线执行与管理消费闭环，绝不搬运 PC 后台治理与设计器**
   - **纳入移动端**：多服务器接入、个人工作台（事项/待办/消息）、流程审批中心（待办/已办/发起/抄送/重提）、已发布 APP 低代码业务单据运行态、跨应用经营分析驾驶舱、离线推送直达、高精度定位与考勤打卡（Phase 3）。
   - **明确排除**：RBAC/角色/数据权限/字段权限配置、DNA 驱动与联邦 SQL 控制台、审计与 Redis 浏览器、调度策略编排、APP 表单设计器与 BPMN 流程建模器。
   - 遵循平台统一原则：客户端菜单严格以服务端 `/common/resources/service-routes` 授权结果与移动端支持列表取交集，绝不呈现不可用的禁用占位菜单。
2. **原生体验上限优先 + 业务内核单写**
   - 采用 **Kotlin Multiplatform (`shared`) + SwiftUI (`iosApp`) + Jetpack Compose (`androidApp`)** 架构：
     - **零跨端桥接负担**：APNs、5 大国产厂商推送 AAR、国内高德/腾讯定位 SDK、模拟定位防作弊、CameraX/AVFoundation 水印拍照、Keychain/Keystore、生物识别全部第一手原生接入；
     - **核心领域单写防漂移**：多服务器发现、OAuth 2.1 PKCE 状态机、Ktor HTTP/SSE、`$query` AST、41 组件低代码表单模型与联动/校验内核、高精度 Decimal、多语言 `LocalizedText`、离线草稿 SQLite 与考勤状态机全部收敛在 `shared` (`commonMain`)，iOS 通过 Touchlab SKIE 消费原生 Swift `async/await` 与 `enum`。

---

## 二、总体分层架构

```mermaid
flowchart TB
    subgraph UI["薄原生表现层（零复杂业务规则）"]
        IOS["iosApp (SwiftUI)<br/>iOS 导航栈 · BottomSheet · 相机扫码<br/>ASWebAuthenticationSession · APNs · CoreLocation/高德"]
        AND["androidApp (Jetpack Compose M3)<br/>Compose Navigation · 预测性返回 · CameraX<br/>Chrome Custom Tabs · 5大厂商推送 · 高德/Fused定位"]
    end

    subgraph KMP["KMP 共享内核 shared (commonMain)"]
        SRV["core-server<br/>多服务器档案 · /.well-known 发现 · 能力门控"]
        AUTH["core-auth<br/>OAuth2.1 PKCE S256 · 单次旋转 Refresh<br/>互斥刷新锁 · /oauth2/revoke 登出吊销"]
        NET["core-network<br/>Ktor HTTP/SSE · X-Tenant-Id/X-Role-Id/X-Context-Id<br/>错误信封 messageKey 翻译 · 代理图片鉴权"]
        FORM["core-form-engine<br/>41 组件契约 · 条件联动 · 写策略 · RE2/聚合校验<br/>布局自动单列降维 · 卡片摘要推导"]
        BIZ["feature-stores<br/>审批中心 · 经营驾驶舱 · 个人工作台 · 离线草稿 · 考勤状态机"]
        CACHE["SQLDelight 本地加密缓存（按 serverId + userId + tenantId 隔离）"]
    end

    subgraph BACKEND["SimplePoint 后端双形态（100% 同一套 API 契约）"]
        GW["微服务网关 simplepoint-service-host<br/>@Order(1) Stateless PS256 Bearer 链<br/>TokenRelay 透传 · 限流 · /.well-known/simplepoint-mobile"]
        ST["单机聚合 simplepoint-service-standalone<br/>AuthorizationServer + Stateless ResourceServer<br/>/.well-known/simplepoint-mobile"]
        AUTH_SRV["OAuth2.1 授权中心<br/>PKCE 旋转 Refresh · /oauth2/revoke -> Redis 黑名单"]
        API["核心业务命名空间<br/>/common · /workflow · /app · /notifications/devices"]
    end

    IOS --> KMP
    AND --> KMP
    KMP -->|"HTTPS + Bearer PS256 JWT"| GW
    KMP -->|"HTTPS + Bearer PS256 JWT"| ST
    GW --> AUTH_SRV
    GW --> API
    ST --> AUTH_SRV
    ST --> API
```

---

## 三、多服务器三层隔离模型

为支持开源及私有化客户同时连接多套 SimplePoint 实例（如“公司生产环境”“子公司独立部署”“测试环境”），移动端严格建立三层隔离边界，任何缓存、令牌和路由都必须绑定完整三元组：

```mermaid
flowchart LR
    L1["Layer 1: ServerProfile<br/>serverId (SHA-256 指纹)<br/>baseUrl · deploymentMode · discovery"] --> L2["Layer 2: AuthSession<br/>Keychain / Keystore 隔离<br/>accessToken · rotating refreshToken · idToken"]
    L2 --> L3["Layer 3: TenantWorkspace<br/>scopeType (PLATFORM / TENANT / PERSONAL)<br/>X-Tenant-Id · X-Role-Id · X-Context-Id"]
```

### 3.1 实例自动发现协议（`GET /.well-known/simplepoint-mobile`）
用户仅需输入服务器地址（如 `https://erp.company.com`）或扫描管理员生成的实例二维码，App 发起无鉴权 `GET {serverUrl}/.well-known/simplepoint-mobile`（`Cache-Control: no-store`），在微服务网关和单机宿主下获取完全一致的 v1 发现文档（标准样本见 [`contracts/golden/mobile-discovery-v1.json`](../../contracts/golden/mobile-discovery-v1.json)）：
- `serverId`：稳定实例标识（配置值或规范域名 SHA-256 指纹），用作本地隔离键与推送 Deep Link 路由锚点；
- `deploymentMode`：`gateway` 或 `standalone`；
- `oauth`：公网可达的 `issuer`、`authorizationEndpoint`、`tokenEndpoint`、`revocationEndpoint`、`userInfoEndpoint`、`jwksUri`、`clientId`（默认 `simplepoint-mobile`）、`redirectUri`、`pkceRequired=true`、`refreshTokenRotation=true`；
- `endpoints`：标准移动端核心路径索引（含 `/common/notifications/devices`）；
- `capabilities`：按部署启用的模块实时下发能力开关（`bearerApi`、`workflow`、`lowcodeForms`、`analytics`、`notifications`、`mobilePush`、`attendance`）；
- `minSupportedAppVersion`：最低兼容客户端版本，低于该版本时友好引导升级。

### 3.2 作用域切换与清缓存红线
- 切换 `ServerProfile`、切换 `TenantWorkspace` 或用户登出时，**立即同步清空内存态 Store、取消在途非推送请求、隔离或销毁旧作用域本地查询缓存**；
- `HIDDEN` 与 `MASKED` 列级受控字段绝不落盘本地搜索历史、草稿预览、崩溃日志或推送通知。

---

## 四、OAuth 2.1 PKCE 登录、旋转刷新与即时吊销时序

移动端禁止自绘原生账号密码登录表单（避免绕过防爆破、MFA/TOTP、外部 IdP 与未来 Passkey/Step-Up），全程采用 **系统浏览器会话 + Authorization Code + PKCE (S256)**：

```mermaid
sequenceDiagram
    participant App as Mobile App (KMP + Native)
    participant Browser as 系统浏览器 (ASWebAuth / Custom Tabs)
    participant Auth as SimplePoint Authorization Server
    participant Api as Gateway / Standalone API

    App->>Api: GET /.well-known/simplepoint-mobile
    Api-->>App: discovery (issuer, clientId=simplepoint-mobile, pkceRequired=true)
    App->>App: 生成高熵 code_verifier + S256 code_challenge + state + nonce
    App->>Browser: 打开 /oauth2/authorize?client_id=simplepoint-mobile&code_challenge=...
    Browser->>Auth: 完成账号密码 / MFA(TOTP) / 外部 IdP (含 Apple 登录)
    Auth-->>Browser: 302 simplepoint://oauth/callback?code=...&state=...
    Browser-->>App: 回调激活 App (校验 state)
    App->>Auth: POST /oauth2/token (grant_type=authorization_code, client_id, code, code_verifier)
    Auth-->>App: PS256 access_token (30m) + single-use refresh_token (30d) + id_token
    App->>App: 写入 Keychain / Keystore (绑定 serverId)
    App->>Api: PUT /common/notifications/devices (注册厂商 Push Token)

    Note over App,Api: 业务请求与并发无感刷新（单飞互斥锁 Single-Flight Mutex）
    App->>Api: GET /workflow/tasks/pending (Authorization: Bearer <PS256-JWT>, X-Tenant-Id)
    Api-->>App: 200 OK (Gateway 无状态验签透传，零 Cookie/CSRF)

    Note over App,Auth: access_token 临期或收到 401 -> 单飞 Mutex 串行刷新
    App->>Auth: POST /oauth2/token (grant_type=refresh_token, client_id, refresh_token=RT_1)
    Auth-->>App: 新 access_token + 旋转新 refresh_token=RT_2 (RT_1 立即作废)
    App->>App: 原子覆盖 Keychain / Keystore

    Note over App,Auth: 显式退出登录
    App->>Api: DELETE /common/notifications/devices/{deviceId} (立即停止该设备推送)
    App->>Auth: POST /oauth2/revoke (client_id, token=RT_n)
    Auth->>Auth: DB 失效授权 + 同步写入 Redis TokenRevocationService (jti 黑名单)
    App->>App: 清除本地 Keychain/Keystore 与缓存
```

### 4.1 后端已落地的安全前置保障（Phase 0 已完成）
1. **微服务网关对称直通**：`simplepoint-service-host` 已配置 `@Order(1)` 无状态 `bearerApiSecurityWebFilterChain`，对携带 `Authorization: Bearer` 的平台业务 API 路由（`/common/**`、`/app/**`、`/workflow/**`、`/dna/**`、`/scheduler/**`、`/auditing/**`、`/userinfo` 及非 `/ai/v1/**` 的 `/ai/**`）强制执行 `PS256` 验签 + `aud` 校验，不创建 Redis 会话、不触发浏览器 CSRF，验证失败返回 `401 JSON`（绝不 302 跳转 HTML `/login`）；`/ai/v1/**`（API Key）与 `/mcp/**` 保持原有独立边界不受影响。
2. **严格 OAuth 2.1 旋转刷新**：`PublicClientRefreshTokenGenerator` 与 `DevicePublicClientAuthenticationProvider` 仅对同时满足 `ClientAuthenticationMethod.NONE` + `AUTHORIZATION_CODE` + `REFRESH_TOKEN` + `requireProofKey=true` + `reuseRefreshTokens=false` 的公开客户端签发并受理刷新，杜绝可重用长效公开令牌。
3. **登出全集群即时失效**：`PublicClientRevocationAuthenticationProvider` 允许公开 PKCE 客户端无密钥调用 `/oauth2/revoke`，且 `RevokingTokenRevocationSuccessHandler` 自动将关联 Access Token 的 `jti` 写入 Redis `TokenRevocationService`，实现秒级全集群吊销。
4. **并发刷新防竞态（客户端约束）**：因 `RT_1` 为单次使用，KMP `core-auth` 必须使用进程内协程 `Mutex`（Single-Flight）保证多并发接口同时遇到 401 时**只发起一次 refresh 请求**，其余挂起请求复用刷新后的新 `access_token`，避免误触发旧 `RT_1` 重放导致会话被吊销。

---

## 五、通用 HTTP、多语言、附件与错误处理约定

| 维度 | 移动端实现规范 |
| --- | --- |
| **通用请求头** | `Authorization: Bearer <JWT>`、`X-Tenant-Id`、`X-Role-Id`、`X-Context-Id`、`Accept-Language`（如 `zh-CN`/`en-US`）、`X-SimplePoint-Client: mobile/<platform>/<version>` |
| **错误信封** | 统一解析后端 `{ code, messageKey, message, fieldErrors }`，优先按 `messageKey` 映射本地/服务端同步多语言包，严禁正则匹配英文异常文案 |
| **分页尺寸** | 后端接口均接受 `1..500` 有界页大小；移动端列表默认 `size=20` 降低弱网流量，详情下拉按需懒加载 |
| **图片与附件代理** | 平台存储禁止暴露 S3 预签名 URL；iOS/Android 图片加载器（Coil 3 / 自定义 URLSession）统一注入 `Authorization` + `X-Tenant-Id` 访问 `/common/object-storage/images/{id}?w=256|512`，充分利用服务端强 `ETag` 缓存 |
| **时间戳渲染** | 与平台规范保持一致：`DATE`/`TIME` 保留日历/本地时刻值不偏移；仅带偏移瞬时时间戳（`DATETIME`）按设备时区渲染 |

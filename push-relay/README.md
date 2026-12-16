# SimplePoint Push Relay（无状态轻量推送中继服务）

`push-relay` 是面向 **官方独立 App + 私有化多服务器切换** 场景设计的无状态推送转发网关，对应 SimplePoint 后端 `MobilePushMode.RELAY`（见 `open-simplepoint-dashboard` 中的 `RelayMobilePushTransport`）。

## 设计原则

1. **零业务数据落库**：不持久化任何租户单据、审批内容或用户隐私，仅在内存中校验载荷并转发至对应厂商网关。
2. **私钥绝对隔离**：仅官方 `Push Relay` 持有官方包名的 APNs / FCM 与华为 HMS / 小米 / OPPO / vivo / 荣耀凭据（全部通过环境变量注入，绝不提交入仓库）。
3. **严格脱敏载荷**：后端只下发 `schemaVersion`, `pushId`, `serverId`, `tenantId`, `platform`, `channel`, `pushToken`, `source`, `priority`, `title`（<=120 Unicode 码点单行脱敏摘要）, `routePath`（合法站内路由）；Relay 启用严格 JSON 校验（`ignoreUnknownKeys = false`），拒绝任何额外业务正文字段。
4. **失效令牌回传**：厂商返回 token 失效/未注册时，Relay 返回 HTTP `410` 与 `{"status":"INVALID_TOKEN","code":"INVALID_TOKEN"}`，SimplePoint 后端自动停用对应 `simpoint_notification_mobile_devices` 记录。
5. **按实例滑动窗口限流**：超限时返回 HTTP `429`，后端推送外发箱按指数退避自动重试。

## 端点契约

- `GET /healthz`：健康检查与已配置通道列表（绝不返回凭据或内部密钥）。
- `POST /v1/push/dispatch`：需携带 `Authorization: Bearer <API_KEY>`（当配置 `PUSH_RELAY_API_KEYS` 时）与可选 `X-SimplePoint-Server-Id`。

## 环境变量配置

| 环境变量 | 说明 |
| --- | --- |
| `PUSH_RELAY_PORT` | 监听端口（默认 `8095`） |
| `PUSH_RELAY_API_KEYS` | 允许调用的逗号分隔 Bearer API Key 列表（恒定时间比对） |
| `PUSH_RELAY_RATE_LIMIT_RPM` | 单 `serverId` 每分钟最大推送配额（默认 `120`） |
| `PUSH_RELAY_APNS_ENDPOINT` / `PUSH_RELAY_APNS_BEARER_TOKEN` | APNs 转发端点与鉴权令牌 |
| `PUSH_RELAY_FCM_ENDPOINT` / `PUSH_RELAY_FCM_BEARER_TOKEN` | FCM HTTP v1 端点与鉴权令牌 |
| `PUSH_RELAY_HMS_ENDPOINT` / `PUSH_RELAY_HMS_BEARER_TOKEN` | 华为 HMS Push 端点与令牌 |
| `PUSH_RELAY_XIAOMI_ENDPOINT` / `PUSH_RELAY_XIAOMI_APP_SECRET` | 小米 MiPush 端点与密钥 |
| `PUSH_RELAY_OPPO_ENDPOINT` / `PUSH_RELAY_OPPO_AUTH_TOKEN` | OPPO HeyTap 端点与令牌 |
| `PUSH_RELAY_VIVO_ENDPOINT` / `PUSH_RELAY_VIVO_AUTH_TOKEN` | vivo Push 端点与令牌 |
| `PUSH_RELAY_HONOR_ENDPOINT` / `PUSH_RELAY_HONOR_BEARER_TOKEN` | 荣耀 Push 端点与令牌 |

## 本地运行与容器构建

```bash
./gradlew :push-relay:test
./gradlew :push-relay:installDist
docker build -t simplepoint-push-relay:latest push-relay/
```

政企私有化无外网场景可在主仓库后端直接切换 `simplepoint.notification.mobile-push.mode=DIRECT` 并实现 `MobilePushTransport` SPI，无需部署中继服务；详见 [原生推送与国产厂商通道架构](../doc/01-architecture/02-push-and-vendor-channels.md)。

# SimplePoint Mobile（`open-simplepoint-mobile`）

**SimplePoint Mobile** 是 [SimplePoint Dashboard (`open-simplepoint-dashboard`)](../open-simplepoint-dashboard) 的官方独立原生移动端（**iOS + Android**），面向一线业务执行与管理层消费闭环，聚焦：

- **多服务器私有化切换**：输入服务器域名或扫码自动发现 `/.well-known/simplepoint-mobile`，无缝对接单机聚合（Standalone）与微服务网关（Gateway）双部署形态；
- **流程审批中心**：待办/已办、签收/通过/驳回、撤回/重提与流程进度追踪；
- **APP 低代码运行态**：41 个版本化表单组件的原生分批渲染、自动单列降维、主子表明细、关联选择、代理缩略图附件拍照与扫码录入；
- **跨应用经营驾驶舱**：KPI 指标卡、维度分布与预警台账钻取；
- **个人工作台与原生推送**：站内消息/事项/待办、多租户工作区隔离，以及覆盖 **APNs / FCM / 华为 HMS / 小米 / OPPO / vivo / 荣耀** 的双模式推送（无状态 `Push Relay` + 政企私有化 `DIRECT` 直连）；
- **定位与考勤打卡**：国内高精度定位（GCJ-02/WGS-84）、地理围栏与 Wi-Fi BSSID 校验、防作弊服务端兜底、低代码 `field.location@1` 通用组件与考勤审批闭环。

> 移动端坚持**“不做 PC 管理配置与设计器”**原则，所有资源路由、数据权限（`DataScope`）与字段权限（`FieldScope`）严格以服务端授权为准。

---

## 一、核心技术栈

| 层面 | 技术选型 |
| --- | --- |
| **共享业务内核（`shared/`）** | Kotlin Multiplatform (KMP, Kotlin `2.2.20`) · Coroutines · kotlinx.serialization · Ktor 3 · SQLDelight · Touchlab SKIE（导出原生 Swift `async/await`） |
| **Android 端（`androidApp/`）** | Jetpack Compose (Material 3) · Chrome Custom Tabs (OAuth 2.1 PKCE) · Android Keystore · 原生 5 大国产厂商推送 Adapter + FCM · 原生高德/腾讯定位 SDK |
| **iOS 端（`iosApp/`）** | SwiftUI · `ASWebAuthenticationSession` (OAuth 2.1 PKCE) · iOS Keychain · APNs · CoreLocation / 原生国内定位 SDK |
| **推送中继（`push-relay/`）** | 无状态轻量 Push Relay 网关规范（零业务落库，仅转发脱敏唤醒载荷至 APNs 与 5 大国产厂商） |
| **三端防漂移契约（`contracts/golden/`）** | 跨 Java 后端 / TypeScript Web / KMP 移动端的共享 JSON 黄金测试夹具 |

---

## 二、仓库目录全景

```text
open-simplepoint-mobile/
├── shared/               # KMP 共享核心（多服务器、OAuth2.1 PKCE、网络、低代码表单引擎、考勤状态机）
├── androidApp/           # Jetpack Compose 原生 Android 工程（含 5 大厂商推送与原生定位适配层）
├── iosApp/               # SwiftUI 原生 iOS 工程（含 APNs 与 CoreLocation 适配层，需 macOS/Xcode 构建）
├── push-relay/           # 无状态轻量 Push Relay 协议与独立服务规范
├── contracts/golden/     # 与后端/Web 对齐的跨端黄金契约测试样本
└── doc/                  # 完整中文移动端架构设计与分期实施计划文档
```

---

## 三、架构与规划文档导航

详细设计与分阶段实施路线图集中在 [`doc/`](doc/README.md)：

1. [01 · 移动端总体架构与安全底座](doc/01-architecture/01-mobile-architecture.md) — KMP + SwiftUI + Compose 分层、多服务器三层隔离模型、OAuth 2.1 PKCE + 单次旋转 Refresh Token + 登出吊销、单机/微服务网关对接契约
2. [02 · 原生推送与国产厂商通道架构](doc/01-architecture/02-push-and-vendor-channels.md) — 双模式 `PushTransport` SPI（`RELAY`/`DIRECT`）、Push Relay 无状态协议、防敏感字段泄露脱敏策略、Deep Link 多服务器路由与 5 大厂商合规上架清单
3. [03 · 低代码表单运行态、审批中心与驾驶舱](doc/02-features/01-lowcode-form-and-workflow.md) — 41 组件双端原生映射全表与分批交付策略、布局自动降维、代理缩略图附件/扫码、审批中心与经营驾驶舱
4. [04 · 高精度定位与考勤打卡设计](doc/02-features/02-location-and-attendance.md) — GCJ-02/WGS-84 与国内定位 SDK 抽象、`field.location@1` 低代码扩展、考勤模块与防作弊服务端兜底、应用商店隐私权限合规红线
5. [05 · 分阶段实施计划与质量门禁](doc/03-roadmap/01-implementation-plan.md) — Phase 0 后端已落地基线核对与 Phase 1–3 细粒度里程碑、验收标准和 CI 门禁

---

## 四、快速构建与测试

```bash
# 运行 KMP 共享核心全量单测与黄金契约测试（JVM）
./gradlew :shared:jvmTest

# 运行 Android 目标单测、OEM 厂商推送路由测试并构建 Debug APK（需配置 ANDROID_HOME 或 local.properties）
./gradlew :shared:testDebugUnitTest :androidApp:testDebugUnitTest :androidApp:assembleDebug

# 运行无状态 Push Relay 单测并构建可部署分发包
./gradlew :push-relay:test :push-relay:installDist
```

---

## 五、开源协议

本项目基于 **Apache License 2.0** 开源，详见 [`LICENSE`](LICENSE)。

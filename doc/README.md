# SimplePoint Mobile 架构设计与实施文档中心

本目录沉淀 **`open-simplepoint-mobile`**（iOS + Android 独立原生客户端）的完整架构蓝图、安全契约、业务引擎适配设计及分阶段实施计划，并与后端主仓库 [`open-simplepoint-dashboard`](../../open-simplepoint-dashboard/doc/README.md) 保持 1:1 协议对齐。

---

## 文档导航

| 分册 | 文档 | 核心内容 |
| --- | --- | --- |
| **01 · 总体架构与安全** | [01 · 移动端总体架构与安全底座](01-architecture/01-mobile-architecture.md) | KMP + SwiftUI + Compose 分层架构、多服务器三层隔离模型、OAuth 2.1 PKCE + 单次旋转 Refresh Token + 登出即时吊销、单机与微服务网关双模式对称对接 |
| | [02 · 原生推送与国产厂商通道架构](01-architecture/02-push-and-vendor-channels.md) | 后端 `PushTransport` 双模式 SPI（`RELAY`/`DIRECT`/`DISABLED`）、无状态 `Push Relay` 网关协议、脱敏防泄密边界、多服务器 Deep Link 路由、APNs/FCM/华为/小米/OPPO/vivo/荣耀适配与国内上架合规 |
| **02 · 核心业务设计** | [03 · 低代码表单运行态、审批中心与驾驶舱](02-features/01-lowcode-form-and-workflow.md) | 41 个表单组件双端原生映射全表（分两批交付）、PC 布局自动单列降维、代理缩略图附件拍照/扫码、三端防漂移 Golden Tests、Flowable 审批中心与经营驾驶舱 |
| | [04 · 高精度定位与考勤打卡设计](02-features/02-location-and-attendance.md) | GCJ-02/WGS-84 与高德/腾讯原生 SDK 抽象、低代码通用组件 `field.location@1`、考勤 `@PlatformModule` 排班/围栏/Wi-Fi BSSID/防作弊服务端兜底与隐私权限红线 |
| **03 · 演进路线图** | [05 · 分阶段实施计划与质量门禁](03-roadmap/01-implementation-plan.md) | Phase 0 后端已交付能力核对清单、Phase 1–3 WBS 里程碑、验收标准、环境矩阵与双端 CI/CD 门禁 |

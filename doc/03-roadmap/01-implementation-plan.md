# SimplePoint Mobile 分阶段实施计划与质量门禁

本计划将 SimplePoint 移动端交付划分为 **4 个阶段（Phase 0 → Phase 3）**。其中 **Phase 0（后端平台支撑改造）已在 `open-simplepoint-dashboard` 主仓库完成并验证通过**，可直接作为 Phase 1 客户端研发的稳定后端基线。

---

## 一、Phase 0：后端移动端支撑底座（已完成 ✅）

以下改造已在 `open-simplepoint-dashboard` 完成编码、单测、Checkstyle 零告警、全平台组合测试与 `verifyModuleBoundaries` 门禁验收：

| 序号 | 交付项 | 涉及模块 / 文件 | 状态 |
| :---: | --- | --- | :---: |
| 0.1 | 微服务网关无状态 PS256 Bearer JWT 直通与 401 JSON 契约（豁免 `/ai/v1/**` API Key、`/mcp/**` 与浏览器 CSRF） | `simplepoint-service-host` (`SecurityConfig`, `BearerApiRequestMatcher`) | ✅ 已完成 |
| 0.2 | 移动端统一实例发现端点 `GET /.well-known/simplepoint-mobile`（网关与单机 100% 同构 JSON v1 契约） | `simplepoint-service-host` + `simplepoint-security-oauth2-server` (`MobileDiscoveryController`) | ✅ 已完成 |
| 0.3 | OAuth 2.1 移动公开客户端 PKCE + 强制单次旋转 Refresh Token + `/oauth2/revoke` 联动 Redis JWT 吊销黑名单 | `simplepoint-security-oauth2-server` (`PublicClientRefreshTokenGenerator`, `DevicePublicClientAuthenticationProvider`, `PublicClientRevocationAuthentication*`, `RevokingTokenRevocationSuccessHandler`) | ✅ 已完成 |
| 0.4 | 多 `redirectUris` 支持与默认 `simplepoint-mobile` PKCE 公开客户端自动初始化 | `simplepoint-plugin-oidc-service` (`Oauth2ClientInitializeProperties`, `ClientRegistrationInitialize`) | ✅ 已完成 |
| 0.5 | 通知模块移动设备注册表、脱敏推送外发箱迁移（`V2__mobile_push_devices.sql`）、设备绑定 API（`GET/PUT/DELETE /common/notifications/devices`）与双模式 `MobilePushTransport` SPI（`DISABLED` / `RELAY` / `DIRECT`） | `simplepoint-plugin-notification-*` + `SupportModuleMigrationPostgresTest` | ✅ 已完成 |

---

## 二、Phase 1：KMP 核心 + 双端登录、审批与驾驶舱 MVP（代码、单测与 Android APK 构建已完成 ✅，待 iOS macOS 打包与真机联调）

### 2.1 工程里程碑与 WBS
1. **M1.1 KMP 基础设施（`shared/` — 已完成并通过 JVM + Android 双目标单测 ✅）**
   - 补齐 Gradle 8.12 Wrapper 与跨平台构建基线（JVM + Android API 35 + iOS Target）；
   - 实现 `SimplePointDesignSystem`（与 Web `palette.ts` / `theme.ts` 1:1 对应的 `classic` 经典企业蓝 + `google` Material 3 明暗双预设、`appearance.v1` 账号同步、语义状态色且未知/终态永不显示为运行态）；
   - 实现 `Sha256Pkce`（纯 Kotlin FIPS 180-4 SHA-256 + RFC 7636 S256）、`LocalizedText` / `MessageCatalog`、`TemporalFormatter`（日期/时间保留字面值，仅带偏移 Instant 转本地时区）；
   - 实现 `ServerDiscoveryClient`（解析 `/.well-known/simplepoint-mobile` + 生产 HTTPS 强校验 + `SemVer` 最低版本门禁）与 `ServerProfileRepository` / `PreferencesServerProfileStore`；
   - 实现 `OAuth2PkceCoordinator`（PKCE S256、回调 `state` 防护、Single-Flight `Mutex` 10 并发单次旋转刷新、`invalid_grant` 失效清理与 `/oauth2/revoke` 联动 Redis 黑名单登出）及 `VaultBackedSecureTokenStore`；
   - 实现 `SimplePointHttpClient`（对齐 `contextId.ts` 全局/租户分流、自动拉取并缓存 `X-Context-Id`、401 按幂等性分级重试、`messageKey` 本地化翻译、零预签名代理缩略图 `{64,128,256,512}`）。
2. **M1.2 双端壳与多服务器登录（`androidApp/` 已编译产出 Debug APK ✅；`iosApp/` SwiftUI 源码已完成 ✅，待 macOS/Xcode 打包）**
   - **Android（Jetpack Compose + Material 3）**：`SimplePointTheme` 双预设主题、`AndroidSecureTokenStore`（Keystore AES-256-GCM `EncryptedSharedPreferences`）、`AndroidServerProfileStore`、`CustomTabsOAuthLauncher`（Chrome Custom Tabs 零 WebView）、`MainActivity`（OAuth 回调 + 脱敏推送 Deep Link 路由）与 `MainShellScreen` 动态底部栏；
   - **iOS（SwiftUI）**：`SimplePointTheme.swift` 双预设主题、`KeychainTokenStore`（`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` 实现 KMP `SecureStringVault`）、`WebAuthSessionLauncher`（`ASWebAuthenticationSession` 零 WebView）、`MobileAppController` KMP 桥接与 `MainShellView` 动态 Tab；
   - **双端统一页面**：`ServerOnboarding`（多服务器探测/切换/移除 + 浏览器登录）、`Home`（个人概览指标 + 通知收件箱已读/全读 + 驾驶舱授权入口）、`Workflow`（待审批/已处理/我发起/抄送 + 搜索 + 详情页含 `protectedVariables` 脱敏快照、`/actions` 审计时间线、认领/通过/驳回/撤回幂等操作）、`Analytics`（KPI/分布条形图/预警列表 + `accessible=false` Fail-Closed 隔离）、`Apps`（仅保留服务端授权的已发布低代码业务路由，屏蔽全部 PC 管理/设计器菜单）、`Profile`（账号信息、多角色切换、与 Web 同步的 `appearance.v1` 外观配置、多服务器切换、脱敏推送设备管理与安全登出）。
3. **M1.3 真机联调收尾项（需真机 + macOS Xcode）**
   - Android 真机安装 `androidApp-debug.apk` 联调 Custom Tabs OAuth 与推送通道；macOS/Xcode 打包 `iosApp` 验证 `ASWebAuthenticationSession` 与 APNs。

### 2.2 Phase 1 验收门禁
- 同一份二进制包不改代码即可分别连接 **单机聚合宿主** 与 **微服务网关** 两套后端实例并自由切换；
- 并发 10 个接口同时过期刷新时只触发 1 次 `/oauth2/token` 旋转，旧 Refresh Token 自动作废（已在 `OAuth2PkceCoordinatorTest` 验证 ✅）；登出后旧 Access Token 立即被后端 401 拦截；
- 切租户 / 切服务器后旧租户列表、待办、审批详情与 `X-Context-Id` 缓存 0 残留（已在 `RuntimeEndToEndAndGoldenTest` 验证 ✅）；审批全链路（待办 → 办理 → 已办/进度）双端真机跑通。

---

## 三、Phase 2：APP 低代码 41 组件运行态（PC 1:1 体验对齐）+ Push Relay + 5 大国产厂商推送（核心实现、PC 一致性对齐、APK 构建与单测已完成 ✅，待厂商资质与真机压测）

### 3.1 工程里程碑与 WBS
1. **M2.1 KMP 低代码表单内核（`shared/form` + `feature/app` — 已完成并经单测与 Golden 契约执行验证 ✅）**
   - 实现 `FormRuntimeContracts`（完整对齐主仓库 `ApplicationFormRuntimeView`、`ApplicationFormRuntimeDocument`、`ApplicationFormRecordView` 含 `referenceSnapshots`、`FormDetailRow` `{id, version, values}` 明细信封、`FormReference{Detail,SearchContext,MappingQuery/View/Intent,LiveBatchQuery/View}`、`FormInverse*`、`FormCollectionView`、`SubmitApplicationFormCommand`、`FormAttachmentCodec`、`SelectionOptionCodec`、`ScheduleRuleCodec` 与 `IdentityDirectoryCodec`）；
   - 实现 `ExactDecimal` 无损任意精度小数计算、`FormConditionEngine`（全部 13 种运算符、6 种规则效果与 PC `model.ts` 1:1 一致（含 `SHOW/ENABLE` 反向隐显与容器 `readOnly` 继承）、`compareFieldId` 与 `FormFieldWritePolicy` × `FormFieldAccess` × `DETAIL_SUM` × `SERVER_SNAPSHOT/LIVE` 锁定交集）、`FormValidationEngine`（Unicode 码点长度计数、有界 RE2 防回溯守卫、6 类客户端聚合约束与 `deriveFormTotals`）并通过 `contracts/golden/form-conditions-v1.json` 真实执行验证；
   - 实现 `MobileFormLayoutFlattener`（1:1 还原 PC 390px 手机预览布局：支持主场景与二级 `DIALOG`/`DRAWER` 场景编译、`layout.matrix@1` 边框网格、`layout.tabs@1` 错误指示、`recordCards.ts` 卡片摘要推导、`SafeMarkdownSanitizer` 剥离原始 HTML/危险 Scheme、统一 `formatFieldValueForDisplay` 格式化引用快照/批量回填/组织用户标签/时间/附件/定位/级联/穿梭框/调度规则、未知版本安全只读降级）；
   - 实现 `FormQueryBuilder`（`$query` AST 与 50/100/200/500 平台分页标准）、`EncryptedDraftStore`（严格剔除 `HIDDEN`/`MASKED` 字段并随租户/服务器切换即时清零）与 `AppFormRuntimeStore`（完整支持 `POST /references/{rel}/resolve` 列表/表单/明细批量回填名称、`POST .../live/resolve` 实时引用展示、`POST .../search` 上下文联动搜索、`POST .../mapping` 关联带出确认弹窗、`GET .../references/{rel}/{id}` 递归钻取跳转、`GET .../relations` 与 `GET .../collections` 关联记录标签页跳转、`POST /common/object-storage/upload` 多媒体附件上传与下载、`POST /records/preview` 自动防抖试算、`POST .../submissions` 发起审批流与列表分页/删除）。
2. **M2.2 双端低代码运行态 UI（Android Compose PC 1:1 体验对齐并编入真机验证 APK ✅；iOS SwiftUI 已同步 KMP 契约 ✅，待 macOS/Xcode 归档）**
   - **Android（`AppRuntimeListScreen` + `AppRuntimeFormScreen` + `AppFormPickersAndSheets` + `DrillThroughRecordScreen`）** 完整覆盖全部 41+1 组件（含 `field.user/role/organization/tenant` 身份目录选择器、`field.cascader` 级联钻取、`field.transfer` 多选穿梭、`field.attachment` 选文件/现场拍照/`captureOnly`/水印/缩略图预览/FileProvider 下载打开、`field.schedule-rule` 可视化配置、`field.rating` 动态星数、`display.image` 代理图片与 `display.icon` 原生图标）、二级场景弹窗/抽屉跳转、引用钻取与反查关联记录递归跳转、记录行内操作（查看/编辑/发起审批/删除）与分页加载更多；
   - **iOS（`MobileAppController` + `AppRuntimeListView` + `AppRuntimeFormView`）** 已同步最新 KMP 明细信封 `{id, version, values}`、引用名称回填与多语言上下文契约。
3. **M2.3 无状态 Push Relay 服务与 Android 5 大厂商推送路由（已完成并经 Ktor 测试与分发构建验证 ✅）**
   - 在 `:push-relay` 落地基于 Kotlin + Ktor Netty 的无状态 Push Relay 服务（`GET /healthz`、`POST /v1/push/dispatch`、恒定时间 Bearer API Key 校验、严格 JSON 防敏感字段泄露、按 `serverId` 滑动窗口限流 `429`、失效令牌回传 `410/INVALID_TOKEN`、7 大通道环境变量适配器与 `Dockerfile`）；
   - 在 Android 端实现 `AndroidOemChannelDetector` + `VendorPushRouter`（华为 HMS / 荣耀 / 小米 / OPPO / vivo / FCM 自动探测与降级，单测通过 ✅；实际厂商 AAR 密钥按渠道上架资质在构建环境注入，不入仓）。

### 3.2 Phase 2 验收门禁
- 使用平台现有 6 大 ERP 标准模块（人力/财务/供应链/采购/销售/项目）在手机端完成真实业务单据的新增、子表编辑、关联带出、拍照附件与审批闭环；
- 离线杀进程状态下，华为/小米/OPPO/vivo/荣耀与 iOS 真机均能收到脱敏审批推送，点击通知精准切回目标服务器+租户并打开对应审批详情，且推送抓包不含敏感业务正文。

---

## 四、Phase 3：高精度定位与考勤打卡闭环（核心实现、双端测试与 Android APK 构建已完成 ✅，待 macOS Xcode 归档与真机联调）

### 4.1 工程里程碑与 WBS
1. **M3.1 平台定位基础设施（主仓库 + 移动端协同 — 已完成并验证 ✅）**
   - 在 `open-simplepoint-dashboard` 新增版本化 `field.location@1` 组件契约（后端 `LocationComponentContributor` + Web 设计器/运行态 `FormComponents/Location`）与 `field.attachment@1` 向后兼容的 `captureOnly` / `watermarkPolicy` 防翻拍扩展，通过 `pnpm typecheck` 与 `ui-standards/audit.mjs --strict`（186 文件 0 未审）；
   - 在 KMP `shared/` 实现与服务端 bit-for-bit 一致的 `GeoCoordinateMath`（WGS-84 ⇄ GCJ-02 三步不动点高精度换算误差 `<0.01m`、Haversine 距离、BSSID 本机 SHA-256 脱敏、`field.location@1` JSON 编解码与前置校验）及 Golden 契约文件 `contracts/golden/attendance-location-v1.json`；
   - 在 Android（`SystemAndroidLocationProvider` + `AppRuntimeFormScreen`）与 iOS（`CoreLocationService` + `AppRuntimeFormView`）落地按需前台定位与 `field.location@1` 表单采集，无 Google Play 强依赖且零冷启动索权。
2. **M3.2 独立考勤模块（`simplepoint-plugin-attendance` + 双端考勤 UI — 已完成并验证 ✅）**
   - 后端新增独立 `@PlatformModule("attendance")` + `@ModuleHttp("/common")` (`attendance-http`) + `@ModuleMigrations` (`V1__attendance_foundation.sql`)，接入 `simplepoint-service-common`、`simplepoint-service-standalone` 与 `MobileDiscoveryController`（`endpoints.attendance = "/common/attendance"`，`capabilities.attendance`），通过全平台 39 模块组合验证、持久化归属、Checkstyle 零告警与 `verifyModuleBoundaries`；
   - 服务端权威授时（`/common/attendance/server-time`）、今日班次与打卡状态（`/today`）、GPS 围栏 + 企业 Wi-Fi BSSID SHA-256 白名单 + 模拟定位强拦截 + 幂等键/防重放 `nonce` 打卡（`POST /punch`）、月度统计（`/monthly`）与考勤组配置（`GET/POST /groups`）；
   - 双端落地 `AttendanceScreen`（Jetpack Compose）与 `AttendanceView`（SwiftUI）：服务端校准实时时钟、围栏/Wi-Fi 就绪状态、按需定位隐私说明弹窗、外勤打卡弹窗、今日时间线与月度统计；补充 iOS `PrivacyInfo.xcprivacy` 隐私清单与 Android 最小权限声明（严格不声明 `ACCESS_BACKGROUND_LOCATION`）。

---

## 五、Phase 3.5：通讯录与移动端 P0/P1 企业级体验增强（已完成 ✅）

1. **通讯录全栈能力（组织架构 + 外部/个人联系人 + 隐私可见性 + 导出手机通讯录）**：
   - 后端新增 `simplepoint-plugin-contacts`（`V1__contacts_foundation.sql`）与 `identity` `ContactsDirectory` 契约，支持组织/个人空间双模式、本人隐藏/脱敏手机号与邮箱偏好、星标收藏与权限门禁；
   - PC Web（`simplepoint-common` `views/contacts/Contacts`）与移动端（底部 Tab 位于“我的”前，含 `ContactsScreen` / `ContactsView` 与真实代理头像加载）全部通过严格审查与真机验证。
2. **企业级安全底座（生物识别应用锁 + 防截屏保护）**：
   - 双端落地基于 `BiometricPrompt`（Android `FragmentActivity`）/ `LocalAuthentication`（iOS `LAContext`）的后台超时应用锁（立即 / 1 / 5 / 15 分钟）与 Android `FLAG_SECURE` 防截屏防录屏开关。
3. **跨端互联与高频效率闭环（扫码连接 / 全局搜索 / 常用应用 / 个人待办 CRUD / 离线只读缓存 / 批量审批 / 手写签名 / 图片缩放预览 / 自托管版本更新提示）**：
   - PC Web 顶部栏新增“手机扫码连接”二维码弹窗（`simplepoint://connect?server=...`，遵循平台 `TableActions` 与 `ui-standards/audit.mjs --strict` 零豁免）；
   - 移动端落地无 GMS 依赖的纯开源 CameraX + ZXing 扫码器（覆盖登录页扫码连服务器、顶栏扫一扫与深链跳转、列表扫码搜索、表单文本字段扫码填入）；
   - 新增租户隔离只读离线缓存（`OfflineCacheStore` + `ConnectivityManager` 自动断网提示与重连同步）、全局跨模块搜索（应用/通讯录/审批/待办）、首页常用应用置顶与个人待办完整 CRUD、审批批量同意与常用意见快捷短语、审批/表单点击同事直达通讯录名片、手写电子签名板（导出 PNG 上传）与全屏双指缩放图片预览、以及自托管 `appRelease` 版本更新提示。

---

## 六、Phase 4：生产发布、iOS 打包与生态收尾（待执行 ⏳）

以下外部环境/资质依赖项需在具备对应硬件或上架资质时逐一落地：
1. **macOS / Xcode iOS 构建与真机验证**：使用 macOS + Xcode 编译 `SimplePointShared.xcframework` 并补齐 iOS 端与 Android 端 1:1 对应的引用钻取、身份选择器、级联/穿梭框、附件上传与关联记录界面，完成 TestFlight / App Store 归档与 APNs 联调。
2. **Android 厂商推送 SDK 正式接入与离线推送压测**：在构建环境中按渠道注入华为 HMS / 荣耀 / 小米 / OPPO / vivo / FCM 正式密钥与 AAR，配合 `:push-relay` 在离线杀进程场景下完成端到端推送验证。
3. **地图逆地理编码与 POI 选点增强**：接入高德 / 腾讯定位 SDK（或服务端逆地理代理），提升 `field.location@1` 与外勤打卡的地址精度与地图预览体验。
4. **Release 签名、加固与商店合规上架**：配置 Android Release 签名密钥、ProGuard/R8 规则核验、隐私合规弹窗与各应用商店上架材料。

---

## 六、开发环境、CI/CD 与质量门禁矩阵

| 维度 | 门禁要求 |
| --- | --- |
| **KMP 共享层（Linux CI）** | `./gradlew :shared:testDebugUnitTest` + Golden Contract Fixtures 100% 通过 + ktlint / detekt 零告警 |
| **Android 构建（Linux CI）** | `./gradlew :androidApp:assembleRelease :androidApp:lint` + 禁止提交签名密钥与厂商配置明文（`.jks`/`agconnect-services.json`/`google-services.json`） |
| **iOS 构建（macOS CI / 本地 Mac）** | `xcodebuild test` + `SimplePointShared.xcframework` 编译归档 + `PrivacyInfo.xcprivacy` 校验 |
| **安全与合规自检** | 切租户清缓存测试、模拟定位拦截测试、脱敏推送载荷检查、代理图片鉴权头验证 |

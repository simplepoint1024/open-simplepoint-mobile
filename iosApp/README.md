# SimplePoint iOS App（SwiftUI）

本目录承载原生 iOS SwiftUI 客户端工程，直接链接 KMP `shared` 编译产出的 `SimplePointShared.xcframework`，共享多服务器发现、OAuth 2.1 PKCE、租户隔离、审批流、跨应用驾驶舱以及与 Web 同步的 `appearance.v1` 双视觉预设（经典企业蓝 + Google Material 3）。

## 目录结构

- `SimplePointMobile/SimplePointMobileApp.swift`：SwiftUI 应用入口，动态应用 `SimplePointThemeValues`（Classic/Google × Light/Dark/System）。
- `SimplePointMobile/Theme/SimplePointTheme.swift`：与 Web `palette.ts` / KMP `AppearanceTokens.kt` 1:1 对应的颜色、圆角、语义状态标签与基础卡片组件。
- `SimplePointMobile/Platform/`：
  - `KeychainTokenStore.swift`：iOS Keychain (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) 令牌隔离库（实现 KMP `SecureStringVault`），以及非敏感服务器目录存储。
  - `WebAuthSessionLauncher.swift`：基于 `ASWebAuthenticationSession` 的系统浏览器 OAuth 2.1 PKCE 登录器（零内置 WebView）。
  - `MobileAppController.swift`：主线程状态协调器，桥接 `SimplePointShared` 的 `SimplePointMobileRuntime`。
  - `ApplePushBridge.swift` / `AppleLocationBridge.swift`：APNs 与 CoreLocation 桥接边界。
- `SimplePointMobile/Views/`：Phase 1 MVP 原生页面（`ServerOnboardingView`、`MainShellView`、`HomeView`、`WorkflowListView`、`WorkflowDetailView`、`AnalyticsCockpitView`、`AppsDirectoryView`、`ProfileSettingsView`）。

## macOS / Xcode 构建步骤

1. 在 macOS 宿主机根目录构建 XCFramework（需 JDK 21）：
   ```bash
   ./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
   ```
   （发布包使用 `./gradlew :shared:assembleSimplePointSharedReleaseXCFramework` 或按 Xcode Build Phase 链接 `SimplePointShared.framework`。）
2. 在 Xcode 16+ 中创建 / 打开 iOS App Target（Deployment Target iOS 16.0+），添加 `SimplePointMobile/` 下全部 Swift 源码并嵌入 `SimplePointShared.framework`。
3. 在 `Info.plist` 中配置 `CFBundleURLTypes`，注册自定义回调 Scheme `simplepoint`（对应 `simplepoint://oauth/callback`）。
4. 在 Signing & Capabilities 中开启 `Push Notifications`（APNs `.p8` Auth Key 由 Push Relay 托管或私有化后端加密配置，**绝不提交入仓库**）。

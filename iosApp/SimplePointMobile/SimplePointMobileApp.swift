import SwiftUI

/// Entry point for SimplePoint Mobile on iOS.
/// Thin SwiftUI presentation shell over the shared Kotlin Multiplatform domain kernel,
/// honoring SimplePoint Web's Classic + Google Material 3 dual appearance system.
@main
struct SimplePointMobileApp: App {
    @StateObject private var controller = MobileAppController()
    @Environment(\.colorScheme) private var systemScheme
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            let resolvedTheme = SimplePointThemeValues.resolve(
                preset: controller.appearancePreset,
                mode: controller.appearanceMode,
                systemScheme: systemScheme
            )
            Group {
                if !controller.coldLaunchResolved {
                    VStack(spacing: 16) {
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .fill(resolvedTheme.palette.primary.opacity(0.14))
                            .frame(width: 68, height: 68)
                            .overlay(
                                Image(systemName: "sparkles")
                                    .font(.system(size: 30, weight: .semibold))
                                    .foregroundStyle(resolvedTheme.palette.primary)
                            )
                        Text("SimplePoint")
                            .font(.title3.weight(.semibold))
                            .foregroundStyle(resolvedTheme.palette.onSurface)
                        Text("正在进入工作空间")
                            .font(.caption)
                            .foregroundStyle(resolvedTheme.palette.onSurfaceVariant)
                        ProgressView()
                            .tint(resolvedTheme.palette.primary)
                            .padding(.top, 4)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(resolvedTheme.palette.workspace.ignoresSafeArea())
                } else if controller.isAppLocked && controller.isAuthenticated {
                    VStack(spacing: 16) {
                        Image(systemName: "faceid")
                            .font(.system(size: 44))
                            .foregroundStyle(resolvedTheme.palette.primary)
                        Text("SimplePoint 已锁定")
                            .font(.headline)
                            .foregroundStyle(resolvedTheme.palette.onSurface)
                        Text("请验证 Face ID / Touch ID 或设备密码继续访问")
                            .font(.caption)
                            .foregroundStyle(resolvedTheme.palette.onSurfaceVariant)
                        Button("验证身份解锁") {
                            Task { _ = await controller.authenticateBiometrics() }
                        }
                        .buttonStyle(.borderedProminent)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(resolvedTheme.palette.workspace.ignoresSafeArea())
                    .task { _ = await controller.authenticateBiometrics() }
                } else if controller.isAuthenticated && !controller.showServerManager {
                    MainShellView(controller: controller)
                } else {
                    ServerOnboardingView(controller: controller)
                }
            }
            .environment(\.spTheme, resolvedTheme)
            .preferredColorScheme(preferredScheme(for: controller.appearanceMode))
            .task {
                await controller.restoreOnLaunch()
            }
            .onOpenURL { url in
                Task { await controller.handleIncomingUniversalOrSchemeUrl(url) }
            }
            .onChange(of: scenePhase) { _, newPhase in
                if newPhase == .background {
                    controller.onAppEnteredBackground()
                } else if newPhase == .active {
                    Task { await controller.onAppReturnedForeground() }
                }
            }
        }
    }

    private func preferredScheme(for mode: SimplePointThemeMode) -> ColorScheme? {
        switch mode {
        case .light: return .light
        case .dark: return .dark
        case .system: return nil
        }
    }
}

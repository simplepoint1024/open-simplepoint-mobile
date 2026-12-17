import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

/// Clean, simplified "我的" hub matching Android:
/// 1. Personal Identity Hero Card with authenticated OSS avatar;
/// 2. Active Workspace & Role Switcher Card;
/// 3. Unified navigation card routing into dedicated Account Security and Settings subviews.
struct ProfileSettingsView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var showAccountSecurity = false
    @State private var showSettings = false

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 14) {
                // 1. Personal Identity Hero Card
                SimplePointCard {
                    HStack(spacing: 14) {
                        AuthenticatedUserAvatarView(
                            name: controller.userDisplayName.isEmpty ? "已登录用户" : controller.userDisplayName,
                            avatarUrl: controller.userAvatarUrl,
                            size: 56,
                            controller: controller
                        )
                        VStack(alignment: .leading, spacing: 3) {
                            Text(controller.userDisplayName.isEmpty ? "已登录用户" : controller.userDisplayName)
                                .font(.headline)
                                .foregroundStyle(theme.palette.onSurface)
                                .lineLimit(1)
                            if !controller.userSubtitle.isEmpty {
                                HStack(spacing: 6) {
                                    Text(controller.userSubtitle)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                        .lineLimit(1)
                                    if controller.userEmailVerified {
                                        SimplePointStatusBadge(label: "邮箱已验证", tone: .success)
                                    }
                                }
                            }
                            if let orgPath = controller.userOrganizationPath, !orgPath.isEmpty {
                                Text(orgPath)
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                    .lineLimit(1)
                            }
                            if let activeRole = controller.roles.first(where: { $0.roleId == controller.activeRoleId }) {
                                SimplePointStatusBadge(label: activeRole.displayName, tone: .primary)
                                    .padding(.top, 2)
                            }
                        }
                        Spacer()
                    }
                }

                // 2. Active Workspace & Role Switcher
                if let tenant = controller.activeTenant {
                    Text("当前工作空间")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    SimplePointCard {
                        HStack {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(tenant.tenantName.isEmpty ? tenant.tenantType : tenant.tenantName)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                SimplePointStatusBadge(label: tenant.tenantType, tone: .primary)
                            }
                            Spacer()
                        }

                        if controller.roles.count > 1 {
                            Divider().padding(.vertical, 6)
                            Text("当前租户角色")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 8) {
                                    ForEach(controller.roles) { role in
                                        let selected = role.roleId == controller.activeRoleId
                                        Button {
                                            Task { await controller.switchRole(role) }
                                        } label: {
                                            Text(role.displayName)
                                                .font(.caption.weight(selected ? .semibold : .regular))
                                                .padding(.horizontal, 12)
                                                .padding(.vertical, 6)
                                                .background(selected ? theme.palette.selected : theme.palette.surfaceContainer)
                                                .foregroundStyle(selected ? theme.palette.onSelected : theme.palette.onSurface)
                                                .clipShape(Capsule())
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Clean Unified Account & Settings Entries
                SimplePointCard {
                    Button {
                        showAccountSecurity = true
                    } label: {
                        profileEntryRow(
                            icon: "shield.lefthalf.filled",
                            tint: Color.green,
                            title: "账号安全",
                            trailing: controller.onlineSessions.isEmpty ? "" : "\(controller.onlineSessions.count) 台设备"
                        )
                    }
                    .buttonStyle(.plain)

                    Divider()

                    Button {
                        showSettings = true
                    } label: {
                        profileEntryRow(
                            icon: "gearshape",
                            tint: theme.palette.onSurfaceVariant,
                            title: "设置",
                            trailing: "\(controller.appearancePreset.displayName) · \(controller.appearanceMode.displayName)"
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(16)
        }
        .background(theme.palette.workspace.ignoresSafeArea())
        .task {
            await controller.refreshCurrentUserProfile()
            await controller.loadAccountSecurity(silent: true)
        }
        .refreshable {
            await controller.refreshCurrentUserProfile()
            await controller.loadAccountSecurity(silent: false)
        }
        .sheet(isPresented: $showAccountSecurity) {
            AccountSecuritySheetView(controller: controller) { showAccountSecurity = false }
        }
        .sheet(isPresented: $showSettings) {
            DedicatedSettingsSheetView(controller: controller) { showSettings = false }
        }
    }

    private func profileEntryRow(icon: String, tint: Color, title: String, trailing: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.body)
                .foregroundStyle(tint)
                .frame(width: 32, height: 32)
                .background(tint.opacity(0.12))
                .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(theme.palette.onSurface)
            Spacer()
            if !trailing.isEmpty {
                Text(trailing)
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
                    .lineLimit(1)
            }
            Image(systemName: "chevron.right")
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
        }
        .padding(.vertical, 6)
    }
}

private struct AuthenticatedUserAvatarView: View {
    @Environment(\.spTheme) private var theme
    let name: String
    let avatarUrl: String?
    let size: CGFloat
    @ObservedObject var controller: MobileAppController
    @State private var imageData: Data?

    var body: some View {
        Group {
            #if canImport(UIKit)
            if let data = imageData, let uiImage = UIImage(data: data) {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFill()
                    .frame(width: size, height: size)
                    .clipShape(Circle())
            } else {
                monogramCircle
            }
            #else
            monogramCircle
            #endif
        }
        .task(id: "\(controller.activeServerId ?? "")|\(avatarUrl ?? "")") {
            guard let raw = avatarUrl, !raw.isEmpty else {
                imageData = nil
                return
            }
            imageData = await controller.fetchAuthenticatedImageData(rawUrl: raw)
        }
    }

    private var monogramCircle: some View {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let monogram = trimmed.count <= 2 ? trimmed : String(trimmed.suffix(2))
        return ZStack {
            Circle().fill(theme.palette.primary)
            Text(monogram.isEmpty ? "?" : monogram)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.white)
        }
        .frame(width: size, height: size)
    }
}

private struct AccountSecuritySheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void
    @State private var showTwoFactorSettings = false

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    HStack {
                        Text("在线设备与登录会话")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        Spacer()
                        if controller.onlineSessions.contains(where: { !$0.current }) {
                            Button("下线其他设备", role: .destructive) {
                                Task { await controller.revokeOtherOnlineSessions() }
                            }
                            .font(.caption.weight(.medium))
                        }
                    }
                    if controller.onlineSessions.isEmpty {
                        SimplePointCard {
                            Label("暂无在线设备记录", systemImage: "laptopcomputer.and.iphone")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                    } else {
                        ForEach(controller.onlineSessions) { session in
                            SimplePointCard {
                                HStack(spacing: 10) {
                                    Image(systemName: session.clientType == "WEB" ? "laptopcomputer" : "iphone")
                                        .foregroundStyle(theme.palette.primary)
                                    VStack(alignment: .leading, spacing: 2) {
                                        HStack(spacing: 6) {
                                            Text(session.deviceName)
                                                .font(.subheadline.weight(.medium))
                                                .foregroundStyle(theme.palette.onSurface)
                                            if session.current {
                                                SimplePointStatusBadge(label: "当前设备", tone: .success)
                                            }
                                        }
                                        Text([session.osName, session.ipAddress].compactMap { $0 }.joined(separator: " · "))
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                    Spacer()
                                    Button("下线", role: .destructive) {
                                        Task { await controller.revokeOnlineSession(session.id) }
                                    }
                                    .font(.caption.weight(.medium))
                                }
                            }
                        }
                    }

                    Text("第三方账号与两步认证")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    SimplePointCard {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("两步认证（2FA）")
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text("在应用内绑定和管理 TOTP 身份验证器")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            Spacer()
                            SimplePointStatusBadge(
                                label: controller.twoFactorEnabled ? "已开启" : "未开启",
                                tone: controller.twoFactorEnabled ? .success : .warning
                            )
                            Button("管理") {
                                controller.clearAccountSecurityMessages()
                                showTwoFactorSettings = true
                            }
                            .font(.caption.weight(.medium))
                            .foregroundStyle(theme.palette.primary)
                        }
                    }
                    ForEach(controller.externalIdentities) { provider in
                        SimplePointCard {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    HStack(spacing: 6) {
                                        Text(provider.displayName)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                        SimplePointStatusBadge(
                                            label: provider.linked ? "已绑定" : "未绑定",
                                            tone: provider.linked ? .success : .neutral
                                        )
                                    }
                                    if let email = provider.email, !email.isEmpty {
                                        Text(email)
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                                Spacer()
                                if provider.linked {
                                    Button("解绑", role: .destructive) {
                                        Task { await controller.unlinkExternalIdentity(provider.registrationId) }
                                    }
                                    .font(.caption.weight(.medium))
                                } else {
                                    Button("绑定") {
                                        Task { await controller.linkExternalIdentity(provider.registrationId) }
                                    }
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(theme.palette.primary)
                                }
                            }
                        }
                    }
                }
                .padding(16)
            }
            .background(theme.palette.workspace.ignoresSafeArea())
            .navigationTitle("账号安全")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
            }
            .sheet(isPresented: $showTwoFactorSettings) {
                TwoFactorSettingsView(controller: controller) {
                    showTwoFactorSettings = false
                }
            }
        }
    }
}

private struct DedicatedSettingsSheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    // Appearance
                    HStack {
                        Text("外观风格（与 Web 账号同步）")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        Spacer()
                        if controller.appearanceSyncPending {
                            SimplePointStatusBadge(label: "本地已保留·待同步", tone: .warning)
                        }
                    }
                    SimplePointCard {
                        Text("视觉预设")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                        Picker("视觉预设", selection: Binding(
                            get: { controller.appearancePreset },
                            set: { preset in
                                Task { await controller.updateAppearance(preset: preset, mode: controller.appearanceMode) }
                            }
                        )) {
                            ForEach(SimplePointPreset.allCases, id: \.self) { preset in
                                Text(preset.displayName).tag(preset)
                            }
                        }
                        .pickerStyle(.segmented)

                        Text("明暗模式")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                            .padding(.top, 6)
                        Picker("明暗模式", selection: Binding(
                            get: { controller.appearanceMode },
                            set: { mode in
                                Task { await controller.updateAppearance(preset: controller.appearancePreset, mode: mode) }
                            }
                        )) {
                            ForEach(SimplePointThemeMode.allCases, id: \.self) { mode in
                                Text(mode.displayName).tag(mode)
                            }
                        }
                        .pickerStyle(.segmented)
                    }

                    // Biometric Security
                    Text("安全与隐私")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    SimplePointCard {
                        Toggle(isOn: Binding(
                            get: { controller.biometricLockEnabled },
                            set: { enabled in Task { await controller.setBiometricLock(enabled: enabled) } }
                        )) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("应用锁（Face ID / Touch ID / 密码）")
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text("切换至后台超时后自动锁定，保护企业数据安全")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                        if controller.biometricLockEnabled {
                            Text("自动锁定时长")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                .padding(.top, 4)
                            Picker("自动锁定时长", selection: Binding(
                                get: { controller.biometricLockTimeoutMinutes },
                                set: { controller.setBiometricLockTimeout(minutes: $0) }
                            )) {
                                Text("立即").tag(0)
                                Text("1 分钟").tag(1)
                                Text("5 分钟").tag(5)
                                Text("15 分钟").tag(15)
                            }
                            .pickerStyle(.segmented)
                        }
                    }

                    // Multi-Server Switching
                    HStack {
                        Text("多服务器连接")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        Spacer()
                        Button("添加 / 管理") {
                            onClose()
                            controller.showServerManager = true
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                    }
                    ForEach(controller.servers) { profile in
                        let active = profile.serverId == controller.activeServerId
                        Button {
                            if !active {
                                onClose()
                                Task { await controller.selectServer(profile.serverId) }
                            }
                        } label: {
                            SimplePointCard {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(profile.displayName)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                        Text(profile.baseUrl)
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                    Spacer()
                                    SimplePointStatusBadge(
                                        label: active ? "当前在线" : "点击切换",
                                        tone: active ? .success : .neutral
                                    )
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    }

                    // Push Devices
                    Text("推送设备绑定")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    if controller.registeredDevices.isEmpty {
                        SimplePointCard {
                            Label("尚未注册 APNs 推送通道，开启通知权限后自动绑定。", systemImage: "bell.badge")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                    } else {
                        ForEach(controller.registeredDevices) { device in
                            SimplePointCard {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("\(device.deviceName ?? device.platform) (\(device.pushChannel))")
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                        Text("Token 摘要：\(device.tokenPreview.isEmpty ? "已脱敏" : device.tokenPreview)")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                    Spacer()
                                    Button(role: .destructive) {
                                        Task { await controller.unregisterPushDevice(device.deviceId) }
                                    } label: {
                                        Image(systemName: "trash")
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // App Version & Manual Update Check
                    Text("关于与更新")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    SimplePointCard {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("当前版本")
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text("v\(controller.currentAppVersion) (Build \(controller.currentAppBuildNumber))")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                if controller.appUpdateFeedback == "up_to_date" {
                                    Text("当前已是最新版本")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.primary)
                                } else if let feedback = controller.appUpdateFeedback, feedback.hasPrefix("error:") {
                                    Text(String(feedback.dropFirst(6)))
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.error)
                                }
                            }
                            Spacer()
                            Button(controller.checkingAppUpdate ? "检查中…" : "检查更新") {
                                Task { await controller.checkForAppUpdate(manual: true) }
                            }
                            .font(.caption.weight(.medium))
                            .disabled(controller.checkingAppUpdate)
                        }
                    }

                    // Safe Logout
                    Button(role: .destructive) {
                        onClose()
                        Task { await controller.logoutCurrentServer() }
                    } label: {
                        Label("安全退出当前服务器", systemImage: "rectangle.portrait.and.arrow.right")
                            .fontWeight(.semibold)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .foregroundStyle(theme.palette.error)
                            .overlay(
                                RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous)
                                    .stroke(theme.palette.error, lineWidth: 1)
                            )
                    }
                    .padding(.top, 4)
                }
                .padding(16)
            }
            .background(theme.palette.workspace.ignoresSafeArea())
            .navigationTitle("设置")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
            }
        }
    }
}

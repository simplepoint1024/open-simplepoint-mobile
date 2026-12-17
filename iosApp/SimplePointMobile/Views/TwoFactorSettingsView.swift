import SwiftUI
#if canImport(CoreImage)
import CoreImage.CIFilterBuiltins
#endif
#if canImport(UIKit)
import UIKit
#endif

/// Dedicated native iOS Two-Factor Authentication (TOTP) management sheet.
/// Never redirects to a PC web page; supports one-tap `otpauth://` handoff,
/// CoreImage QR rendering, copyable grouped Base32 secret, and password+TOTP disable.
struct TwoFactorSettingsView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void

    @State private var otpCode: String = ""
    @State private var copiedSecret: Bool = false
    @State private var showDisableSheet: Bool = false
    @State private var disablePassword: String = ""
    @State private var disableCode: String = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    if let err = controller.accountSecurityError, !err.isEmpty {
                        SimplePointCard {
                            HStack {
                                Text(err)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.error)
                                Spacer()
                                Button("关闭") {
                                    controller.clearAccountSecurityMessages()
                                }
                                .font(.caption)
                            }
                        }
                    } else if let statusMsg = formattedStatusMessage {
                        SimplePointCard {
                            HStack {
                                Text(statusMsg)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.primary)
                                Spacer()
                                Button("关闭") {
                                    controller.clearAccountSecurityMessages()
                                }
                                .font(.caption)
                            }
                        }
                    }

                    // Status Hero Card
                    SimplePointCard {
                        HStack(spacing: 12) {
                            Image(systemName: controller.twoFactorEnabled ? "checkmark.shield.fill" : "lock.shield")
                                .font(.title2)
                                .foregroundStyle(controller.twoFactorEnabled ? Color.green : Color.orange)
                                .frame(width: 44, height: 44)
                                .background((controller.twoFactorEnabled ? Color.green : Color.orange).opacity(0.14))
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            VStack(alignment: .leading, spacing: 4) {
                                HStack(spacing: 8) {
                                    Text("TOTP 动态口令保护")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                    SimplePointStatusBadge(
                                        label: controller.twoFactorEnabled ? "已开启" : "未开启",
                                        tone: controller.twoFactorEnabled ? .success : .warning
                                    )
                                }
                                Text(
                                    controller.twoFactorEnabled
                                        ? "登录新设备时需输入验证器中的 6 位动态验证码。"
                                        : "开启后可通过身份验证器生成 6 位动态码，显著提升账号安全性。"
                                )
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                if controller.twoFactorEnforced {
                                    SimplePointStatusBadge(label: "平台安全策略已强制开启", tone: .primary)
                                }
                            }
                            Spacer()
                        }
                    }

                    if controller.twoFactorEnabled {
                        SimplePointCard {
                            VStack(alignment: .leading, spacing: 10) {
                                Text("支持 Apple 密码、Google Authenticator、Microsoft Authenticator、1Password 等标准 TOTP 验证器。")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                Divider()
                                if controller.twoFactorEnforced {
                                    Label("管理员已开启“强制用户开启 2FA”策略，当前不可关闭两步验证。", systemImage: "lock.fill")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                } else {
                                    Button(role: .destructive) {
                                        controller.clearAccountSecurityMessages()
                                        disablePassword = ""
                                        disableCode = ""
                                        showDisableSheet = true
                                    } label: {
                                        Text("关闭两步验证")
                                            .frame(maxWidth: .infinity)
                                    }
                                    .buttonStyle(.bordered)
                                    .disabled(controller.twoFactorDisableBusy)
                                }
                            }
                        }
                    } else if let secret = controller.twoFactorSetupSecret, !secret.isEmpty {
                        SimplePointCard {
                            VStack(alignment: .leading, spacing: 12) {
                                Text("第 1 步：添加到身份验证器")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text("可一键唤起本机验证器 App，或复制密钥手动录入（也可由另一台设备扫码）。")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)

                                if let otpauth = controller.twoFactorSetupOtpauthUrl,
                                   let url = URL(string: otpauth) {
                                    Button {
                                        controller.openExternalUrlWithLockSuppression(url)
                                    } label: {
                                        Label("在本机验证器应用中打开", systemImage: "arrow.up.right.square")
                                            .frame(maxWidth: .infinity)
                                    }
                                    .buttonStyle(.borderedProminent)

                                    TwoFactorQrCodeImageView(content: otpauth)
                                        .frame(maxWidth: .infinity)
                                }

                                VStack(alignment: .leading, spacing: 4) {
                                    Text("手动输入密钥（TOTP · Base32）")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    HStack {
                                        Text(Self.formatSecret(secret))
                                            .font(.system(.subheadline, design: .monospaced).weight(.semibold))
                                            .foregroundStyle(theme.palette.primary)
                                            .textSelection(.enabled)
                                        Spacer()
                                        Button(copiedSecret ? "已复制" : "复制") {
                                            #if canImport(UIKit)
                                            UIPasteboard.general.string = secret
                                            #endif
                                            copiedSecret = true
                                        }
                                        .font(.caption.weight(.medium))
                                    }
                                }
                                .padding(10)
                                .background(theme.palette.surfaceContainer)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

                                Divider()

                                Text("第 2 步：输入 6 位动态验证码")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                TextField("例如 123456", text: $otpCode)
                                    .textFieldStyle(.roundedBorder)
                                    .keyboardType(.numberPad)
                                    .onChange(of: otpCode) { _, next in
                                        let filtered = next.filter(\.isNumber)
                                        otpCode = String(filtered.prefix(6))
                                    }
                                Button {
                                    Task {
                                        await controller.confirmInlineTwoFactorSetup(code: otpCode)
                                        if controller.twoFactorEnabled {
                                            otpCode = ""
                                        }
                                    }
                                } label: {
                                    Text(controller.twoFactorSetupBusy ? "正在验证…" : "验证并开启两步验证")
                                        .frame(maxWidth: .infinity)
                                }
                                .buttonStyle(.borderedProminent)
                                .disabled(controller.twoFactorSetupBusy || otpCode.count != 6)
                            }
                        }
                    } else {
                        SimplePointCard {
                            VStack(alignment: .leading, spacing: 10) {
                                Text("快速绑定步骤")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text("1. 生成当前账号专属的 TOTP 安全密钥。\n2. 一键唤起本机身份验证器，或复制密钥手动添加。\n3. 输入验证器显示的 6 位动态验证码完成开启。")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                Button {
                                    Task { await controller.startInlineTwoFactorSetup() }
                                } label: {
                                    Text(controller.twoFactorSetupBusy ? "正在生成密钥…" : "开启两步验证")
                                        .frame(maxWidth: .infinity)
                                }
                                .buttonStyle(.borderedProminent)
                                .disabled(controller.twoFactorSetupBusy)
                            }
                        }
                    }
                }
                .padding(16)
            }
            .background(theme.palette.workspace.ignoresSafeArea())
            .navigationTitle("两步认证（2FA）")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        Task { await controller.refreshTwoFactorEnforcement() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                }
            }
            .task {
                await controller.refreshTwoFactorEnforcement()
            }
            .sheet(isPresented: $showDisableSheet) {
                NavigationStack {
                    VStack(alignment: .leading, spacing: 14) {
                        Text("关闭两步验证需要校验您的当前登录密码和验证器中的 6 位动态验证码。")
                            .font(.subheadline)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                        SecureField("当前登录密码", text: $disablePassword)
                            .textFieldStyle(.roundedBorder)
                        TextField("6 位动态验证码", text: $disableCode)
                            .textFieldStyle(.roundedBorder)
                            .keyboardType(.numberPad)
                            .onChange(of: disableCode) { _, next in
                                disableCode = String(next.filter(\.isNumber).prefix(6))
                            }
                        if let err = controller.accountSecurityError, !err.isEmpty {
                            Text(err)
                                .font(.caption)
                                .foregroundStyle(theme.palette.error)
                        }
                        Spacer()
                        Button(role: .destructive) {
                            Task {
                                let ok = await controller.disableTwoFactor(password: disablePassword, code: disableCode)
                                if ok {
                                    showDisableSheet = false
                                }
                            }
                        } label: {
                            Text(controller.twoFactorDisableBusy ? "正在关闭…" : "确认关闭两步验证")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(controller.twoFactorDisableBusy || disablePassword.isEmpty || disableCode.count != 6)
                    }
                    .padding(20)
                    .navigationTitle("关闭两步验证")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("取消") { showDisableSheet = false }
                        }
                    }
                }
                .presentationDetents([.medium])
            }
        }
    }

    private var formattedStatusMessage: String? {
        switch controller.accountSecurityStatusMessage {
        case "two_factor_enabled": return "两步验证（2FA）已成功开启。"
        case "two_factor_disabled": return "两步验证（2FA）已关闭。"
        default: return nil
        }
    }

    static func formatSecret(_ raw: String) -> String {
        let clean = raw.replacingOccurrences(of: " ", with: "").trimmingCharacters(in: .whitespacesAndNewlines)
        var groups: [String] = []
        var idx = clean.startIndex
        while idx < clean.endIndex {
            let end = clean.index(idx, offsetBy: 4, limitedBy: clean.endIndex) ?? clean.endIndex
            groups.append(String(clean[idx..<end]))
            idx = end
        }
        return groups.joined(separator: " ")
    }
}

/// Offline CoreImage QR code renderer for `otpauth://` URIs.
struct TwoFactorQrCodeImageView: View {
    let content: String

    var body: some View {
        #if canImport(CoreImage) && canImport(UIKit)
        if let image = generateQr(from: content) {
            Image(uiImage: image)
                .interpolation(.none)
                .resizable()
                .scaledToFit()
                .frame(width: 168, height: 168)
                .padding(10)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        #endif
    }

    #if canImport(CoreImage) && canImport(UIKit)
    private func generateQr(from text: String) -> UIImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(text.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 8, y: 8))
        let context = CIContext()
        guard let cgImage = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cgImage)
    }
    #endif
}

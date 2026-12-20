import SwiftUI

struct ServerOnboardingView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var serverUrlInput: String = "https://"
    @State private var showServerQrScanner: Bool = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                // Brand Header
                HStack(spacing: 12) {
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(theme.palette.primary)
                        .frame(width: 44, height: 44)
                        .overlay(
                            Image(systemName: "cloud")
                                .font(.title3.weight(.semibold))
                                .foregroundStyle(theme.palette.onPrimary)
                        )
                    VStack(alignment: .leading, spacing: 2) {
                        Text("SimplePoint")
                            .font(.title2.bold())
                            .foregroundStyle(theme.palette.onSurface)
                        Text("企业级自托管移动工作台")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }
                .padding(.top, 8)

                if let expired = controller.sessionExpiredNotice, !expired.isEmpty {
                    SimplePointErrorBanner(message: expired)
                }
                if let error = controller.onboardingError, !error.isEmpty {
                    SimplePointErrorBanner(message: error)
                }

                // Server Discovery Card
                SimplePointCard {
                    Text("连接服务器")
                        .font(.headline)
                        .foregroundStyle(theme.palette.onSurface)
                    Text("输入您的 SimplePoint 域名或网关地址，系统将自动探测 /.well-known/simplepoint-mobile 契约。")
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)

                    TextField("https://portal.example.com", text: $serverUrlInput)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .keyboardType(.URL)
                        .padding(12)
                        .background(theme.palette.surfaceContainer)
                        .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous)
                                .stroke(theme.palette.outline, lineWidth: 1)
                        )

                    Button {
                        Task { await controller.connectServer(rawUrl: serverUrlInput) }
                    } label: {
                        HStack {
                            if controller.connectingServer {
                                ProgressView().tint(theme.palette.onPrimary)
                            } else {
                                Text("探测并连接服务器").fontWeight(.semibold)
                            }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(theme.palette.primary)
                        .foregroundStyle(theme.palette.onPrimary)
                        .clipShape(RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous))
                    }
                    .disabled(controller.connectingServer || serverUrlInput.trimmingCharacters(in: .whitespaces).isEmpty)

                    Button {
                        showServerQrScanner = true
                    } label: {
                        Label("扫码连接服务器", systemImage: "qrcode.viewfinder")
                            .font(.subheadline.weight(.medium))
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .foregroundStyle(theme.palette.primary)
                            .background(theme.palette.surfaceContainer)
                            .clipShape(RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous)
                                    .stroke(theme.palette.outlineVariant, lineWidth: 1)
                            )
                    }
                    .disabled(controller.connectingServer)
                }

                // Active Server PKCE Login Card
                if let active = controller.activeServer {
                    SimplePointCard {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(active.displayName)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text(active.baseUrl)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            Spacer()
                            SimplePointStatusBadge(label: active.deploymentMode.uppercased(), tone: .info)
                        }

                        Text("将通过系统浏览器安全完成 OAuth 2.1 PKCE 登录，不经由内嵌 WebView 接触您的密码。")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)

                        Button {
                            Task { await controller.startSystemBrowserLogin() }
                        } label: {
                            Label("使用系统浏览器登录此服务器", systemImage: "lock.open")
                                .fontWeight(.semibold)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(theme.palette.primary)
                                .foregroundStyle(theme.palette.onPrimary)
                                .clipShape(RoundedRectangle(cornerRadius: theme.shapes.buttonRadius, style: .continuous))
                        }
                    }
                }

                // Saved Servers Directory
                if !controller.servers.isEmpty {
                    Text("已保存的服务器")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                        .padding(.top, 4)

                    ForEach(controller.servers) { profile in
                        let isSelected = profile.serverId == controller.activeServerId
                        SimplePointCard {
                            HStack {
                                VStack(alignment: .leading, spacing: 3) {
                                    HStack(spacing: 6) {
                                        Text(profile.displayName)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                        if isSelected {
                                            SimplePointStatusBadge(label: "当前", tone: .primary)
                                        }
                                    }
                                    Text(profile.baseUrl)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Spacer()
                                if !isSelected {
                                    Button("切换") {
                                        Task { await controller.selectServer(profile.serverId) }
                                    }
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(theme.palette.primary)
                                }
                                Button(role: .destructive) {
                                    Task { await controller.removeServer(profile.serverId) }
                                } label: {
                                    Image(systemName: "trash")
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            .padding(20)
        }
        .background(theme.palette.workspace.ignoresSafeArea())
        .onAppear {
            if let existing = controller.activeServer?.baseUrl, !existing.isEmpty {
                serverUrlInput = existing
            }
        }
        .fullScreenCover(isPresented: $showServerQrScanner) {
            QrScannerSheetView(
                title: "扫码连接服务器",
                onScanned: { raw in
                    showServerQrScanner = false
                    if let serverUrl = controller.extractServerUrl(from: raw), !serverUrl.isEmpty {
                        serverUrlInput = serverUrl
                        Task { await controller.connectServer(rawUrl: serverUrl) }
                    } else {
                        controller.onboardingError = "未识别到有效的 SimplePoint 服务器地址"
                    }
                },
                onDismiss: {
                    showServerQrScanner = false
                }
            )
        }
    }
}

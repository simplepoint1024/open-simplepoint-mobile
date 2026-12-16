import SwiftUI

struct MainShellView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var showTenantSheet: Bool = false
    @State private var showAnalyticsSheet: Bool = false
    @State private var showAttendanceSheet: Bool = false

    var body: some View {
        NavigationStack {
            TabView(selection: $controller.activeTab) {
                ForEach(controller.visibleTabs, id: \.self) { tab in
                    tabContent(for: tab)
                        .tabItem {
                            Label(tab.title, systemImage: tab.systemImage)
                        }
                        .badge(tab == .home && controller.unreadNotificationsCount > 0 ? Int(min(controller.unreadNotificationsCount, 99)) : 0)
                        .tag(tab)
                }
            }
            .tint(theme.palette.primary)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    Button {
                        if controller.tenants.count > 1 { showTenantSheet = true }
                    } label: {
                        VStack(spacing: 1) {
                            HStack(spacing: 4) {
                                Text(controller.activeTenant?.tenantName.isEmpty == false ? controller.activeTenant!.tenantName : (controller.activeServer?.displayName ?? "SimplePoint"))
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                if controller.tenants.count > 1 {
                                    Image(systemName: "chevron.down")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                            if let serverName = controller.activeServer?.displayName {
                                Text(serverName)
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        .sheet(isPresented: $showTenantSheet) {
            NavigationStack {
                List(controller.tenants) { tenant in
                    let isCurrent = tenant.tenantId == controller.activeTenant?.tenantId
                    Button {
                        showTenantSheet = false
                        if !isCurrent {
                            Task { await controller.switchTenant(tenant) }
                        }
                    } label: {
                        HStack {
                            VStack(alignment: .leading) {
                                Text(tenant.tenantName.isEmpty ? tenant.tenantId : tenant.tenantName)
                                    .foregroundStyle(theme.palette.onSurface)
                                Text(tenant.tenantType)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            Spacer()
                            if isCurrent {
                                SimplePointStatusBadge(label: "当前", tone: .primary)
                            }
                        }
                    }
                }
                .navigationTitle("切换工作空间 / 租户")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("关闭") { showTenantSheet = false }
                    }
                }
            }
            .presentationDetents([.medium])
        }
        .fullScreenCover(isPresented: $showAnalyticsSheet) {
            AnalyticsCockpitView(controller: controller) {
                showAnalyticsSheet = false
            }
        }
        .fullScreenCover(isPresented: $showAttendanceSheet) {
            AttendanceView(controller: controller) {
                showAttendanceSheet = false
            }
        }
        .fullScreenCover(isPresented: Binding(
            get: { controller.appRuntimePageOpen },
            set: { if !$0 { controller.closePublishedPage() } }
        )) {
            if controller.appEditorOpen {
                AppRuntimeFormView(controller: controller) {
                    controller.closePublishedEditor()
                }
            } else {
                AppRuntimeListView(controller: controller) {
                    controller.closePublishedPage()
                }
            }
        }
        .fullScreenCover(isPresented: Binding(
            get: { controller.workflowDetail != nil },
            set: { if !$0 { controller.closeWorkflowDetail() } }
        )) {
            if let detail = controller.workflowDetail {
                WorkflowDetailView(
                    detail: detail,
                    onClose: { controller.closeWorkflowDetail() },
                    onClaim: { id in Task { await controller.claimWorkflowTask(id) } },
                    onApprove: { id, comment in Task { await controller.approveWorkflowTask(id, comment: comment) } },
                    onReject: { id, reason in Task { await controller.rejectWorkflowTask(id, reason: reason) } },
                    onWithdraw: { id, reason in Task { await controller.withdrawWorkflowInstance(id, reason: reason) } }
                )
            }
        }
        .sheet(isPresented: Binding(
            get: { controller.qrLoginTicket != nil },
            set: { if !$0 { Task { await controller.rejectQrLogin() } } }
        )) {
            NavigationStack {
                VStack(alignment: .leading, spacing: 14) {
                    Label("确认登录网页端", systemImage: "laptopcomputer")
                        .font(.headline)
                    Text("请确认是否为本人操作，确认后将在目标浏览器登录当前账号。")
                        .font(.subheadline)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    if let device = controller.qrLoginDeviceSummary, !device.isEmpty {
                        Text("目标设备：\(device)")
                            .font(.subheadline)
                    }
                    if let ip = controller.qrLoginClientIp, !ip.isEmpty {
                        Text("IP 地址：\(ip)")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                    Spacer()
                    Button {
                        Task { await controller.confirmQrLogin() }
                    } label: {
                        Text(controller.qrLoginSubmitting ? "正在确认…" : "确认登录")
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(controller.qrLoginSubmitting)
                    Button("拒绝 / 取消", role: .cancel) {
                        Task { await controller.rejectQrLogin() }
                    }
                    .frame(maxWidth: .infinity)
                }
                .padding(20)
                .navigationTitle("扫码登录确认")
                .navigationBarTitleDisplayMode(.inline)
            }
            .presentationDetents([.medium])
        }
        .alert("发现新版本", isPresented: Binding(
            get: { controller.showAppUpdatePrompt && controller.availableAppUpdateVersion != nil },
            set: { if !$0 { controller.dismissAppUpdatePrompt() } }
        )) {
            if let urlStr = controller.availableAppUpdateUrl, let url = URL(string: urlStr) {
                Button("立即下载更新") {
                    #if canImport(UIKit)
                    UIApplication.shared.open(url)
                    #endif
                }
            }
            if !controller.availableAppUpdateForced {
                Button("稍后提醒", role: .cancel) {
                    controller.dismissAppUpdatePrompt()
                }
            }
        } message: {
            let ver = controller.availableAppUpdateVersion ?? ""
            let build = controller.availableAppUpdateBuildNumber.map { " (Build \($0))" } ?? ""
            let notes = controller.availableAppUpdateNotes.map { "\n\($0)" } ?? ""
            Text("最新版本：v\(ver)\(build)\(notes)")
        }
        .fullScreenCover(isPresented: Binding(
            get: { controller.twoFactorSetupRequired || controller.twoFactorConfirmedRequiresRelogin },
            set: { _ in }
        )) {
            IosMandatoryTwoFactorView(controller: controller)
                .interactiveDismissDisabled(true)
        }
    }

    @ViewBuilder
    private func tabContent(for tab: MobileNavigationTab) -> some View {
        switch tab {
        case .home:
            HomeView(
                controller: controller,
                onOpenAnalytics: {
                    showAnalyticsSheet = true
                    Task { await controller.refreshAnalytics() }
                },
                onOpenAttendance: {
                    showAttendanceSheet = true
                    Task { await controller.refreshAttendance() }
                },
                onOpenRoute: { path in
                    if path?.contains("workflow") == true && controller.visibleTabs.contains(.workflow) {
                        controller.activeTab = .workflow
                    }
                }
            )
        case .workflow:
            WorkflowListView(controller: controller)
        case .apps:
            AppsDirectoryView(apps: controller.publishedApps) { appId, pageId in
                Task { await controller.openPublishedPage(applicationId: appId, pageId: pageId) }
            }
        case .contacts:
            ContactsView(controller: controller)
        case .profile:
            ProfileSettingsView(controller: controller)
        }
    }
}

private struct IosMandatoryTwoFactorView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var code: String = ""

    var body: some View {
        NavigationStack {
            VStack(alignment: .leading, spacing: 16) {
                Label("必须开启两步验证（2FA）", systemImage: "lock.shield")
                    .font(.title3.weight(.semibold))
                if controller.twoFactorConfirmedRequiresRelogin {
                    Text("两步验证已开启，请重新登录以激活受保护会话。")
                        .font(.subheadline)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    Button("重新登录") {
                        Task { await controller.logoutCurrentServer() }
                    }
                    .buttonStyle(.borderedProminent)
                } else {
                    Text("系统已开启“强制用户开启 2FA”安全策略。请立即绑定身份验证器以继续使用。")
                        .font(.subheadline)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    if let secret = controller.twoFactorSetupSecret, !secret.isEmpty {
                        SimplePointCard {
                            Text("1. 复制密钥并在身份验证器中添加账号")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                            Text(secret)
                                .font(.system(.body, design: .monospaced).weight(.semibold))
                                .textSelection(.enabled)
                        }
                        TextField("2. 输入 6 位动态验证码", text: $code)
                            .textFieldStyle(.roundedBorder)
                            .keyboardType(.numberPad)
                        Button("确认并开启") {
                            Task { await controller.confirmInlineTwoFactorSetup(code: code) }
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(controller.twoFactorSetupBusy || code.count != 6)
                    } else {
                        Button("应用内直接配置 2FA") {
                            Task { await controller.startInlineTwoFactorSetup() }
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(controller.twoFactorSetupBusy)
                        if let url = controller.twoFactorSetupUrl() {
                            Link("前往安全浏览器配置 2FA", destination: url)
                        }
                        Button("已完成配置，刷新状态") {
                            Task { await controller.refreshTwoFactorEnforcement() }
                        }
                    }
                    if let err = controller.accountSecurityError, !err.isEmpty {
                        Text(err)
                            .font(.caption)
                            .foregroundStyle(theme.palette.error)
                    }
                    Spacer()
                    Button("退出登录", role: .destructive) {
                        Task { await controller.logoutCurrentServer() }
                    }
                }
            }
            .padding(20)
            .navigationTitle("安全验证要求")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

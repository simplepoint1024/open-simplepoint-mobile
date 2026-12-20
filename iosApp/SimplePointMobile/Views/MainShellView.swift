import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

struct MainShellView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var showTenantSheet: Bool = false
    @State private var showAnalyticsSheet: Bool = false
    @State private var showAttendanceSheet: Bool = false
    @State private var showInvoiceWalletSheet: Bool = false
    @State private var showContentCenterSheet: Bool = false
    @State private var showAiAssistantSheet: Bool = false
    @State private var pendingAiPrompt: String? = nil
    @State private var showGlobalSearchSheet: Bool = false
    @State private var showQrScannerSheet: Bool = false
    @State private var scannedPlainText: String? = nil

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
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 4) {
                        if controller.hasAiAccess {
                            Button {
                                openAiAssistant(agentCode: nil, initialPrompt: nil)
                            } label: {
                                Image(systemName: "sparkles")
                                    .foregroundStyle(theme.palette.primary)
                            }
                            .accessibilityLabel("AI 助手")
                        }

                        Button {
                            showGlobalSearchSheet = true
                        } label: {
                            Image(systemName: "magnifyingglass")
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        .accessibilityLabel("全局搜索")

                        Menu {
                            Button {
                                showQrScannerSheet = true
                            } label: {
                                Label("扫一扫", systemImage: "qrcode.viewfinder")
                            }

                            if controller.hasAttendanceAccess {
                                Button {
                                    showAttendanceSheet = true
                                    Task { await controller.refreshAttendance() }
                                } label: {
                                    Label("考勤打卡", systemImage: "location.circle")
                                }
                            }
                        } label: {
                            Image(systemName: "ellipsis")
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                .padding(.leading, 4)
                        }
                        .accessibilityLabel("更多操作")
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
        .fullScreenCover(isPresented: $showInvoiceWalletSheet) {
            InvoiceWalletView(controller: controller) {
                showInvoiceWalletSheet = false
            }
        }
        .fullScreenCover(isPresented: $showContentCenterSheet) {
            ContentCenterView(
                controller: controller,
                onDismiss: {
                    controller.closeContentDetail()
                    showContentCenterSheet = false
                },
                onAskAi: { prompt in
                    showContentCenterSheet = false
                    openAiAssistant(agentCode: nil, initialPrompt: prompt)
                },
                onOpenRoute: { route in
                    showContentCenterSheet = false
                    Task { await routeQrOrPath(route) }
                }
            )
        }
        .fullScreenCover(isPresented: $showAiAssistantSheet) {
            AiAssistantView(
                controller: controller,
                initialPrompt: pendingAiPrompt,
                onConsumeInitialPrompt: { pendingAiPrompt = nil },
                onDismiss: { showAiAssistantSheet = false },
                onOpenRoute: { route in
                    showAiAssistantSheet = false
                    Task { await routeQrOrPath(route) }
                }
            )
        }
        .fullScreenCover(isPresented: $showGlobalSearchSheet) {
            GlobalSearchSheetView(
                controller: controller,
                onDismiss: { showGlobalSearchSheet = false },
                onOpenServerHit: { hit in
                    switch hit.type.uppercased() {
                    case "POLICY":
                        openContentCenter(kind: .policy, itemId: hit.id)
                    case "ANNOUNCEMENT":
                        openContentCenter(kind: .announcement, itemId: hit.id)
                    case "NEWS":
                        openContentCenter(kind: .news, itemId: hit.id)
                    case "CONTACT":
                        if controller.visibleTabs.contains(.contacts) {
                            controller.activeTab = .contacts
                            Task {
                                await controller.selectContactsSection("ORGANIZATION")
                                await controller.searchContactsMembers(hit.title)
                            }
                        }
                    case "KNOWLEDGE":
                        if controller.hasAiAccess {
                            openAiAssistant(agentCode: nil, initialPrompt: "请结合知识库资料《\(hit.title)》为我总结核心内容。")
                        } else {
                            Task { await routeQrOrPath(hit.url) }
                        }
                    default:
                        Task { await routeQrOrPath(hit.url) }
                    }
                },
                onAskAi: { q in
                    if controller.hasAiAccess {
                        openAiAssistant(agentCode: nil, initialPrompt: q.isEmpty ? nil : q)
                    }
                },
                onOpenApp: { app in
                    if let appId = app.applicationId, let pageId = app.pageId {
                        Task { await controller.openPublishedPage(applicationId: appId, pageId: pageId) }
                    } else if !app.path.isEmpty {
                        Task { await routeQrOrPath(app.path) }
                    }
                },
                onOpenWorkflowTask: { task in
                    if controller.visibleTabs.contains(.workflow) {
                        controller.activeTab = .workflow
                    }
                    Task { await controller.openWorkflowTaskById(task.id) }
                },
                onOpenWorkflowInstance: { inst in
                    if controller.visibleTabs.contains(.workflow) {
                        controller.activeTab = .workflow
                    }
                    Task { await controller.openWorkflowInstanceById(inst.id) }
                },
                onOpenMember: { member in
                    if controller.visibleTabs.contains(.contacts) {
                        controller.activeTab = .contacts
                        Task {
                            await controller.selectContactsSection("ORGANIZATION")
                            await controller.searchContactsMembers(member.name)
                        }
                    }
                },
                onOpenExternalContact: { contact in
                    if controller.visibleTabs.contains(.contacts) {
                        controller.activeTab = .contacts
                        Task {
                            await controller.selectContactsSection("EXTERNAL")
                            await controller.searchContactsExternal(contact.name)
                        }
                    }
                },
                onOpenTodo: { todo in
                    if let link = todo.linkPath, !link.isEmpty {
                        Task { await routeQrOrPath(link) }
                    } else {
                        controller.activeTab = .home
                    }
                }
            )
        }
        .fullScreenCover(isPresented: $showQrScannerSheet) {
            QrScannerSheetView(
                title: "扫描二维码 / 条形码",
                onScanned: { raw in
                    showQrScannerSheet = false
                    Task { await routeQrOrPath(raw) }
                },
                onDismiss: {
                    showQrScannerSheet = false
                }
            )
        }
        .alert("扫码结果", isPresented: Binding(
            get: { scannedPlainText != nil },
            set: { if !$0 { scannedPlainText = nil } }
        )) {
            if let value = scannedPlainText {
                Button("复制内容") {
                    #if canImport(UIKit)
                    UIPasteboard.general.string = value
                    #endif
                    scannedPlainText = nil
                }
            }
            Button("关闭", role: .cancel) {
                scannedPlainText = nil
            }
        } message: {
            Text(scannedPlainText ?? "")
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
                onOpenAnalytics: { dashId in
                    showAnalyticsSheet = true
                    Task {
                        if let dashId, !dashId.isEmpty {
                            await controller.selectAnalyticsDashboard(dashId)
                        } else {
                            await controller.refreshAnalytics()
                        }
                    }
                },
                onOpenAttendance: {
                    showAttendanceSheet = true
                    Task { await controller.refreshAttendance() }
                },
                onOpenInvoiceWallet: {
                    showInvoiceWalletSheet = true
                    Task { await controller.refreshInvoiceWallet() }
                },
                onOpenContentCenter: { kind in
                    openContentCenter(kind: kind, itemId: nil)
                },
                onOpenContentDetail: { kind, itemId in
                    openContentCenter(kind: kind, itemId: itemId)
                },
                onOpenAiAssistant: { agentCode, prompt in
                    openAiAssistant(agentCode: agentCode, initialPrompt: prompt)
                },
                onOpenGlobalSearch: {
                    showGlobalSearchSheet = true
                },
                onOpenPublishedPage: { appId, pageId in
                    Task { await controller.openPublishedPage(applicationId: appId, pageId: pageId) }
                },
                onOpenWorkflowPending: {
                    if controller.visibleTabs.contains(.workflow) {
                        controller.activeTab = .workflow
                        Task { await controller.loadWorkflowTab(.pending, keyword: nil) }
                    }
                },
                onOpenWorkflowTaskId: { taskId in
                    if controller.visibleTabs.contains(.workflow) {
                        controller.activeTab = .workflow
                    }
                    Task { await controller.openWorkflowTaskById(taskId) }
                },
                onOpenWorkflowInstanceId: { instId in
                    if controller.visibleTabs.contains(.workflow) {
                        controller.activeTab = .workflow
                    }
                    Task { await controller.openWorkflowInstanceById(instId) }
                },
                onOpenContacts: {
                    if controller.visibleTabs.contains(.contacts) {
                        controller.activeTab = .contacts
                    }
                },
                onOpenRoute: { path in
                    guard let path, !path.isEmpty else { return }
                    Task { await routeQrOrPath(path) }
                }
            )
        case .workflow:
            WorkflowListView(controller: controller)
        case .apps:
            AppsDirectoryView(
                apps: controller.publishedApps,
                hasContentAccess: controller.hasContentAccess,
                hasAiAccess: controller.hasAiAccess,
                onOpenContentCenter: { kind in
                    openContentCenter(kind: kind, itemId: nil)
                },
                onOpenAiAssistant: {
                    openAiAssistant(agentCode: nil, initialPrompt: nil)
                }
            ) { appId, pageId in
                Task { await controller.openPublishedPage(applicationId: appId, pageId: pageId) }
            }
        case .contacts:
            ContactsView(controller: controller)
        case .profile:
            ProfileSettingsView(controller: controller)
        }
    }

    private func openContentCenter(kind: ContentCategoryTab, itemId: String?) {
        showGlobalSearchSheet = false
        showAiAssistantSheet = false
        showContentCenterSheet = true
        Task {
            if let itemId, !itemId.isEmpty {
                await controller.openContentDetail(kind: kind, id: itemId)
            } else {
                controller.closeContentDetail()
                await controller.loadContentList(kind: kind, keyword: "", append: false)
            }
        }
    }

    private func openAiAssistant(agentCode: String?, initialPrompt: String?) {
        showGlobalSearchSheet = false
        showContentCenterSheet = false
        pendingAiPrompt = initialPrompt?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false ? initialPrompt : nil
        showAiAssistantSheet = true
        Task { await controller.loadAiBootstrap(preferredAgentCode: agentCode) }
    }

    @MainActor
    private func routeQrOrPath(_ raw: String) async {
        await controller.handleScannedQrPayload(
            raw,
            onOpenAnalytics: { dashboardId in
                showAnalyticsSheet = true
                Task {
                    if let dashboardId, !dashboardId.isEmpty {
                        await controller.selectAnalyticsDashboard(dashboardId)
                    } else {
                        await controller.refreshAnalytics()
                    }
                }
            },
            onOpenAttendance: {
                showAttendanceSheet = true
                Task { await controller.refreshAttendance() }
            },
            onOpenInvoiceWallet: {
                showInvoiceWalletSheet = true
                Task { await controller.refreshInvoiceWallet() }
            },
            onOpenContent: { rawKind, itemId in
                let tab: ContentCategoryTab = {
                    switch rawKind.uppercased() {
                    case "POLICY", "POLICIES": return .policy
                    case "NEWS": return .news
                    default: return .announcement
                    }
                }()
                openContentCenter(kind: tab, itemId: itemId)
            },
            onOpenAiAssistant: { agentCode, initialPrompt in
                if controller.hasAiAccess {
                    openAiAssistant(agentCode: agentCode, initialPrompt: initialPrompt)
                }
            },
            onPlainValue: { plain in
                scannedPlainText = plain
            }
        )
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
                    Text("系统已开启“强制用户开启 2FA”安全策略。请立即在应用内绑定身份验证器以继续使用。")
                        .font(.subheadline)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    if let secret = controller.twoFactorSetupSecret, !secret.isEmpty {
                        if let otpauth = controller.twoFactorSetupOtpauthUrl, let url = URL(string: otpauth) {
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
                        SimplePointCard {
                            Text("1. 复制密钥并在身份验证器中添加账号")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                            Text(TwoFactorSettingsView.formatSecret(secret))
                                .font(.system(.body, design: .monospaced).weight(.semibold))
                                .textSelection(.enabled)
                        }
                        TextField("2. 输入 6 位动态验证码", text: $code)
                            .textFieldStyle(.roundedBorder)
                            .keyboardType(.numberPad)
                            .onChange(of: code) { _, next in
                                code = String(next.filter(\.isNumber).prefix(6))
                            }
                        Button("确认并开启") {
                            Task { await controller.confirmInlineTwoFactorSetup(code: code) }
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(controller.twoFactorSetupBusy || code.count != 6)
                    } else {
                        Button(controller.twoFactorSetupBusy ? "正在生成密钥…" : "获取 2FA 绑定密钥") {
                            Task { await controller.startInlineTwoFactorSetup() }
                        }
                        .buttonStyle(.borderedProminent)
                        .disabled(controller.twoFactorSetupBusy)
                        Button("刷新状态") {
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
            .task {
                if controller.twoFactorSetupSecret == nil && !controller.twoFactorSetupBusy && !controller.twoFactorConfirmedRequiresRelogin {
                    await controller.startInlineTwoFactorSetup()
                }
            }
        }
    }
}

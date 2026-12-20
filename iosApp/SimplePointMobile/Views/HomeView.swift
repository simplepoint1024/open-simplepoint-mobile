import SwiftUI

struct HomeView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onOpenAnalytics: (String?) -> Void
    let onOpenAttendance: () -> Void
    let onOpenInvoiceWallet: () -> Void
    let onOpenContentCenter: (ContentCategoryTab) -> Void
    let onOpenContentDetail: (ContentCategoryTab, String) -> Void
    let onOpenAiAssistant: (String?, String?) -> Void
    let onOpenGlobalSearch: () -> Void
    let onOpenPublishedPage: (String, String) -> Void
    let onOpenWorkflowPending: () -> Void
    let onOpenWorkflowTaskId: (String) -> Void
    let onOpenWorkflowInstanceId: (String) -> Void
    let onOpenContacts: () -> Void
    let onOpenRoute: (String?) -> Void

    @State private var showCreateTodoSheet: Bool = false
    @State private var newTodoTitle: String = ""
    @State private var newTodoContent: String = ""
    @State private var newTodoPriority: Int = 1
    @State private var selectedNotification: NotificationItem? = nil

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 14) {
                if controller.homeLoading {
                    ProgressView()
                        .frame(maxWidth: .infinity)
                }

                if !controller.isNetworkOnline || controller.homeFromOfflineCache {
                    SimplePointCard {
                        HStack(spacing: 10) {
                            Image(systemName: "wifi.slash")
                                .foregroundStyle(.orange)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("当前处于离线模式")
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                Text("正在显示本地只读缓存，恢复网络后将自动同步")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            Spacer()
                        }
                    }
                }

                if let latestVer = controller.availableAppUpdateVersion, !latestVer.isEmpty {
                    SimplePointCard {
                        HStack(spacing: 10) {
                            Image(systemName: "arrow.down.app")
                                .foregroundStyle(theme.palette.primary)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("发现新版本 v\(latestVer)")
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                if let notes = controller.availableAppUpdateNotes, !notes.isEmpty {
                                    Text(notes)
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                        .lineLimit(2)
                                }
                            }
                            Spacer()
                            if !controller.availableAppUpdateForced {
                                Button("稍后") { controller.dismissAppUpdateBanner() }
                                    .font(.caption)
                            }
                            if let urlStr = controller.availableAppUpdateUrl, let url = URL(string: urlStr) {
                                Link("更新", destination: url)
                                    .font(.caption.weight(.semibold))
                            }
                        }
                    }
                }

                if let error = controller.homeError, !error.isEmpty {
                    SimplePointErrorBanner(message: error)
                }

                // Dynamic 4-Space Enterprise Portal Widgets (in exact portal order)
                let portalHasAttendance = controller.portalWidgets.contains { $0.widgetType == "attendance.quick-punch" }
                let portalHasContent = controller.portalWidgets.contains {
                    $0.widgetType == "content.announcements" || $0.widgetType == "content.policies" || $0.widgetType == "content.news-feed"
                }
                if !controller.portalWidgets.isEmpty || controller.portalActiveOption != nil {
                    PortalWidgetsView(
                        controller: controller,
                        onOpenAnalytics: onOpenAnalytics,
                        onOpenAttendance: onOpenAttendance,
                        onOpenContentCenter: onOpenContentCenter,
                        onOpenContentDetail: onOpenContentDetail,
                        onOpenAiAssistant: onOpenAiAssistant,
                        onOpenGlobalSearch: onOpenGlobalSearch,
                        onOpenPublishedPage: onOpenPublishedPage,
                        onOpenWorkflowPending: onOpenWorkflowPending,
                        onOpenWorkflowTaskId: onOpenWorkflowTaskId,
                        onOpenWorkflowInstanceId: onOpenWorkflowInstanceId,
                        onOpenContacts: onOpenContacts,
                        onOpenRoute: onOpenRoute
                    )
                }

                // Enterprise Content Center shortcut when not already embedded in portal
                if controller.hasContentAccess && !portalHasContent {
                    Button {
                        onOpenContentCenter(.announcement)
                    } label: {
                        SimplePointCard {
                            HStack(spacing: 12) {
                                Image(systemName: "megaphone")
                                    .font(.title3)
                                    .foregroundStyle(theme.palette.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("企业内容中心")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                    Text("通知公告 · 规章制度 · 新闻动态")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }

                // Overview Metrics Grid
                HStack {
                    Text("工作台概览")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    Button {
                        Task { await controller.refreshWorkspace() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }

                LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                    SimplePointMetricTile(label: "进行中事项", value: "\(controller.activeItemsCount)", tone: .primary)
                    SimplePointMetricTile(
                        label: "已逾期事项",
                        value: "\(controller.overdueItemsCount)",
                        tone: controller.overdueItemsCount > 0 ? .danger : .neutral
                    )
                    SimplePointMetricTile(label: "待处理待办", value: "\(controller.pendingTodosCount)", tone: .warning)
                    SimplePointMetricTile(
                        label: "未读通知",
                        value: "\(controller.unreadNotificationsCount)",
                        tone: controller.unreadNotificationsCount > 0 ? .info : .neutral
                    )
                }

                // Authorized Attendance Entry (strictly from server capabilities)
                if controller.hasAttendanceAccess && !portalHasAttendance {
                    Button(action: onOpenAttendance) {
                        SimplePointCard {
                            HStack(spacing: 12) {
                                Image(systemName: "location.circle")
                                    .font(.title3)
                                    .foregroundStyle(theme.palette.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("考勤打卡")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                    Text("服务端授时 · GPS 围栏 / 企业 Wi-Fi 打卡与月度统计")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }

                // Authorized Invoice Wallet Entry (strictly from server capabilities)
                if controller.hasInvoiceAccess {
                    Button(action: onOpenInvoiceWallet) {
                        SimplePointCard {
                            HStack(spacing: 12) {
                                Image(systemName: "doc.text.fill")
                                    .font(.title3)
                                    .foregroundStyle(theme.palette.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    HStack(spacing: 6) {
                                        Text("我的票夹")
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundStyle(theme.palette.onSurface)
                                        if let sum = controller.invoiceSummary, sum.availableCount > 0 {
                                            SimplePointStatusBadge(
                                                label: String(format: "%lld张 · ¥%.2f", sum.availableCount, sum.ownAvailableGross),
                                                tone: .success
                                            )
                                        }
                                    }
                                    Text("导入数电 PDF/XML/OFD · 同事共享与拆票报销")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }

                // Authorized Cross-App Analytics Entry
                if controller.hasAnalyticsAccess {
                    Button {
                        onOpenAnalytics(nil)
                    } label: {
                        SimplePointCard {
                            HStack(spacing: 12) {
                                Image(systemName: "chart.bar.xaxis")
                                    .font(.title3)
                                    .foregroundStyle(theme.palette.primary)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("跨应用数据驾驶舱")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                    Text("查看已授权 KPI 指标、分布图表与预警列表")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }

                // Personal Todos (Full Create / Complete / Reopen / Delete)
                HStack {
                    Text("近期个人待办")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    Button {
                        newTodoTitle = ""
                        newTodoContent = ""
                        newTodoPriority = 1
                        showCreateTodoSheet = true
                    } label: {
                        Label("新建待办", systemImage: "plus")
                            .font(.caption.weight(.medium))
                            .foregroundStyle(theme.palette.primary)
                    }
                }
                if controller.todos.isEmpty {
                    SimplePointCard {
                        Text("暂无个人待办，点击右上角快速新建")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                } else {
                    ForEach(controller.todos.prefix(8)) { todo in
                        let isManual = todo.source?.uppercased() == "MANUAL"
                        let isDone = todo.status.uppercased() == "DONE"
                        SimplePointCard {
                            HStack(spacing: 8) {
                                if isManual {
                                    Button {
                                        Task { await controller.toggleTodoComplete(todo) }
                                    } label: {
                                        Image(systemName: isDone ? "checkmark.circle.fill" : "circle")
                                            .foregroundStyle(isDone ? theme.palette.primary : theme.palette.onSurfaceVariant)
                                    }
                                    .buttonStyle(.plain)
                                }
                                Button {
                                    if !isManual { onOpenRoute(todo.linkPath) }
                                } label: {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(todo.title)
                                            .font(.subheadline.weight(.medium))
                                            .strikethrough(isDone)
                                            .foregroundStyle(isDone ? theme.palette.onSurfaceVariant : theme.palette.onSurface)
                                            .lineLimit(1)
                                        if let content = todo.content, !content.isEmpty {
                                            Text(content)
                                                .font(.caption)
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                                .lineLimit(2)
                                        }
                                    }
                                }
                                .buttonStyle(.plain)
                                Spacer()
                                SimplePointStatusBadge(label: todo.status, tone: .fromStatus(todo.status))
                                if isManual {
                                    Button(role: .destructive) {
                                        Task { await controller.deleteTodo(todo) }
                                    } label: {
                                        Image(systemName: "trash")
                                            .font(.caption)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            if let due = todo.dueAt, !due.isEmpty {
                                Text("截止：\(due)")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Notification Inbox
                HStack {
                    Text("系统消息通知")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    if controller.unreadNotificationsCount > 0 {
                        Button("全部已读") {
                            Task { await controller.markAllNotificationsRead() }
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                    }
                }

                if controller.notifications.isEmpty {
                    SimplePointEmptyState(
                        title: "暂无系统通知",
                        subtitle: "流程审批和业务提醒到达后会显示在这里",
                        systemImage: "bell"
                    )
                } else {
                    ForEach(controller.notifications) { item in
                        Button {
                            selectedNotification = item
                            if !item.read {
                                Task { await controller.markNotificationRead(item.id) }
                            }
                        } label: {
                            SimplePointCard {
                                HStack {
                                    Text(item.title)
                                        .font(.subheadline.weight(item.read ? .regular : .semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                        .lineLimit(1)
                                    Spacer()
                                    if !item.read {
                                        SimplePointStatusBadge(label: "未读", tone: .primary)
                                    }
                                }
                                if let content = item.content, !content.isEmpty {
                                    Text(content)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                        .lineLimit(3)
                                }
                                HStack {
                                    SimplePointStatusBadge(label: item.category, tone: .fromStatus(item.priority))
                                    Spacer()
                                    if let published = item.publishAt {
                                        Text(published)
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(16)
        }
        .background(theme.palette.workspace.ignoresSafeArea())
        .refreshable {
            await controller.refreshWorkspace()
        }
        .sheet(item: $selectedNotification) { item in
            NavigationStack {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(item.title)
                            .font(.headline)
                            .foregroundStyle(theme.palette.onSurface)
                        HStack(spacing: 8) {
                            SimplePointStatusBadge(label: item.category, tone: .fromStatus(item.priority))
                            if let published = item.publishAt, !published.isEmpty {
                                Text(published)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                        Text((item.content ?? "").isEmpty ? "暂无补充正文内容。" : (item.content ?? ""))
                            .font(.body)
                            .foregroundStyle(theme.palette.onSurface)
                            .textSelection(.enabled)
                        if let link = item.linkUrl, !link.isEmpty {
                            Button {
                                selectedNotification = nil
                                onOpenRoute(link)
                            } label: {
                                Label("去处理 / 查看关联内容", systemImage: "arrow.up.right.square")
                                    .frame(maxWidth: .infinity)
                            }
                            .buttonStyle(.borderedProminent)
                            .padding(.top, 8)
                        }
                    }
                    .padding(16)
                }
                .navigationTitle("通知详情")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("关闭") { selectedNotification = nil }
                    }
                }
            }
            .presentationDetents([.medium, .large])
        }
        .sheet(isPresented: $showCreateTodoSheet) {
            NavigationStack {
                Form {
                    TextField("待办标题", text: $newTodoTitle)
                    TextField("补充说明（可选）", text: $newTodoContent)
                    Picker("优先级", selection: $newTodoPriority) {
                        Text("低").tag(0)
                        Text("普通").tag(1)
                        Text("高").tag(2)
                        Text("紧急").tag(3)
                    }
                }
                .navigationTitle("新建个人待办")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("取消") { showCreateTodoSheet = false }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("创建") {
                            let title = newTodoTitle.trimmingCharacters(in: .whitespacesAndNewlines)
                            let content = newTodoContent.trimmingCharacters(in: .whitespacesAndNewlines)
                            showCreateTodoSheet = false
                            Task {
                                await controller.createTodo(
                                    title: title,
                                    content: content.isEmpty ? nil : content,
                                    priority: newTodoPriority
                                )
                            }
                        }
                        .disabled(newTodoTitle.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
            .presentationDetents([.medium])
        }
    }
}

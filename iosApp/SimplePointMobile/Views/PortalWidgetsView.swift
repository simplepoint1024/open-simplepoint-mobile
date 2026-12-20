import SwiftUI

/// Dynamic 4-space Enterprise Portal Renderer for iOS matching Android `PortalV2WidgetCards`
/// & `PortalNewWidgetCards` 1:1 across SYSTEM, PLATFORM, TENANT, and PERSONAL portals.
struct PortalWidgetsView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onOpenAnalytics: (String?) -> Void
    let onOpenAttendance: () -> Void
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

    @State private var showPortalSwitcher: Bool = false

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            if let activePortal = controller.portalActiveOption {
                HStack(spacing: 8) {
                    HStack(spacing: 6) {
                        Image(systemName: "rectangle.3.group")
                            .font(.caption)
                            .foregroundStyle(theme.palette.primary)
                        Text(activePortal.name)
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                            .lineLimit(1)
                    }
                    Spacer()
                    if controller.portalCanSwitch && controller.portalAvailableOptions.count > 1 {
                        Button {
                            showPortalSwitcher = true
                        } label: {
                            Label("切换门户", systemImage: "arrow.left.arrow.right")
                                .font(.caption.weight(.medium))
                                .foregroundStyle(theme.palette.primary)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(theme.palette.surface)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                        .stroke(theme.palette.outlineVariant, lineWidth: 1)
                )
            }

            ForEach(controller.portalWidgets) { widget in
                renderWidget(widget)
            }
        }
        .sheet(isPresented: $showPortalSwitcher) {
            NavigationStack {
                List(controller.portalAvailableOptions) { opt in
                    let isCurrent = opt.id == controller.portalActiveOption?.id
                    Button {
                        showPortalSwitcher = false
                        if !isCurrent {
                            Task { await controller.switchPortal(opt.id) }
                        }
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(opt.name)
                                    .foregroundStyle(theme.palette.onSurface)
                                if let summary = opt.summary, !summary.isEmpty {
                                    Text(summary)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                        .lineLimit(2)
                                }
                            }
                            Spacer()
                            if isCurrent {
                                SimplePointStatusBadge(label: "当前", tone: .primary)
                            }
                        }
                    }
                }
                .navigationTitle("切换门户")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("关闭") { showPortalSwitcher = false }
                    }
                }
            }
            .presentationDetents([.medium])
        }
    }

    @ViewBuilder
    private func renderWidget(_ widget: PortalWidgetItem) -> some View {
        switch widget.widgetType {
        case "platform.welcome":
            welcomeCard(widget)
        case "platform.section":
            sectionDividerCard(widget)
        case "platform.local-context":
            localContextCard(widget)
        case "platform.quick-apps":
            quickAppsCard(widget)
        case "platform.quick-links":
            quickLinksCard(widget)
        case "content.banner-carousel":
            PortalBannerCarouselSwiftCard(widget: widget, onOpenRoute: onOpenRoute)
        case "content.announcements":
            contentFeedCard(widget, kind: .announcement, fallbackTitle: "企业通知公告")
        case "content.policies":
            contentFeedCard(widget, kind: .policy, fallbackTitle: "规章制度速查")
        case "content.news-feed":
            contentFeedCard(widget, kind: .news, fallbackTitle: "企业新闻动态")
        case "content.markdown":
            markdownCard(widget)
        case "ai.agent-chat", "ai.assistant-entry":
            aiAgentCard(widget)
        case "attendance.quick-punch":
            if controller.hasAttendanceAccess {
                attendanceShortcutCard(widget)
            }
        case "workflow.approval-center":
            approvalCenterCard(widget)
        case "personal.schedule-agenda":
            scheduleAgendaCard(widget)
        case "contacts.team-directory":
            teamDirectoryCard(widget)
        case "storage.featured-docs":
            featuredDocsCard(widget)
        case "analytics.dashboard", "analytics.widget-slice":
            analyticsEmbedCard(widget)
        case "app.form-list":
            formListCard(widget)
        case "app.form-quick-create":
            formQuickCreateCard(widget)
        case "app.metric-card":
            metricCard(widget)
        case "layout.tabs":
            PortalTabContainerSwiftCard(
                widget: widget,
                renderChild: { child in AnyView(renderWidget(child)) }
            )
        case "infra.service-health", "infra.mq-overview", "infra.service-routes", "infra.config-changes", "ops.admin-health":
            infraMonitorCard(widget)
        default:
            EmptyView()
        }
    }

    private func welcomeCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .center) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(widget.title.isEmpty ? "你好，\(controller.userDisplayName)" : widget.title)
                            .font(.headline)
                            .foregroundStyle(theme.palette.onSurface)
                        let sub = widget.subtitle ?? [controller.activeTenant?.tenantName ?? "", controller.roles.first(where: { $0.roleId == controller.activeRoleId })?.displayName ?? ""]
                            .filter { !$0.isEmpty }
                            .joined(separator: " · ")
                        if !sub.isEmpty {
                            Text(sub)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                    }
                    Spacer()
                    if controller.hasAiAccess {
                        Button {
                            onOpenAiAssistant(nil, nil)
                        } label: {
                            Label("AI 助手", systemImage: "sparkles")
                                .font(.caption.weight(.semibold))
                                .padding(.horizontal, 10)
                                .padding(.vertical, 6)
                                .background(theme.palette.primary.opacity(0.14))
                                .foregroundStyle(theme.palette.primary)
                                .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                }
                HStack(spacing: 8) {
                    SimplePointStatusBadge(label: "\(controller.pendingTodosCount) 待办", tone: controller.pendingTodosCount > 0 ? .warning : .success)
                    SimplePointStatusBadge(label: "\(controller.unreadNotificationsCount) 未读", tone: controller.unreadNotificationsCount > 0 ? .info : .neutral)
                    Spacer()
                    Button("全局搜索", action: onOpenGlobalSearch)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                }
            }
        }
    }

    private func sectionDividerCard(_ widget: PortalWidgetItem) -> some View {
        HStack(spacing: 8) {
            RoundedRectangle(cornerRadius: 2)
                .fill(theme.palette.primary)
                .frame(width: 4, height: 16)
            Text(widget.title)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(theme.palette.onSurface)
            Spacer()
        }
        .padding(.top, 4)
    }

    private func localContextCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            HStack(spacing: 10) {
                Image(systemName: "calendar")
                    .foregroundStyle(theme.palette.primary)
                VStack(alignment: .leading, spacing: 2) {
                    Text(widget.title.isEmpty ? "当前工作空间" : widget.title)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Text(controller.activeTenant?.tenantName ?? controller.activeServer?.displayName ?? "")
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                }
                Spacer()
                if let type = controller.activeTenant?.tenantType, !type.isEmpty {
                    SimplePointStatusBadge(label: type, tone: .primary)
                }
            }
        }
    }

    @ViewBuilder
    private func quickAppsCard(_ widget: PortalWidgetItem) -> some View {
        let apps = Array(controller.publishedApps.prefix(8))
        if !apps.isEmpty {
            SimplePointCard {
                VStack(alignment: .leading, spacing: 10) {
                    Label(widget.title.isEmpty ? "常用应用" : widget.title, systemImage: "square.grid.2x2")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 4), spacing: 10) {
                        ForEach(apps) { app in
                            Button {
                                if let aid = app.applicationId, let pid = app.pageId {
                                    onOpenPublishedPage(aid, pid)
                                } else {
                                    onOpenRoute(app.path)
                                }
                            } label: {
                                VStack(spacing: 4) {
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .fill(theme.palette.primary.opacity(0.12))
                                        .frame(width: 40, height: 40)
                                        .overlay(
                                            Image(systemName: "app.fill")
                                                .foregroundStyle(theme.palette.primary)
                                        )
                                    Text(app.title)
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurface)
                                        .lineLimit(1)
                                }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func quickLinksCard(_ widget: PortalWidgetItem) -> some View {
        if !widget.quickLinks.isEmpty {
            SimplePointCard {
                VStack(alignment: .leading, spacing: 8) {
                    Label(widget.title.isEmpty ? "快捷链接" : widget.title, systemImage: "link")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    ForEach(widget.quickLinks) { link in
                        Button {
                            onOpenRoute(link.url)
                        } label: {
                            HStack {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(link.title)
                                        .font(.caption.weight(.medium))
                                        .foregroundStyle(theme.palette.onSurface)
                                    if let sub = link.subtitle, !sub.isEmpty {
                                        Text(sub)
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            .padding(.vertical, 3)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private func contentFeedCard(_ widget: PortalWidgetItem, kind: ContentCategoryTab, fallbackTitle: String) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Label(widget.title.isEmpty ? fallbackTitle : widget.title, systemImage: kind.systemImage)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    Button("更多") {
                        onOpenContentCenter(kind)
                    }
                    .font(.caption.weight(.medium))
                    .foregroundStyle(theme.palette.primary)
                }

                if let err = widget.contentError, !err.isEmpty {
                    Text(err)
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                } else if widget.contentItems.isEmpty {
                    Text("暂无已发布内容")
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                } else {
                    ForEach(Array(widget.contentItems.enumerated()), id: \.element.id) { idx, item in
                        if idx > 0 { Divider() }
                        Button {
                            onOpenContentDetail(kind, item.id)
                        } label: {
                            HStack(spacing: 8) {
                                VStack(alignment: .leading, spacing: 3) {
                                    HStack(spacing: 5) {
                                        if item.priority?.uppercased() == "URGENT" {
                                            SimplePointStatusBadge(label: "急", tone: .danger)
                                        } else if item.pinnedOrHeadline {
                                            SimplePointStatusBadge(label: "置顶", tone: .primary)
                                        }
                                        if let ver = item.versionLabel, !ver.isEmpty {
                                            SimplePointStatusBadge(label: ver, tone: .info)
                                        }
                                        Text(item.title)
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                            .lineLimit(1)
                                    }
                                    if let ts = item.publishTime, !ts.isEmpty {
                                        Text(String(ts.prefix(10)))
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                                Spacer()
                                if item.requireAck && !item.acknowledged {
                                    SimplePointStatusBadge(label: "待签收", tone: .warning)
                                }
                                Image(systemName: "chevron.right")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            .padding(.vertical, 3)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private func markdownCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                Label(widget.title.isEmpty ? "公告说明" : widget.title, systemImage: "doc.richtext")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                Divider()
                SimpleMarkdownView(markdown: widget.markdownContent, onOpenLink: { onOpenRoute($0) })
            }
        }
    }

    private func aiAgentCard(_ widget: PortalWidgetItem) -> some View {
        let prompts = widget.presetPrompts.isEmpty
            ? ["检索最新差旅与费用报销制度", "列出我可访问的业务应用与表单"]
            : widget.presetPrompts
        return SimplePointCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Label(widget.title.isEmpty ? "AI 智能体助手" : widget.title, systemImage: "sparkles")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    Button("进入对话") {
                        onOpenAiAssistant(widget.agentCode, nil)
                    }
                    .font(.caption.weight(.medium))
                    .foregroundStyle(theme.palette.primary)
                }
                Button {
                    onOpenAiAssistant(widget.agentCode, nil)
                } label: {
                    HStack {
                        Text(widget.placeholderText ?? "直接向企业 AI 智能体提问，查制度、查数据、办业务…")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                            .lineLimit(1)
                        Spacer()
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 9)
                    .background(theme.palette.surfaceContainer)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                }
                .buttonStyle(.plain)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(prompts.prefix(4), id: \.self) { prompt in
                            Button {
                                onOpenAiAssistant(widget.agentCode, prompt)
                            } label: {
                                Text(prompt)
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurface)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 6)
                                    .background(theme.palette.selected.opacity(0.55))
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
    }

    private func attendanceShortcutCard(_ widget: PortalWidgetItem) -> some View {
        Button(action: onOpenAttendance) {
            SimplePointCard {
                HStack(spacing: 12) {
                    Image(systemName: "location.circle")
                        .font(.title3)
                        .foregroundStyle(theme.palette.primary)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(widget.title.isEmpty ? "考勤打卡" : widget.title)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        Text(widget.subtitle ?? "服务端授时 · GPS 围栏 / 企业 Wi-Fi 打卡")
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

    private func approvalCenterCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Label(widget.title.isEmpty ? "审批中心" : widget.title, systemImage: "checkmark.seal")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    if let snap = widget.approvalData, snap.pendingCount > 0 {
                        SimplePointStatusBadge(label: "\(snap.pendingCount)", tone: .warning)
                    }
                    Spacer()
                    Button("全部审批", action: onOpenWorkflowPending)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                }
                if let snap = widget.approvalData {
                    if let err = snap.errorMessage, !err.isEmpty {
                        Text(err).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                    } else if snap.pendingRows.isEmpty {
                        Text("暂无待办审批").font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                    } else {
                        ForEach(snap.pendingRows.prefix(5)) { row in
                            Divider()
                            Button {
                                if let tid = row.taskId, !tid.isEmpty {
                                    onOpenWorkflowTaskId(tid)
                                } else {
                                    onOpenWorkflowInstanceId(row.processInstanceId)
                                }
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(row.title)
                                            .font(.caption.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                            .lineLimit(1)
                                        if let sub = row.subtitle, !sub.isEmpty {
                                            Text(sub)
                                                .font(.caption2)
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                                .lineLimit(1)
                                        }
                                    }
                                    Spacer()
                                    SimplePointStatusBadge(label: row.claimable ? "可认领" : "待审批", tone: row.claimable ? .warning : .primary)
                                }
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
    }

    private func scheduleAgendaCard(_ widget: PortalWidgetItem) -> some View {
        let activeTodos = controller.todos.filter { $0.status.uppercased() != "DONE" }.prefix(5)
        return SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                Label(widget.title.isEmpty ? "日程与待办提醒" : widget.title, systemImage: "calendar.badge.clock")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                if activeTodos.isEmpty {
                    Text("近期暂无待办日程").font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                } else {
                    ForEach(Array(activeTodos)) { todo in
                        Divider()
                        HStack {
                            Text(todo.title)
                                .font(.caption.weight(.medium))
                                .foregroundStyle(theme.palette.onSurface)
                                .lineLimit(1)
                            Spacer()
                            if let due = todo.dueAt, !due.isEmpty {
                                Text(String(due.prefix(10)))
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    private func teamDirectoryCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Label(widget.title.isEmpty ? "团队通讯录" : widget.title, systemImage: "person.3")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    Button("通讯录", action: onOpenContacts)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                }
                if let snap = widget.teamData {
                    ForEach(snap.members.prefix(6)) { member in
                        Divider()
                        HStack {
                            Text(member.name)
                                .font(.caption.weight(.medium))
                                .foregroundStyle(theme.palette.onSurface)
                            if member.departmentLeader {
                                SimplePointStatusBadge(label: "负责人", tone: .primary)
                            }
                            Spacer()
                            Text([member.jobTitle, member.orgName].compactMap { $0 }.joined(separator: " · "))
                                .font(.caption2)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                .lineLimit(1)
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func featuredDocsCard(_ widget: PortalWidgetItem) -> some View {
        if !widget.featuredDocs.isEmpty {
            SimplePointCard {
                VStack(alignment: .leading, spacing: 8) {
                    Label(widget.title.isEmpty ? "共享文件" : widget.title, systemImage: "folder")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    ForEach(widget.featuredDocs) { doc in
                        Divider()
                        Button {
                            onOpenRoute(doc.url)
                        } label: {
                            HStack {
                                Text(doc.title)
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                                    .lineLimit(1)
                                Spacer()
                                if let cat = doc.category, !cat.isEmpty {
                                    SimplePointStatusBadge(label: cat, tone: .info)
                                }
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private func analyticsEmbedCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Label(widget.title.isEmpty ? "经营驾驶舱" : widget.title, systemImage: "chart.bar.xaxis")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    Button("进入驾驶舱") {
                        onOpenAnalytics(widget.dashboardId)
                    }
                    .font(.caption.weight(.medium))
                    .foregroundStyle(theme.palette.primary)
                }
                if let err = widget.analyticsError, !err.isEmpty {
                    Text(err).font(.caption).foregroundStyle(theme.palette.onSurfaceVariant)
                } else if !widget.analyticsKpiPairs.isEmpty {
                    LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                        ForEach(Array(widget.analyticsKpiPairs.prefix(4).enumerated()), id: \.offset) { _, pair in
                            SimplePointMetricTile(label: pair.label, value: pair.value, tone: .primary)
                        }
                    }
                }
            }
        }
    }

    private func formListCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Label(widget.title.isEmpty ? "业务台账" : widget.title, systemImage: "tablecells")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    Spacer()
                    if let snap = widget.formListData {
                        Button("查看台账") {
                            onOpenPublishedPage(snap.applicationId, snap.pageId)
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.primary)
                    }
                }
                if let snap = widget.formListData {
                    ForEach(snap.rows.prefix(5)) { row in
                        Divider()
                        VStack(alignment: .leading, spacing: 2) {
                            Text(row.primaryText)
                                .font(.caption.weight(.medium))
                                .foregroundStyle(theme.palette.onSurface)
                                .lineLimit(1)
                            if let sec = row.secondaryText, !sec.isEmpty {
                                Text(sec)
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                    .lineLimit(1)
                            }
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private func formQuickCreateCard(_ widget: PortalWidgetItem) -> some View {
        if !widget.quickCreateItems.isEmpty {
            SimplePointCard {
                VStack(alignment: .leading, spacing: 8) {
                    Label(widget.title.isEmpty ? "快速发起" : widget.title, systemImage: "plus.circle")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(theme.palette.onSurface)
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(widget.quickCreateItems) { item in
                                Button {
                                    onOpenPublishedPage(item.applicationId, item.pageId)
                                } label: {
                                    Text(item.label)
                                        .font(.caption.weight(.medium))
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 7)
                                        .background(theme.palette.selected.opacity(0.6))
                                        .foregroundStyle(theme.palette.onSurface)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
            }
        }
    }

    private func metricCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 6) {
                Text(widget.title)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurfaceVariant)
                Text(widget.metricData?.formattedValue ?? "—")
                    .font(.title2.weight(.bold))
                    .foregroundStyle(theme.palette.primary)
                if let progress = widget.metricData?.progressRatio {
                    ProgressView(value: progress)
                        .tint(theme.palette.primary)
                }
            }
        }
    }

    private func infraMonitorCard(_ widget: PortalWidgetItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 8) {
                Label(widget.title.isEmpty ? widget.widgetType : widget.title, systemImage: "server.rack")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                if let snap = controller.portalInfraOverview {
                    switch widget.widgetType {
                    case "infra.service-health":
                        HStack(spacing: 8) {
                            SimplePointMetricTile(label: "健康服务", value: "\(snap.healthyServices)/\(snap.totalServices)", tone: .success)
                            SimplePointMetricTile(label: "健康实例", value: "\(snap.healthyInstances)/\(snap.totalInstances)", tone: .info)
                        }
                    case "infra.mq-overview":
                        HStack(spacing: 8) {
                            SimplePointMetricTile(label: "消息队列", value: snap.brokerStatus, tone: snap.brokerStatus == "UP" ? .success : .warning)
                            SimplePointMetricTile(label: "死信事件", value: "\(snap.deadEventsCount)", tone: snap.deadEventsCount > 0 ? .danger : .success)
                        }
                    case "infra.service-routes":
                        HStack(spacing: 8) {
                            SimplePointMetricTile(label: "RPC / HTTP", value: "\(snap.rpcRouteCount)/\(snap.httpRouteCount)", tone: .primary)
                            SimplePointMetricTile(label: "网关路由", value: "\(snap.gatewayRouteCount)", tone: .info)
                        }
                    case "infra.config-changes":
                        Text("近期配置变更 \(snap.recentConfigChangeCount) 次")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                        ForEach(snap.recentConfigChanges.prefix(4)) { rev in
                            HStack {
                                Text("\(rev.groupName)/\(rev.dataId)")
                                    .font(.caption2)
                                    .lineLimit(1)
                                Spacer()
                                SimplePointStatusBadge(label: "v\(rev.versionNo)", tone: .info)
                            }
                        }
                    default:
                        HStack(spacing: 8) {
                            SimplePointMetricTile(label: "在线服务", value: "\(snap.healthyServices)/\(snap.totalServices)", tone: .success)
                            SimplePointMetricTile(label: "RPC 失败", value: "\(snap.rpcFailedCalls)", tone: snap.rpcFailedCalls > 0 ? .danger : .neutral)
                        }
                    }
                } else {
                    Text(controller.portalInfraError ?? "正在加载监控快照…")
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                }
            }
        }
    }
}

private struct PortalBannerCarouselSwiftCard: View {
    @Environment(\.spTheme) private var theme
    let widget: PortalWidgetItem
    let onOpenRoute: (String?) -> Void
    @State private var index: Int = 0

    var body: some View {
        if !widget.bannerSlides.isEmpty {
            let safeIdx = min(index, widget.bannerSlides.count - 1)
            let slide = widget.bannerSlides[safeIdx]
            Button {
                onOpenRoute(slide.linkUrl)
            } label: {
                SimplePointCard {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            if let badge = slide.badge, !badge.isEmpty {
                                SimplePointStatusBadge(label: badge, tone: .primary)
                            }
                            Spacer()
                            if widget.bannerSlides.count > 1 {
                                HStack(spacing: 8) {
                                    Button {
                                        index = safeIdx > 0 ? safeIdx - 1 : widget.bannerSlides.count - 1
                                    } label: {
                                        Image(systemName: "chevron.left").font(.caption)
                                    }
                                    .buttonStyle(.plain)
                                    Text("\(safeIdx + 1)/\(widget.bannerSlides.count)")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    Button {
                                        index = (safeIdx + 1) % widget.bannerSlides.count
                                    } label: {
                                        Image(systemName: "chevron.right").font(.caption)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                        Text(slide.title)
                            .font(.headline)
                            .foregroundStyle(theme.palette.onSurface)
                        if let sub = slide.subtitle, !sub.isEmpty {
                            Text(sub)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                .lineLimit(2)
                        }
                    }
                }
            }
            .buttonStyle(.plain)
        }
    }
}

private struct PortalTabContainerSwiftCard: View {
    @Environment(\.spTheme) private var theme
    let widget: PortalWidgetItem
    let renderChild: (PortalWidgetItem) -> AnyView
    @State private var selectedIndex: Int = 0

    var body: some View {
        if !widget.childTabWidgets.isEmpty {
            let safeIdx = min(selectedIndex, widget.childTabWidgets.count - 1)
            VStack(alignment: .leading, spacing: 8) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(Array(widget.childTabWidgets.enumerated()), id: \.element.id) { idx, child in
                            Button {
                                selectedIndex = idx
                            } label: {
                                Text(child.title)
                                    .font(.caption.weight(.semibold))
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 6)
                                    .background(idx == safeIdx ? theme.palette.primary : theme.palette.surfaceContainer)
                                    .foregroundStyle(idx == safeIdx ? .white : theme.palette.onSurface)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
                renderChild(widget.childTabWidgets[safeIdx])
            }
        }
    }
}

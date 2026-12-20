import SwiftUI

/// Unified cross-module Global Search sheet matching Android's `GlobalSearchOverlay`
/// (searches published apps, workflow tasks/instances, directory members, external contacts, and todos).
struct GlobalSearchSheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onDismiss: () -> Void
    let onOpenServerHit: (GlobalServerSearchHitItem) -> Void
    let onAskAi: (String) -> Void
    let onOpenApp: (PublishedAppItem) -> Void
    let onOpenWorkflowTask: (WorkflowTaskItem) -> Void
    let onOpenWorkflowInstance: (WorkflowInstanceItem) -> Void
    let onOpenMember: (ContactMemberItem) -> Void
    let onOpenExternalContact: (ContactExternalItem) -> Void
    let onOpenTodo: (PersonalTodoItem) -> Void

    @State private var queryText: String = ""
    @State private var searchTask: Task<Void, Never>?
    @FocusState private var searchFocused: Bool

    private var serverHitCount: Int {
        controller.globalSearchServerCategories.reduce(0) { $0 + $1.items.count }
    }

    private var totalHits: Int {
        serverHitCount
            + controller.globalSearchApps.count
            + controller.globalSearchWorkflowTasks.count
            + controller.globalSearchWorkflowInstances.count
            + controller.globalSearchMembers.count
            + controller.globalSearchExternalContacts.count
            + controller.globalSearchTodos.count
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    TextField("搜索应用、审批、同事或待办…", text: $queryText)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .submitLabel(.search)
                        .focused($searchFocused)
                        .onSubmit {
                            triggerSearchImmediately(queryText)
                        }
                    if !queryText.isEmpty {
                        Button {
                            queryText = ""
                            searchTask?.cancel()
                            controller.clearGlobalSearch()
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .background(theme.palette.surfaceContainer)
                .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .stroke(theme.palette.outlineVariant, lineWidth: 1)
                )
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(theme.palette.surface)

                if controller.globalSearchLoading {
                    ProgressView()
                        .progressViewStyle(.linear)
                }

                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        let trimmed = queryText.trimmingCharacters(in: .whitespacesAndNewlines)

                        if controller.hasAiAccess {
                            Button {
                                onDismiss()
                                onAskAi(trimmed)
                            } label: {
                                SimplePointCard {
                                    HStack(spacing: 10) {
                                        Image(systemName: "sparkles")
                                            .foregroundStyle(theme.palette.primary)
                                        Text(trimmed.isEmpty ? "直接向 AI 全局助手提问" : "交给 AI 助手深度分析：「\(trimmed)」")
                                            .font(.subheadline.weight(.medium))
                                            .foregroundStyle(theme.palette.onSurface)
                                            .lineLimit(1)
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.primary)
                                    }
                                }
                            }
                            .buttonStyle(.plain)
                        }

                        if trimmed.isEmpty {
                            SimplePointEmptyState(
                                title: "输入关键词开始全局搜索",
                                subtitle: "支持检索规章制度、通知公告、新闻动态、通讯录、审批单据、知识库与业务应用",
                                systemImage: "magnifyingglass"
                            )
                            .padding(.top, 20)
                        } else if !controller.globalSearchLoading && totalHits == 0 {
                            SimplePointEmptyState(
                                title: "未找到匹配结果",
                                subtitle: "请尝试更换关键词，或点击上方交给 AI 助手分析",
                                systemImage: "doc.text.magnifyingglass"
                            )
                            .padding(.top, 20)
                        } else {
                            // Unified Server Categories (/common/search)
                            ForEach(controller.globalSearchServerCategories) { cat in
                                sectionTitle(serverCategoryTitle(cat.type), count: cat.items.count)
                                ForEach(cat.items) { hit in
                                    Button {
                                        onDismiss()
                                        onOpenServerHit(hit)
                                    } label: {
                                        resultRow(
                                            icon: serverCategoryIcon(cat.type),
                                            title: hit.title,
                                            subtitle: hit.snippet ?? hit.badge ?? cat.key
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }

                            if !controller.globalSearchApps.isEmpty {
                                sectionTitle("业务应用", count: controller.globalSearchApps.count)
                                ForEach(controller.globalSearchApps) { app in
                                    Button {
                                        onDismiss()
                                        onOpenApp(app)
                                    } label: {
                                        resultRow(
                                            icon: "square.grid.2x2",
                                            title: app.title,
                                            subtitle: app.groupTitle
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }

                            if !controller.globalSearchWorkflowTasks.isEmpty {
                                sectionTitle("待办审批任务", count: controller.globalSearchWorkflowTasks.count)
                                ForEach(controller.globalSearchWorkflowTasks) { task in
                                    Button {
                                        onDismiss()
                                        onOpenWorkflowTask(task)
                                    } label: {
                                        resultRow(
                                            icon: "checkmark.seal",
                                            title: task.title,
                                            subtitle: task.subtitle.isEmpty ? (task.businessKey ?? "审批任务") : task.subtitle
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }

                            if !controller.globalSearchWorkflowInstances.isEmpty {
                                sectionTitle("我发起的流程", count: controller.globalSearchWorkflowInstances.count)
                                ForEach(controller.globalSearchWorkflowInstances) { inst in
                                    Button {
                                        onDismiss()
                                        onOpenWorkflowInstance(inst)
                                    } label: {
                                        resultRow(
                                            icon: "arrow.triangle.branch",
                                            title: inst.title,
                                            subtitle: inst.definitionName.isEmpty ? inst.status : "\(inst.definitionName) · \(inst.status)"
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }

                            if !controller.globalSearchMembers.isEmpty {
                                sectionTitle("企业通讯录成员", count: controller.globalSearchMembers.count)
                                ForEach(controller.globalSearchMembers) { member in
                                    Button {
                                        onDismiss()
                                        onOpenMember(member)
                                    } label: {
                                        let sub = [member.orgName, member.jobTitle]
                                            .compactMap { $0?.isEmpty == false ? $0 : nil }
                                            .joined(separator: " · ")
                                        resultRow(
                                            icon: "person.circle",
                                            title: member.name,
                                            subtitle: sub.isEmpty ? "企业成员" : sub
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }

                            if !controller.globalSearchExternalContacts.isEmpty {
                                sectionTitle("外部联系人", count: controller.globalSearchExternalContacts.count)
                                ForEach(controller.globalSearchExternalContacts) { contact in
                                    Button {
                                        onDismiss()
                                        onOpenExternalContact(contact)
                                    } label: {
                                        let sub = [contact.company, contact.jobTitle]
                                            .compactMap { $0?.isEmpty == false ? $0 : nil }
                                            .joined(separator: " · ")
                                        resultRow(
                                            icon: "person.crop.rectangle.stack",
                                            title: contact.name,
                                            subtitle: sub.isEmpty ? "外部联系人" : sub
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }

                            if !controller.globalSearchTodos.isEmpty {
                                sectionTitle("个人待办", count: controller.globalSearchTodos.count)
                                ForEach(controller.globalSearchTodos) { todo in
                                    Button {
                                        onDismiss()
                                        onOpenTodo(todo)
                                    } label: {
                                        resultRow(
                                            icon: "checklist",
                                            title: todo.title,
                                            subtitle: todo.content?.isEmpty == false ? todo.content! : todo.status
                                        )
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                        }
                    }
                    .padding(16)
                }
                .background(theme.palette.workspace)
            }
            .navigationTitle("全局搜索")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") {
                        searchTask?.cancel()
                        controller.clearGlobalSearch()
                        onDismiss()
                    }
                }
            }
        }
        .onAppear {
            queryText = controller.globalSearchQuery
            searchFocused = true
        }
        .onDisappear {
            searchTask?.cancel()
        }
        .onChange(of: queryText) { _, next in
            searchTask?.cancel()
            searchTask = Task {
                try? await Task.sleep(nanoseconds: 240_000_000)
                if Task.isCancelled { return }
                await controller.runGlobalSearch(next)
            }
        }
    }

    private func serverCategoryTitle(_ type: String) -> String {
        switch type.uppercased() {
        case "POLICY": return "规章制度"
        case "ANNOUNCEMENT": return "通知公告"
        case "NEWS": return "新闻动态"
        case "CONTACT": return "企业通讯录"
        case "WORKFLOW": return "待办审批"
        case "KNOWLEDGE": return "知识库"
        default: return type
        }
    }

    private func serverCategoryIcon(_ type: String) -> String {
        switch type.uppercased() {
        case "POLICY": return "book.closed"
        case "ANNOUNCEMENT": return "megaphone"
        case "NEWS": return "newspaper"
        case "CONTACT": return "person.circle"
        case "WORKFLOW": return "checkmark.seal"
        case "KNOWLEDGE": return "books.vertical"
        default: return "magnifyingglass"
        }
    }

    private func triggerSearchImmediately(_ text: String) {
        searchTask?.cancel()
        searchTask = Task {
            await controller.runGlobalSearch(text)
        }
    }

    private func sectionTitle(_ title: String, count: Int) -> some View {
        HStack {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundStyle(theme.palette.onSurfaceVariant)
            Spacer()
            Text("\(count)")
                .font(.caption2)
                .foregroundStyle(theme.palette.onSurfaceVariant)
        }
        .padding(.top, 4)
    }

    private func resultRow(icon: String, title: String, subtitle: String) -> some View {
        SimplePointCard {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.body)
                    .foregroundStyle(theme.palette.primary)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(theme.palette.onSurface)
                        .lineLimit(1)
                    if !subtitle.isEmpty {
                        Text(subtitle)
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                            .lineLimit(1)
                    }
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption2)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            }
        }
    }
}

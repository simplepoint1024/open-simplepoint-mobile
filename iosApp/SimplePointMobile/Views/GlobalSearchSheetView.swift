import SwiftUI

/// Unified cross-module Global Search sheet matching Android's `GlobalSearchOverlay`
/// (searches published apps, workflow tasks/instances, directory members, external contacts, and todos).
struct GlobalSearchSheetView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onDismiss: () -> Void
    let onOpenApp: (PublishedAppItem) -> Void
    let onOpenWorkflowTask: (WorkflowTaskItem) -> Void
    let onOpenWorkflowInstance: (WorkflowInstanceItem) -> Void
    let onOpenMember: (ContactMemberItem) -> Void
    let onOpenExternalContact: (ContactExternalItem) -> Void
    let onOpenTodo: (PersonalTodoItem) -> Void

    @State private var queryText: String = ""
    @State private var searchTask: Task<Void, Never>?
    @FocusState private var searchFocused: Bool

    private var totalHits: Int {
        controller.globalSearchApps.count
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
                        if trimmed.isEmpty {
                            SimplePointEmptyState(
                                title: "输入关键词开始全局搜索",
                                subtitle: "支持按名称或关键词快速检索已授权业务应用、审批单据、通讯录与个人待办",
                                systemImage: "magnifyingglass"
                            )
                            .padding(.top, 28)
                        } else if !controller.globalSearchLoading && totalHits == 0 {
                            SimplePointEmptyState(
                                title: "未找到匹配结果",
                                subtitle: "请尝试更换关键词，或检查当前工作空间权限范围",
                                systemImage: "doc.text.magnifyingglass"
                            )
                            .padding(.top, 28)
                        } else {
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

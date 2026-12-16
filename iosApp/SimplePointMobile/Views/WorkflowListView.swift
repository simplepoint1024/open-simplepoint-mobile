import SwiftUI

struct WorkflowListView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    @State private var keyword: String = ""

    var body: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                Picker("审批分类", selection: Binding(
                    get: { controller.workflowTab },
                    set: { tab in
                        Task { await controller.loadWorkflowTab(tab, keyword: keyword.isEmpty ? nil : keyword) }
                    }
                )) {
                    ForEach(WorkflowTabFilter.allCases) { tab in
                        Text(tab.title).tag(tab)
                    }
                }
                .pickerStyle(.segmented)

                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    TextField("按标题、流程名称或单号筛选", text: $keyword)
                        .textFieldStyle(.plain)
                        .onSubmit {
                            Task { await controller.loadWorkflowTab(controller.workflowTab, keyword: keyword.isEmpty ? nil : keyword) }
                        }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .background(theme.palette.surfaceContainer)
                .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
            }
            .padding(16)
            .background(theme.palette.surface)

            ScrollView {
                LazyVStack(spacing: 12) {
                    if controller.workflowLoading {
                        ProgressView().padding(.top, 8)
                    }
                    if let error = controller.workflowError, !error.isEmpty {
                        SimplePointErrorBanner(message: error)
                    }

                    let isTaskTab = controller.workflowTab == .pending || controller.workflowTab == .completed
                    if isTaskTab {
                        if controller.workflowTasks.isEmpty && !controller.workflowLoading {
                            SimplePointEmptyState(
                                title: controller.workflowTab == .pending ? "当前无待审批任务" : "暂无已处理记录",
                                subtitle: "下拉刷新或切换分类查看其他事项",
                                systemImage: "checkmark.seal"
                            )
                        } else {
                            ForEach(controller.workflowTasks) { task in
                                Button {
                                    Task { await controller.openWorkflowTask(task.id) }
                                } label: {
                                    SimplePointCard {
                                        HStack {
                                            Text(task.title)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(theme.palette.onSurface)
                                                .lineLimit(1)
                                            Spacer()
                                            let badge: (String, SimplePointSemanticTone) = {
                                                if controller.workflowTab == .completed { return ("已处理", .success) }
                                                if task.claimable { return ("待认领", .warning) }
                                                return ("待审批", .primary)
                                            }()
                                            SimplePointStatusBadge(label: badge.0, tone: badge.1)
                                        }
                                        if !task.subtitle.isEmpty {
                                            Text(task.subtitle)
                                                .font(.caption)
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                                .lineLimit(1)
                                        }
                                        HStack {
                                            Text(task.businessKey.map { "单号：\($0)" } ?? "")
                                            Spacer()
                                            Text(task.timestamp ?? "")
                                        }
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    } else {
                        if controller.workflowInstances.isEmpty && !controller.workflowLoading {
                            SimplePointEmptyState(
                                title: controller.workflowTab == .started ? "暂无我发起的事项" : "暂无抄送事项",
                                subtitle: nil,
                                systemImage: "doc.text"
                            )
                        } else {
                            ForEach(controller.workflowInstances) { instance in
                                Button {
                                    Task { await controller.openWorkflowInstance(instance.id) }
                                } label: {
                                    SimplePointCard {
                                        HStack {
                                            Text(instance.title)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(theme.palette.onSurface)
                                                .lineLimit(1)
                                            Spacer()
                                            SimplePointStatusBadge(label: instance.status, tone: .fromStatus(instance.status))
                                        }
                                        HStack {
                                            Text(instance.definitionName)
                                            Spacer()
                                            Text(instance.startedAt ?? "")
                                        }
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(16)
            }
            .background(theme.palette.workspace)
            .refreshable {
                await controller.loadWorkflowTab(controller.workflowTab, keyword: keyword.isEmpty ? nil : keyword)
            }
        }
    }
}

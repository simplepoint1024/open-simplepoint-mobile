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
                            let tasks = controller.workflowTasks
                            let prefetchThreshold = max(0, tasks.count - 4)
                            ForEach(Array(tasks.enumerated()), id: \.element.id) { index, task in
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
                                .onAppear {
                                    if index >= prefetchThreshold,
                                       controller.workflowHasMore,
                                       !controller.workflowLoading,
                                       !controller.workflowLoadingMore,
                                       controller.workflowError == nil {
                                        Task { await controller.loadMoreWorkflowItems() }
                                    }
                                }
                            }
                            workflowPaginationFooter(loadedCount: tasks.count)
                        }
                    } else {
                        if controller.workflowInstances.isEmpty && !controller.workflowLoading {
                            SimplePointEmptyState(
                                title: controller.workflowTab == .started ? "暂无我发起的事项" : "暂无抄送事项",
                                subtitle: nil,
                                systemImage: "doc.text"
                            )
                        } else {
                            let instances = controller.workflowInstances
                            let prefetchThreshold = max(0, instances.count - 4)
                            ForEach(Array(instances.enumerated()), id: \.element.id) { index, instance in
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
                                .onAppear {
                                    if index >= prefetchThreshold,
                                       controller.workflowHasMore,
                                       !controller.workflowLoading,
                                       !controller.workflowLoadingMore,
                                       controller.workflowError == nil {
                                        Task { await controller.loadMoreWorkflowItems() }
                                    }
                                }
                            }
                            workflowPaginationFooter(loadedCount: instances.count)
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

    @ViewBuilder
    private func workflowPaginationFooter(loadedCount: Int) -> some View {
        if controller.workflowLoadingMore {
            HStack(spacing: 8) {
                ProgressView()
                Text("正在加载更多...")
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
        } else if controller.workflowHasMore {
            Button {
                Task { await controller.loadMoreWorkflowItems() }
            } label: {
                Text("加载更多")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(theme.palette.primary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
            }
            .buttonStyle(.plain)
            .onAppear {
                if !controller.workflowLoading && !controller.workflowLoadingMore && controller.workflowError == nil {
                    Task { await controller.loadMoreWorkflowItems() }
                }
            }
        } else if loadedCount > 0 {
            let total = max(controller.workflowTotalElements, Int64(loadedCount))
            Text("已加载全部 \(total) 条")
                .font(.caption2)
                .foregroundStyle(theme.palette.onSurfaceVariant)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
        }
    }
}

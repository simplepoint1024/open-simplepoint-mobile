import SwiftUI

struct AppRuntimeListView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onClose: () -> Void
    @State private var keyword: String = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    TextField("按单据关键词搜索", text: $keyword)
                        .textFieldStyle(.plain)
                        .onSubmit {
                            Task { await controller.searchPublishedRecords(keyword: keyword) }
                        }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 9)
                .background(theme.palette.surfaceContainer)
                .clipShape(RoundedRectangle(cornerRadius: theme.shapes.inputRadius, style: .continuous))
                .padding(16)
                .background(theme.palette.surface)

                ScrollView {
                    LazyVStack(spacing: 12) {
                        if controller.appRuntimeLoading {
                            ProgressView().padding(.top, 8)
                        }
                        if let error = controller.appRuntimeError, !error.isEmpty {
                            SimplePointErrorBanner(message: error)
                        }
                        if controller.appRuntimeRecords.isEmpty && !controller.appRuntimeLoading {
                            SimplePointEmptyState(
                                title: "暂无业务单据记录",
                                subtitle: controller.appRuntimeCanCreate ? "点击右上角新增一条业务记录" : "当前筛选条件下没有可查看的数据",
                                systemImage: "doc.text"
                            )
                        } else {
                            let records = controller.appRuntimeRecords
                            let prefetchThreshold = max(0, records.count - 4)
                            ForEach(Array(records.enumerated()), id: \.element.id) { index, record in
                                Button {
                                    Task { await controller.openPublishedRecord(record.id, readOnly: !controller.appRuntimeCanEdit) }
                                } label: {
                                    SimplePointCard {
                                        HStack {
                                            Text(record.title)
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(theme.palette.onSurface)
                                                .lineLimit(1)
                                            Spacer()
                                            SimplePointStatusBadge(
                                                label: record.state == "SUBMITTED" ? "已提交" : "草稿",
                                                tone: record.state == "SUBMITTED" ? .success : .neutral
                                            )
                                        }
                                        ForEach(Array(record.summaryFields.enumerated()), id: \.offset) { _, pair in
                                            HStack {
                                                Text(pair.label)
                                                    .font(.caption2)
                                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                                Spacer()
                                                Text(pair.value)
                                                    .font(.caption)
                                                    .foregroundStyle(theme.palette.onSurface)
                                                    .lineLimit(1)
                                            }
                                        }
                                    }
                                }
                                .buttonStyle(.plain)
                                .onAppear {
                                    if index >= prefetchThreshold,
                                       controller.appRuntimeHasMore,
                                       !controller.appRuntimeLoading,
                                       !controller.appRuntimeLoadingMore,
                                       controller.appRuntimeLoadMoreError == nil {
                                        Task { await controller.loadMorePublishedRecords() }
                                    }
                                }
                            }

                            paginationFooter
                        }
                    }
                    .padding(16)
                }
                .background(theme.palette.workspace)
                .refreshable {
                    await controller.refreshPublishedRecords()
                }
            }
            .navigationTitle(controller.appRuntimeTitle.isEmpty ? "业务单据" : controller.appRuntimeTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("返回", action: onClose)
                }
                if controller.appRuntimeCanCreate {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            controller.openNewPublishedRecord()
                        } label: {
                            Image(systemName: "plus")
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var paginationFooter: some View {
        if controller.appRuntimeLoadingMore {
            HStack(spacing: 8) {
                ProgressView()
                Text("正在加载更多...")
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
        } else if let error = controller.appRuntimeLoadMoreError, !error.isEmpty {
            Button {
                Task { await controller.loadMorePublishedRecords() }
            } label: {
                Text("\(error) · 点击重试")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(theme.palette.error)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
            }
            .buttonStyle(.plain)
        } else if controller.appRuntimeHasMore {
            Button {
                Task { await controller.loadMorePublishedRecords() }
            } label: {
                Text("加载更多")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(theme.palette.primary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
            }
            .buttonStyle(.plain)
            .onAppear {
                if !controller.appRuntimeLoading && !controller.appRuntimeLoadingMore {
                    Task { await controller.loadMorePublishedRecords() }
                }
            }
        } else if !controller.appRuntimeRecords.isEmpty {
            let total = max(controller.appRuntimeTotal, Int64(controller.appRuntimeRecords.count))
            Text("已加载全部 \(total) 条")
                .font(.caption2)
                .foregroundStyle(theme.palette.onSurfaceVariant)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
        }
    }
}

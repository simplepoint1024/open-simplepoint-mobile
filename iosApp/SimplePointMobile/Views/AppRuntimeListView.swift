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
                            ForEach(controller.appRuntimeRecords) { record in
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
                            }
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
}

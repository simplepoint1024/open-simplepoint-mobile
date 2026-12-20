import SwiftUI

/// Enterprise Content Center (Announcements, Policies & Rules, Company News) with Markdown detail,
/// mandatory read acknowledgement, attachments, likes, comments, and AI Q&A handoff.
struct ContentCenterView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let onDismiss: () -> Void
    let onAskAi: (String) -> Void
    let onOpenRoute: (String) -> Void

    @State private var searchText: String = ""
    @State private var ackRemark: String = ""
    @State private var commentText: String = ""

    var body: some View {
        NavigationStack {
            Group {
                if let detail = controller.contentSelectedItem {
                    contentDetailView(detail)
                } else {
                    contentListView
                }
            }
            .background(theme.palette.workspace.ignoresSafeArea())
            .navigationTitle(controller.contentSelectedItem != nil ? controller.contentSelectedItem!.kind.title : "企业内容中心")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    if controller.contentSelectedItem != nil {
                        Button {
                            controller.closeContentDetail()
                        } label: {
                            Label("返回", systemImage: "chevron.left")
                        }
                    } else {
                        Button("关闭", action: onDismiss)
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    if let detail = controller.contentSelectedItem {
                        if controller.hasAiAccess {
                            Button {
                                onAskAi("请基于《\(detail.title)》为我解读核心要点与执行要求。")
                            } label: {
                                Image(systemName: "sparkles")
                                    .foregroundStyle(theme.palette.primary)
                            }
                            .accessibilityLabel("向 AI 提问")
                        }
                    } else {
                        Button {
                            Task {
                                await controller.loadContentList(kind: controller.contentActiveKind, keyword: searchText, append: false)
                            }
                        } label: {
                            Image(systemName: "arrow.clockwise")
                        }
                    }
                }
            }
        }
    }

    private var contentListView: some View {
        VStack(spacing: 0) {
            VStack(spacing: 10) {
                Picker("分类", selection: Binding(
                    get: { controller.contentActiveKind },
                    set: { next in
                        searchText = ""
                        Task { await controller.loadContentList(kind: next, keyword: "", append: false) }
                    }
                )) {
                    ForEach(ContentCategoryTab.allCases) { tab in
                        Text(tab.title).tag(tab)
                    }
                }
                .pickerStyle(.segmented)

                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                    TextField("按标题检索内容…", text: $searchText)
                        .textFieldStyle(.plain)
                        .submitLabel(.search)
                        .onSubmit {
                            Task { await controller.loadContentList(kind: controller.contentActiveKind, keyword: searchText, append: false) }
                        }
                    if !searchText.isEmpty {
                        Button {
                            searchText = ""
                            Task { await controller.loadContentList(kind: controller.contentActiveKind, keyword: "", append: false) }
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(theme.palette.surfaceContainer)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(theme.palette.surface)

            Divider()

            if controller.contentLoading {
                ProgressView()
                    .progressViewStyle(.linear)
            }

            let items = controller.contentItems(for: controller.contentActiveKind)
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 10) {
                    if let err = controller.contentError, !err.isEmpty {
                        SimplePointErrorBanner(message: err)
                    }
                    if !controller.contentLoading && items.isEmpty {
                        SimplePointEmptyState(
                            title: "暂无相关内容",
                            subtitle: controller.contentActiveKind.title,
                            systemImage: controller.contentActiveKind.systemImage
                        )
                        .padding(.top, 24)
                    } else {
                        ForEach(items) { item in
                            Button {
                                ackRemark = ""
                                commentText = ""
                                Task { await controller.openContentDetail(kind: item.kind, id: item.id) }
                            } label: {
                                contentRowCard(item)
                            }
                            .buttonStyle(.plain)
                        }
                        if controller.contentHasMore(for: controller.contentActiveKind) {
                            Button {
                                Task {
                                    await controller.loadContentList(kind: controller.contentActiveKind, keyword: searchText, append: true)
                                }
                            } label: {
                                Text(controller.contentLoadingMore ? "加载中…" : "加载更多")
                                    .font(.caption.weight(.medium))
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 10)
                            }
                            .disabled(controller.contentLoadingMore)
                        }
                    }
                }
                .padding(16)
            }
            .refreshable {
                await controller.loadContentList(kind: controller.contentActiveKind, keyword: searchText, append: false)
            }
        }
    }

    private func contentRowCard(_ item: ContentEntryItem) -> some View {
        SimplePointCard {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 6) {
                    if item.pinnedOrHeadline {
                        SimplePointStatusBadge(label: item.kind == .news ? "头条" : "置顶", tone: .primary)
                    }
                    if item.priority?.uppercased() == "URGENT" {
                        SimplePointStatusBadge(label: "紧急", tone: .danger)
                    }
                    if let ver = item.versionLabel, !ver.isEmpty {
                        SimplePointStatusBadge(label: ver, tone: .info)
                    }
                    if item.requireAck {
                        SimplePointStatusBadge(label: item.acknowledged ? "已签收" : "待签收", tone: item.acknowledged ? .success : .warning)
                    }
                    Spacer()
                    if let ts = item.publishTime, !ts.isEmpty {
                        Text(String(ts.prefix(10)))
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }

                Text(item.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(theme.palette.onSurface)
                    .lineLimit(2)

                if let summary = item.summary, !summary.isEmpty {
                    Text(summary)
                        .font(.caption)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                        .lineLimit(2)
                }

                HStack {
                    let meta = [item.code, item.departmentName ?? "", item.publisherName ?? ""]
                        .filter { !$0.isEmpty }
                        .joined(separator: " · ")
                    Text(meta.isEmpty ? item.categoryOrChannel : meta)
                        .font(.caption2)
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                        .lineLimit(1)
                    Spacer()
                    if item.kind == .news {
                        Text("♥ \(item.likeCount) · 💬 \(item.commentCount)")
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    } else if item.viewCount > 0 {
                        Text("\(item.viewCount) 阅读")
                            .font(.caption2)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }
            }
        }
    }

    private func contentDetailView(_ item: ContentEntryItem) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if controller.contentDetailLoading {
                    ProgressView().progressViewStyle(.linear)
                }
                if let err = controller.contentError, !err.isEmpty {
                    SimplePointErrorBanner(message: err)
                }
                if let feedback = controller.contentFeedback, !feedback.isEmpty {
                    SimplePointCard {
                        Text(feedback)
                            .font(.caption)
                            .foregroundStyle(theme.palette.primary)
                    }
                }

                // Header Card
                SimplePointCard {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 6) {
                            if !item.code.isEmpty {
                                SimplePointStatusBadge(label: item.code, tone: .neutral)
                            }
                            if let ver = item.versionLabel, !ver.isEmpty {
                                SimplePointStatusBadge(label: ver, tone: .info)
                            }
                            if item.requireAck {
                                SimplePointStatusBadge(label: item.acknowledged ? "已签收" : "必读待签收", tone: item.acknowledged ? .success : .warning)
                            }
                        }
                        Text(item.title)
                            .font(.title3.weight(.bold))
                            .foregroundStyle(theme.palette.onSurface)
                        let meta = [item.departmentName ?? "", item.publisherName ?? "", item.publishTime.map { String($0.prefix(16)) } ?? ""]
                            .filter { !$0.isEmpty }
                            .joined(separator: " · ")
                        if !meta.isEmpty {
                            Text(meta)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        if !item.ackProgressLabel.isEmpty {
                            Text("签收进度：\(item.ackProgressLabel)")
                                .font(.caption2)
                                .foregroundStyle(theme.palette.primary)
                        }
                    }
                }

                // Markdown Body Card
                SimplePointCard {
                    let bodyMd = item.contentMarkdown.isEmpty ? (item.summary ?? "") : item.contentMarkdown
                    if bodyMd.isEmpty {
                        Text("暂无正文内容")
                            .font(.subheadline)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    } else {
                        SimpleMarkdownView(markdown: bodyMd, onOpenLink: onOpenRoute)
                    }
                }

                // Attachments
                if !item.attachments.isEmpty {
                    SimplePointCard {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("相关附件 (\(item.attachments.count))")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(theme.palette.onSurface)
                            ForEach(item.attachments) { att in
                                HStack(spacing: 8) {
                                    Image(systemName: "paperclip")
                                        .foregroundStyle(theme.palette.primary)
                                    Text(att.fileName.isEmpty ? (att.objectId ?? "附件") : att.fileName)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurface)
                                        .lineLimit(1)
                                    Spacer()
                                    if let sz = att.sizeBytes, sz > 0 {
                                        Text("\(max(1, sz / 1024)) KB")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                // Mandatory Read Acknowledgement
                if item.requireAck && item.kind != .news {
                    SimplePointCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Label(item.acknowledged ? "您已完成阅读签收" : "必读内容签收确认",
                                  systemImage: item.acknowledged ? "checkmark.seal.fill" : "checklist")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(item.acknowledged ? theme.palette.primary : theme.palette.onSurface)
                            if item.acknowledged {
                                if let at = item.acknowledgedAt, !at.isEmpty {
                                    Text("签收时间：\(String(at.prefix(19)))")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            } else {
                                TextField("可选：填写签收备注（如：已阅并知悉）", text: $ackRemark)
                                    .textFieldStyle(.roundedBorder)
                                Button {
                                    let note = ackRemark.trimmingCharacters(in: .whitespacesAndNewlines)
                                    Task {
                                        await controller.acknowledgeContent(kind: item.kind, id: item.id, remark: note.isEmpty ? nil : note)
                                    }
                                } label: {
                                    Text(controller.contentActionBusy ? "提交中…" : "确认已阅并签收")
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 8)
                                }
                                .buttonStyle(.borderedProminent)
                                .disabled(controller.contentActionBusy)
                            }
                        }
                    }
                }

                // News Like & Comments
                if item.kind == .news {
                    SimplePointCard {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack {
                                Text("互动与评论 (\(controller.contentSelectedComments.count))")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                                Spacer()
                                Button {
                                    Task { await controller.toggleNewsLike(item.id) }
                                } label: {
                                    Label("\(item.likeCount)", systemImage: item.currentUserLiked ? "heart.fill" : "heart")
                                        .font(.caption.weight(.semibold))
                                }
                                .buttonStyle(.bordered)
                                .disabled(controller.contentActionBusy)
                            }

                            if item.allowComments {
                                HStack(spacing: 8) {
                                    TextField("发表评论…", text: $commentText)
                                        .textFieldStyle(.roundedBorder)
                                    Button("发送") {
                                        let body = commentText.trimmingCharacters(in: .whitespacesAndNewlines)
                                        guard !body.isEmpty else { return }
                                        commentText = ""
                                        Task { await controller.postNewsComment(newsId: item.id, body: body) }
                                    }
                                    .buttonStyle(.borderedProminent)
                                    .disabled(controller.contentActionBusy || commentText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                                }
                            }

                            ForEach(controller.contentSelectedComments) { comment in
                                Divider()
                                VStack(alignment: .leading, spacing: 3) {
                                    HStack {
                                        Text(comment.userName.isEmpty ? "成员" : comment.userName)
                                            .font(.caption.weight(.semibold))
                                            .foregroundStyle(theme.palette.onSurface)
                                        Spacer()
                                        if let ts = comment.createdAt, !ts.isEmpty {
                                            Text(String(ts.prefix(16)))
                                                .font(.caption2)
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                        }
                                    }
                                    Text(comment.body)
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurface)
                                }
                            }
                        }
                    }
                }
            }
            .padding(16)
        }
    }
}

import PhotosUI
import SwiftUI
import UniformTypeIdentifiers
#if canImport(UIKit)
import UIKit
#endif

/// Antigravity-inspired Global Enterprise AI Assistant for iOS matching Android 1:1:
/// agent switching, per-agent model & thinking effort controls, photo/document attachments,
/// GFM Markdown rendering, collapsible reasoning, tool traces, citations, and HITL approvals.
struct AiAssistantView: View {
    @Environment(\.spTheme) private var theme
    @ObservedObject var controller: MobileAppController
    let initialPrompt: String?
    let onConsumeInitialPrompt: () -> Void
    let onDismiss: () -> Void
    let onOpenRoute: (String) -> Void

    @State private var composerText: String = ""
    @State private var showHistorySheet: Bool = false
    @State private var showAgentSheet: Bool = false
    @State private var showModelSheet: Bool = false
    @State private var showThinkingSheet: Bool = false
    @State private var showFileImporter: Bool = false
    @State private var showPhotosPicker: Bool = false
    @State private var selectedPhotoItem: PhotosPickerItem? = nil

    private var activeAgent: AiAgentChoiceItem? {
        controller.aiAgents.first(where: { $0.code == controller.aiActiveAgentCode }) ?? controller.aiAgents.first
    }

    private var effectiveModels: [AiModelChoiceItem] {
        if let agent = activeAgent, !agent.availableModels.isEmpty {
            return agent.availableModels
        }
        return controller.aiGlobalModels
    }

    private var activeModelTitle: String {
        if let selected = effectiveModels.first(where: { $0.id == controller.aiSelectedModelId }) {
            return selected.displayName.isEmpty ? selected.modelId : selected.displayName
        }
        return activeAgent?.defaultModelName ?? "默认模型"
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Control strip: Model + Thinking Effort
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        let canSwitchModel = (activeAgent?.allowUserModelSwitch ?? true) && !effectiveModels.isEmpty
                        Button {
                            if canSwitchModel { showModelSheet = true }
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "cpu")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.primary)
                                Text(activeModelTitle)
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                                    .lineLimit(1)
                                if canSwitchModel {
                                    Image(systemName: "chevron.down")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(theme.palette.surfaceContainer)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)

                        let canSwitchThinking = activeAgent?.allowUserThinkingSwitch ?? true
                        Button {
                            if canSwitchThinking { showThinkingSheet = true }
                        } label: {
                            HStack(spacing: 4) {
                                Image(systemName: "brain")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.primary)
                                Text(thinkingLabel(controller.aiSelectedThinkingEffort))
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(theme.palette.onSurface)
                                if canSwitchThinking {
                                    Image(systemName: "chevron.down")
                                        .font(.caption2)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(theme.palette.surfaceContainer)
                            .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                }
                .background(theme.palette.surface)

                Divider()

                if controller.aiLoading {
                    ProgressView().progressViewStyle(.linear)
                }

                // Conversation Timeline
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 12) {
                            if let err = controller.aiError, !err.isEmpty {
                                SimplePointErrorBanner(message: err)
                            }

                            if controller.aiMessages.isEmpty {
                                welcomeCard
                            } else {
                                ForEach(controller.aiMessages) { msg in
                                    AiMessageRowView(
                                        message: msg,
                                        agentName: activeAgent?.name ?? "AI 助手",
                                        decidingActionId: controller.aiDecidingActionId,
                                        onDecide: { actionId, approve in
                                            Task {
                                                await controller.decideAiPendingAction(actionId: actionId, approve: approve)
                                            }
                                        },
                                        onOpenRoute: onOpenRoute
                                    )
                                    .id(msg.id)
                                }
                            }

                            if controller.aiSending {
                                HStack(spacing: 8) {
                                    ProgressView()
                                    Text("正在思考并检索企业知识与工具…")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                                .padding(.vertical, 4)
                                .id("ai-sending-anchor")
                            }
                        }
                        .padding(14)
                    }
                    .background(theme.palette.workspace)
                    .onChange(of: controller.aiMessages.count) { _, _ in
                        if let last = controller.aiMessages.last {
                            withAnimation { proxy.scrollTo(last.id, anchor: .bottom) }
                        }
                    }
                    .onChange(of: controller.aiSending) { _, sending in
                        if sending {
                            withAnimation { proxy.scrollTo("ai-sending-anchor", anchor: .bottom) }
                        }
                    }
                }

                Divider()

                // Composer Bar
                VStack(alignment: .leading, spacing: 8) {
                    if !controller.aiDraftAttachments.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(controller.aiDraftAttachments) { att in
                                    HStack(spacing: 4) {
                                        Image(systemName: att.kind == "IMAGE" ? "photo" : "doc")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.primary)
                                        Text(att.fileName)
                                            .font(.caption2)
                                            .lineLimit(1)
                                            .frame(maxWidth: 120)
                                        Button {
                                            controller.removeAiDraftAttachment(index: att.index)
                                        } label: {
                                            Image(systemName: "xmark.circle.fill")
                                                .font(.caption2)
                                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                        }
                                        .buttonStyle(.plain)
                                    }
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(theme.palette.selected.opacity(0.6))
                                    .clipShape(Capsule())
                                }
                            }
                        }
                    }

                    HStack(alignment: .bottom, spacing: 8) {
                        Menu {
                            Button {
                                showPhotosPicker = true
                            } label: {
                                Label("从相册选择图片", systemImage: "photo")
                            }
                            Button {
                                showFileImporter = true
                            } label: {
                                Label("从文件选择文档", systemImage: "doc")
                            }
                        } label: {
                            Image(systemName: "paperclip.circle.fill")
                                .font(.title2)
                                .foregroundStyle(theme.palette.primary)
                        }
                        .disabled(controller.aiSending || controller.aiDraftAttachments.count >= 5)

                        TextField("问制度、查数据、办业务…", text: $composerText, axis: .vertical)
                            .lineLimit(1...4)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(theme.palette.surfaceContainer)
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))

                        let canSend = !controller.aiSending && (!composerText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || !controller.aiDraftAttachments.isEmpty)
                        Button {
                            guard canSend else { return }
                            let msg = composerText
                            composerText = ""
                            Task { await controller.sendAiMessage(msg) }
                        } label: {
                            Image(systemName: "arrow.up.circle.fill")
                                .font(.title2)
                                .foregroundStyle(canSend ? theme.palette.primary : theme.palette.onSurfaceVariant.opacity(0.4))
                        }
                        .disabled(!canSend)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(theme.palette.surface)
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭", action: onDismiss)
                }
                ToolbarItem(placement: .principal) {
                    Button {
                        if controller.aiAgents.count > 1 { showAgentSheet = true }
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "sparkles")
                                .font(.caption)
                                .foregroundStyle(theme.palette.primary)
                            Text(activeAgent?.name ?? "AI 全局助手")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(theme.palette.onSurface)
                                .lineLimit(1)
                            if controller.aiAgents.count > 1 {
                                Image(systemName: "chevron.down")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                        }
                    }
                    .buttonStyle(.plain)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 8) {
                        Button {
                            showHistorySheet = true
                        } label: {
                            Image(systemName: "clock.arrow.circlepath")
                        }
                        .accessibilityLabel("历史会话")

                        Button {
                            controller.startNewAiConversation()
                        } label: {
                            Image(systemName: "square.and.pencil")
                        }
                        .accessibilityLabel("新对话")
                    }
                }
            }
        }
        .onAppear {
            if let prompt = initialPrompt?.trimmingCharacters(in: .whitespacesAndNewlines), !prompt.isEmpty {
                composerText = prompt
                onConsumeInitialPrompt()
            }
        }
        .photosPicker(isPresented: $showPhotosPicker, selection: $selectedPhotoItem, matching: .images)
        .onChange(of: selectedPhotoItem) { _, item in
            guard let item else { return }
            selectedPhotoItem = nil
            Task {
                if let data = try? await item.loadTransferable(type: Data.self) {
                    controller.addAiDraftAttachment(
                        fileName: "photo_\(Int(Date().timeIntervalSince1970)).jpg",
                        mimeType: "image/jpeg",
                        data: data
                    )
                }
            }
        }
        .fileImporter(
            isPresented: $showFileImporter,
            allowedContentTypes: [.pdf, .plainText, .json, .image, .data],
            allowsMultipleSelection: false
        ) { result in
            if case .success(let urls) = result, let url = urls.first {
                let accessed = url.startAccessingSecurityScopedResource()
                defer { if accessed { url.stopAccessingSecurityScopedResource() } }
                if let data = try? Data(contentsOf: url) {
                    let mime = UTType(filenameExtension: url.pathExtension)?.preferredMIMEType ?? "application/octet-stream"
                    controller.addAiDraftAttachment(
                        fileName: url.lastPathComponent,
                        mimeType: mime,
                        data: data
                    )
                }
            }
        }
        .sheet(isPresented: $showHistorySheet) {
            historySheet
        }
        .sheet(isPresented: $showAgentSheet) {
            agentPickerSheet
        }
        .sheet(isPresented: $showModelSheet) {
            modelPickerSheet
        }
        .sheet(isPresented: $showThinkingSheet) {
            thinkingPickerSheet
        }
    }

    private var welcomeCard: some View {
        let prompts = [
            "帮我检索公司最新的差旅与费用报销制度",
            "列出我当前有权访问的业务应用与表单",
            "汇总近期重要通知公告与待办事项"
        ]
        return SimplePointCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 10) {
                    Image(systemName: "sparkles")
                        .font(.title2)
                        .foregroundStyle(theme.palette.primary)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(activeAgent?.name ?? "企业全局 AI 助手")
                            .font(.headline)
                            .foregroundStyle(theme.palette.onSurface)
                        Text(activeAgent?.summaryText ?? "已接入企业制度、业务应用与 DNA 数据分析能力")
                            .font(.caption)
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                    }
                }
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(prompts, id: \.self) { p in
                        Button {
                            Task { await controller.sendAiMessage(p) }
                        } label: {
                            HStack {
                                Text(p)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurface)
                                Spacer()
                                Image(systemName: "arrow.up.right")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.primary)
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 8)
                            .background(theme.palette.selected.opacity(0.45))
                            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private var historySheet: some View {
        NavigationStack {
            List {
                if controller.aiConversations.isEmpty {
                    Text("暂无历史会话")
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                } else {
                    ForEach(controller.aiConversations) { conv in
                        HStack {
                            Button {
                                showHistorySheet = false
                                Task { await controller.openAiConversation(conv.id) }
                            } label: {
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(conv.title.isEmpty ? "未命名会话" : conv.title)
                                        .font(.subheadline.weight(.medium))
                                        .foregroundStyle(theme.palette.onSurface)
                                        .lineLimit(1)
                                    Text("\(conv.agentName.isEmpty ? conv.agentCode : conv.agentName) · \(conv.messageCount) 条消息")
                                        .font(.caption)
                                        .foregroundStyle(theme.palette.onSurfaceVariant)
                                }
                            }
                            .buttonStyle(.plain)
                            Spacer()
                            Button(role: .destructive) {
                                Task { await controller.deleteAiConversation(conv.id) }
                            } label: {
                                Image(systemName: "trash")
                                    .font(.caption)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .navigationTitle("历史会话")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { showHistorySheet = false }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("新对话") {
                        showHistorySheet = false
                        controller.startNewAiConversation()
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }

    private var agentPickerSheet: some View {
        NavigationStack {
            List(controller.aiAgents) { agent in
                Button {
                    showAgentSheet = false
                    controller.selectAiAgent(agent.code)
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(agent.name)
                                .foregroundStyle(theme.palette.onSurface)
                            if let summary = agent.summaryText, !summary.isEmpty {
                                Text(summary)
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                    .lineLimit(2)
                            }
                        }
                        Spacer()
                        if agent.code == controller.aiActiveAgentCode {
                            Image(systemName: "checkmark")
                                .foregroundStyle(theme.palette.primary)
                        }
                    }
                }
            }
            .navigationTitle("切换智能体")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { showAgentSheet = false }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private var modelPickerSheet: some View {
        NavigationStack {
            List(effectiveModels) { model in
                Button {
                    showModelSheet = false
                    controller.selectAiModel(model.id)
                } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(model.displayName.isEmpty ? model.modelId : model.displayName)
                                .foregroundStyle(theme.palette.onSurface)
                            Text("\(model.modelId) · \(model.scopeType)")
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                        }
                        Spacer()
                        if model.id == controller.aiSelectedModelId {
                            Image(systemName: "checkmark")
                                .foregroundStyle(theme.palette.primary)
                        }
                    }
                }
            }
            .navigationTitle("选择对话模型")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { showModelSheet = false }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private var thinkingPickerSheet: some View {
        let efforts = ["NONE", "LOW", "MEDIUM", "HIGH"]
        return NavigationStack {
            List(efforts, id: \.self) { effort in
                Button {
                    showThinkingSheet = false
                    controller.selectAiThinkingEffort(effort)
                } label: {
                    HStack {
                        Text(thinkingLabel(effort))
                            .foregroundStyle(theme.palette.onSurface)
                        Spacer()
                        if effort.caseInsensitiveCompare(controller.aiSelectedThinkingEffort) == .orderedSame {
                            Image(systemName: "checkmark")
                                .foregroundStyle(theme.palette.primary)
                        }
                    }
                }
            }
            .navigationTitle("切换思考强度")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { showThinkingSheet = false }
                }
            }
        }
        .presentationDetents([.medium])
    }

    private func thinkingLabel(_ raw: String) -> String {
        switch raw.uppercased() {
        case "NONE": return "思考: 关闭"
        case "LOW": return "思考: 低"
        case "HIGH": return "思考: 高"
        default: return "思考: 中"
        }
    }
}

private struct AiMessageRowView: View {
    @Environment(\.spTheme) private var theme
    let message: AiMessageRow
    let agentName: String
    let decidingActionId: String?
    let onDecide: (String, Bool) -> Void
    let onOpenRoute: (String) -> Void

    @State private var reasoningExpanded: Bool = false

    var body: some View {
        if message.role.uppercased() == "USER" {
            HStack {
                Spacer(minLength: 44)
                VStack(alignment: .trailing, spacing: 4) {
                    if !message.attachmentNames.isEmpty {
                        HStack(spacing: 4) {
                            ForEach(message.attachmentNames, id: \.self) { name in
                                SimplePointStatusBadge(label: "📎 \(name)", tone: .info)
                            }
                        }
                    }
                    Text(message.content)
                        .font(.subheadline)
                        .foregroundStyle(.white)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 9)
                        .background(theme.palette.primary)
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
            }
        } else {
            SimplePointCard {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 6) {
                        Image(systemName: "sparkles")
                            .font(.caption)
                            .foregroundStyle(theme.palette.primary)
                        Text(agentName)
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(theme.palette.onSurface)
                        if let eff = message.thinkingEffort, !eff.isEmpty, eff.uppercased() != "NONE" {
                            SimplePointStatusBadge(label: eff.uppercased(), tone: .info)
                        }
                        Spacer()
                        if !message.content.isEmpty {
                            Button {
                                #if canImport(UIKit)
                                UIPasteboard.general.string = message.content
                                #endif
                            } label: {
                                Image(systemName: "doc.on.doc")
                                    .font(.caption)
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    if let reasoning = message.reasoningContent, !reasoning.isEmpty {
                        DisclosureGroup("思考过程", isExpanded: $reasoningExpanded) {
                            Text(reasoning)
                                .font(.caption)
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .padding(.top, 4)
                        }
                        .font(.caption.weight(.medium))
                        .foregroundStyle(theme.palette.onSurfaceVariant)
                        .padding(8)
                        .background(theme.palette.surfaceContainer)
                        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    }

                    if !message.toolTraces.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(message.toolTraces) { trace in
                                    HStack(spacing: 4) {
                                        Image(systemName: "wrench.and.screwdriver")
                                            .font(.caption2)
                                            .foregroundStyle(theme.palette.primary)
                                        Text(trace.toolName.isEmpty ? trace.toolCode : trace.toolName)
                                            .font(.caption2)
                                        SimplePointStatusBadge(label: trace.status, tone: .fromStatus(trace.status))
                                    }
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(theme.palette.surfaceContainer)
                                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                                }
                            }
                        }
                    }

                    if !message.content.isEmpty {
                        SimpleMarkdownView(markdown: message.content, onOpenLink: onOpenRoute)
                    }

                    if let pending = message.pendingAction {
                        VStack(alignment: .leading, spacing: 8) {
                            HStack(spacing: 6) {
                                SimplePointStatusBadge(
                                    label: pending.status.uppercased() == "PENDING" ? "待确认执行" : pending.status,
                                    tone: pending.status.uppercased() == "PENDING" ? .warning : .success
                                )
                                Text(pending.toolName.isEmpty ? pending.toolCode : pending.toolName)
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(theme.palette.onSurface)
                            }
                            if !pending.argumentsJson.isEmpty {
                                Text(pending.argumentsJson)
                                    .font(.caption2.monospaced())
                                    .foregroundStyle(theme.palette.onSurfaceVariant)
                                    .lineLimit(5)
                            }
                            if pending.status.uppercased() == "PENDING" {
                                HStack(spacing: 8) {
                                    Button("确认执行") {
                                        onDecide(pending.id, true)
                                    }
                                    .buttonStyle(.borderedProminent)
                                    .disabled(decidingActionId == pending.id)

                                    Button("拒绝取消", role: .destructive) {
                                        onDecide(pending.id, false)
                                    }
                                    .buttonStyle(.bordered)
                                    .disabled(decidingActionId == pending.id)
                                }
                            }
                        }
                        .padding(10)
                        .background(theme.palette.surfaceContainer)
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }

                    if !message.citations.isEmpty {
                        Divider()
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(message.citations) { cit in
                                    Button {
                                        if let url = cit.linkUrl, !url.isEmpty {
                                            onOpenRoute(url)
                                        }
                                    } label: {
                                        HStack(spacing: 4) {
                                            Image(systemName: "link")
                                                .font(.caption2)
                                            Text(cit.title.isEmpty ? cit.sourceType : cit.title)
                                                .font(.caption2)
                                                .lineLimit(1)
                                        }
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 4)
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
        }
    }
}

import Foundation
#if canImport(SimplePointShared)
import SimplePointShared
#endif

extension MobileAppController {

    // MARK: - Portal Actions

    func switchPortal(_ portalId: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        portalLoading = true
        _ = try? await runtime.portal.switchPortal(discovery: d, workspace: ctx, portalId: portalId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func openPortalView(_ portalId: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        portalLoading = true
        _ = try? await runtime.portal.loadPortalView(discovery: d, workspace: ctx, portalId: portalId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    // MARK: - Enterprise Content Center Actions

    func contentItems(for kind: ContentCategoryTab) -> [ContentEntryItem] {
        switch kind {
        case .announcement: return contentAnnouncements
        case .policy: return contentPolicies
        case .news: return contentNews
        }
    }

    func contentHasMore(for kind: ContentCategoryTab) -> Bool {
        switch kind {
        case .announcement: return contentHasMoreAnnouncements
        case .policy: return contentHasMorePolicies
        case .news: return contentHasMoreNews
        }
    }

    func loadContentList(kind: ContentCategoryTab, keyword: String, append: Bool) async {
        contentActiveKind = kind
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let kmpKind = IosRuntimeBridge.shared.contentKindFromWire(raw: kind.rawValue)
        if !append { contentLoading = true } else { contentLoadingMore = true }
        try? await runtime.content.loadList(
            discovery: d,
            workspace: ctx,
            kind: kmpKind,
            keyword: keyword,
            append: append
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func openContentDetail(kind: ContentCategoryTab, id: String) async {
        contentActiveKind = kind
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let kmpKind = IosRuntimeBridge.shared.contentKindFromWire(raw: kind.rawValue)
        contentDetailLoading = true
        _ = try? await runtime.content.loadDetail(discovery: d, workspace: ctx, kind: kmpKind, id: id)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func closeContentDetail() {
        contentSelectedItem = nil
        contentSelectedComments = []
        contentFeedback = nil
        #if canImport(SimplePointShared)
        runtime.content.clearDetail()
        #endif
    }

    func acknowledgeContent(kind: ContentCategoryTab, id: String, remark: String?) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let kmpKind = IosRuntimeBridge.shared.contentKindFromWire(raw: kind.rawValue)
        contentActionBusy = true
        _ = try? await runtime.content.acknowledge(
            discovery: d,
            workspace: ctx,
            kind: kmpKind,
            id: id,
            remark: remark
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func toggleNewsLike(_ newsId: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        contentActionBusy = true
        _ = try? await runtime.content.toggleNewsLike(discovery: d, workspace: ctx, id: newsId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func postNewsComment(newsId: String, body: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        contentActionBusy = true
        _ = try? await runtime.content.postNewsComment(
            discovery: d,
            workspace: ctx,
            newsId: newsId,
            body: body
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    // MARK: - Global AI Assistant Actions

    func loadAiBootstrap(preferredAgentCode: String? = nil) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        aiLoading = true
        try? await runtime.aiAssistant.loadBootstrap(
            discovery: d,
            workspace: ctx,
            preferredAgentCode: preferredAgentCode
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectAiAgent(_ agentCode: String) {
        #if canImport(SimplePointShared)
        runtime.aiAssistant.selectAgent(agentCode: agentCode)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectAiModel(_ modelId: String) {
        #if canImport(SimplePointShared)
        runtime.aiAssistant.selectModel(modelId: modelId)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func selectAiThinkingEffort(_ effort: String) {
        #if canImport(SimplePointShared)
        runtime.aiAssistant.selectThinkingEffort(effort: effort)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func startNewAiConversation() {
        #if canImport(SimplePointShared)
        runtime.aiAssistant.startNewConversation(agentCode: nil)
        syncAllSnapshotsFromKmp()
        #endif
    }

    func openAiConversation(_ conversationId: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        aiLoading = true
        _ = try? await runtime.aiAssistant.openConversation(
            discovery: d,
            workspace: ctx,
            conversationId: conversationId
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func deleteAiConversation(_ conversationId: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        _ = try? await runtime.aiAssistant.deleteConversation(
            discovery: d,
            workspace: ctx,
            conversationId: conversationId
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func addAiDraftAttachment(fileName: String, mimeType: String, data: Data) {
        #if canImport(SimplePointShared)
        let kind = mimeType.lowercased().hasPrefix("image/") ? "IMAGE" : "DOCUMENT"
        let payload = IosRuntimeBridge.shared.createAiAttachmentPayload(
            fileName: fileName,
            mimeType: mimeType,
            base64Data: data.base64EncodedString(),
            size: Int64(data.count),
            kind: kind
        )
        if let err = runtime.aiAssistant.addDraftAttachment(attachment: payload), !err.isEmpty {
            aiError = err
        } else {
            syncAllSnapshotsFromKmp()
        }
        #endif
    }

    func removeAiDraftAttachment(index: Int) {
        #if canImport(SimplePointShared)
        runtime.aiAssistant.removeDraftAttachment(index: Int32(index))
        syncAllSnapshotsFromKmp()
        #endif
    }

    func sendAiMessage(_ text: String) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        let pageCtx = IosRuntimeBridge.shared.createAiPageContext(
            route: "/mobile/ios/ai/assistant",
            title: activeTenant?.tenantName
        )
        aiSending = true
        _ = try? await runtime.aiAssistant.sendMessage(
            discovery: d,
            workspace: ctx,
            text: text,
            pageContext: pageCtx
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    func decideAiPendingAction(actionId: String, approve: Bool) async {
        #if canImport(SimplePointShared)
        guard let d = runtime.serverProfiles.state.value.activeDiscovery,
              let ctx = runtime.workspace.state.value.workspaceContext else { return }
        aiDecidingActionId = actionId
        _ = try? await runtime.aiAssistant.decidePendingAction(
            discovery: d,
            workspace: ctx,
            actionId: actionId,
            approve: approve
        )
        syncAllSnapshotsFromKmp()
        #endif
    }

    // MARK: - KMP Snapshot Projections (Portal, Content, AI, Unified Search)

    #if canImport(SimplePointShared)
    internal func syncPortalContentAiAndSearchFromKmp() {
        let serverState = runtime.serverProfiles.state.value
        hasContentAccess = serverState.activeDiscovery?.capabilities.content ?? false
        hasAiAccess = serverState.activeDiscovery?.capabilities.aiAssistant ?? false

        // 1. Portal
        let portalState = runtime.portal.state.value
        portalLoading = portalState.loading || portalState.switching
        portalError = portalState.errorMessage
        if let bundle = portalState.bundle {
            portalCanSwitch = bundle.effectiveCanSwitch
            portalActiveOption = PortalOptionItem(
                id: bundle.activePortal.id,
                code: bundle.activePortal.code,
                name: bundle.activePortal.localizedName(locale: activeLocale),
                scopeType: bundle.activePortal.scopeType,
                summary: bundle.activePortal.localizedDescription(locale: activeLocale)
            )
            portalAvailableOptions = bundle.availablePortals.map { opt in
                PortalOptionItem(
                    id: opt.id,
                    code: opt.code,
                    name: opt.localizedName(locale: activeLocale),
                    scopeType: opt.scopeType,
                    summary: opt.localizedDescription(locale: activeLocale)
                )
            }
            portalWidgets = portalState.orderedMobileWidgets().map { widget in
                projectPortalWidget(widget, state: portalState)
            }
        } else {
            portalCanSwitch = false
            portalActiveOption = nil
            portalAvailableOptions = []
            portalWidgets = []
        }

        portalInfraError = portalState.infraError
        if let infra = portalState.infraSnapshot {
            let deadCount = (infra.eventLedger?.outboxDead ?? 0) + (infra.eventLedger?.inboxDead ?? 0)
            portalInfraOverview = PortalInfraOverviewData(
                totalServices: Int(infra.totalServices),
                healthyServices: Int(infra.healthyServices),
                totalInstances: Int(infra.totalInstances),
                healthyInstances: Int(infra.healthyInstances),
                rpcRouteCount: Int(infra.rpcRouteCount),
                httpRouteCount: Int(infra.httpRouteCount),
                gatewayRouteCount: Int(infra.gatewayRouteCount),
                rpcFailedCalls: infra.rpcFailedCalls,
                brokerStatus: infra.brokerOverview?.status ?? "UNKNOWN",
                deadEventsCount: deadCount,
                recentConfigChangeCount: infra.recentConfigChangeCount,
                services: infra.services.map { svc in
                    PortalInfraServiceSummary(
                        id: svc.serviceId,
                        healthStatus: svc.healthStatus,
                        healthyInstances: Int(svc.healthyInstances),
                        totalInstances: Int(svc.totalInstances)
                    )
                },
                recentConfigChanges: infra.recentConfigChanges.map { rev in
                    PortalInfraConfigRevisionSummary(
                        id: rev.id,
                        groupName: rev.groupName,
                        dataId: rev.dataId,
                        versionNo: rev.versionNo,
                        action: rev.action
                    )
                }
            )
        } else {
            portalInfraOverview = nil
        }

        // 2. Enterprise Content Center
        let cs = runtime.content.state.value
        contentActiveKind = ContentCategoryTab(rawValue: cs.activeKind.name) ?? .announcement
        contentLoading = cs.loading
        contentLoadingMore = cs.loadingMore
        contentDetailLoading = cs.detailLoading
        contentActionBusy = cs.actionBusy
        contentFeedback = cs.feedbackMessage
        contentError = cs.errorMessage
        contentAnnouncements = cs.announcements.map(projectContentItem)
        contentPolicies = cs.policies.map(projectContentItem)
        contentNews = cs.news.map(projectContentItem)
        contentHasMoreAnnouncements = cs.hasMoreAnnouncements
        contentHasMorePolicies = cs.hasMorePolicies
        contentHasMoreNews = cs.hasMoreNews
        contentSelectedItem = cs.selectedItem.map(projectContentItem)
        contentSelectedComments = cs.selectedComments.map { c in
            ContentCommentRow(id: c.id, userName: c.userName, body: c.body, createdAt: c.createdAt)
        }

        // 3. Global AI Assistant
        let ai = runtime.aiAssistant.state.value
        aiLoading = ai.loading
        aiSending = ai.sending
        aiDecidingActionId = ai.decidingActionId
        aiActiveConversationId = ai.activeConversationId
        aiActiveAgentCode = ai.activeAgentCode
        aiSelectedModelId = ai.selectedModelId
        aiSelectedThinkingEffort = ai.selectedThinkingEffort
        aiError = ai.errorMessage
        aiGlobalModels = ai.globalModels.map(projectAiModel)
        aiAgents = ai.agents.map { ag in
            AiAgentChoiceItem(
                id: ag.id,
                code: ag.code,
                name: ag.name,
                summaryText: ag.summaryText,
                defaultModelId: ag.defaultModelId,
                defaultModelName: ag.defaultModelName,
                allowUserModelSwitch: ag.allowUserModelSwitch,
                allowUserThinkingSwitch: ag.allowUserThinkingSwitch,
                defaultThinkingEffort: ag.defaultThinkingEffort,
                allowedThinkingEfforts: ag.allowedThinkingEfforts,
                publishToGlobalCopilot: ag.publishToGlobalCopilot,
                availableModels: ag.availableModels.map(projectAiModel)
            )
        }
        aiConversations = ai.conversations.map { conv in
            AiConversationSummaryRow(
                id: conv.id,
                agentCode: conv.agentCode,
                agentName: conv.agentName,
                title: conv.title,
                messageCount: Int(conv.messageCount),
                lastMessageAt: conv.lastMessageAt
            )
        }
        aiDraftAttachments = Array(ai.draftAttachments.enumerated()).map { idx, att in
            AiDraftAttachmentRow(
                id: "draft-\(idx)-\(att.fileName ?? "file")",
                index: idx,
                fileName: att.fileName ?? "file",
                mimeType: att.mimeType ?? "application/octet-stream",
                size: att.size?.int64Value ?? 0,
                kind: att.kind ?? "DOCUMENT"
            )
        }
        aiMessages = ai.messages.map { msg in
            AiMessageRow(
                id: msg.id,
                role: msg.role,
                content: msg.content ?? "",
                reasoningContent: msg.reasoningContent,
                thinkingEffort: msg.thinkingEffort,
                attachmentNames: msg.attachments.map { $0.fileName },
                toolTraces: Array(msg.toolTraces.enumerated()).map { idx, t in
                    AiToolTraceRow(
                        id: "\(msg.id)-trace-\(idx)",
                        toolCode: t.toolCode,
                        toolName: t.toolName,
                        status: t.status,
                        resultPreview: t.resultPreview
                    )
                },
                citations: Array(msg.citations.enumerated()).map { idx, c in
                    AiCitationRow(
                        id: "\(msg.id)-cit-\(idx)",
                        sourceType: c.sourceType,
                        title: c.title,
                        snippet: c.snippet,
                        linkUrl: c.linkUrl
                    )
                },
                pendingAction: msg.pendingAction.map { act in
                    AiPendingActionModel(
                        id: act.id,
                        toolCode: act.toolCode,
                        toolName: act.toolName,
                        argumentsJson: act.argumentsJson,
                        status: act.status
                    )
                }
            )
        }

        // 4. Unified Server Search Categories (/common/search)
        let gs = runtime.globalSearch.state.value
        globalSearchServerCategories = gs.serverCategories.map { cat in
            GlobalServerSearchCategoryItem(
                id: "cat-\(cat.type)",
                key: cat.key,
                type: cat.type,
                items: cat.items.map { hit in
                    GlobalServerSearchHitItem(
                        id: hit.id,
                        type: hit.type,
                        category: hit.category,
                        title: hit.title,
                        snippet: hit.snippet,
                        url: hit.url,
                        badge: hit.badge
                    )
                }
            )
        }
    }

    private func projectPortalWidget(_ widget: PortalWidgetInstance, state: PortalUiState) -> PortalWidgetItem {
        let dynBanners = (state.embeddedBanners[widget.instanceId] ?? []).map { b in
            PortalBannerSlideItem(
                id: "dyn-\(b.id)",
                title: b.title,
                subtitle: b.subtitle,
                badge: b.sourceType.uppercased() == "ANNOUNCEMENT" ? "公告" : "新闻",
                linkUrl: b.linkUrl.isEmpty ? nil : b.linkUrl,
                tone: b.tone
            )
        }
        let staticBanners = widget.bannerSlides(locale: activeLocale).map { s in
            PortalBannerSlideItem(
                id: s.slideId,
                title: s.title,
                subtitle: s.subtitle,
                badge: s.badge,
                linkUrl: s.linkUrl,
                tone: s.tone
            )
        }
        let sourceMode = (IosRuntimeBridge.shared.widgetConfigString(widget: widget, key: "sourceMode") ?? "CONTENT_NEWS").uppercased()
        let mergedBanners: [PortalBannerSlideItem] = {
            if sourceMode == "STATIC" { return staticBanners }
            if sourceMode == "CONTENT_MIXED" { return dynBanners.isEmpty ? staticBanners : (dynBanners + staticBanners) }
            return dynBanners.isEmpty ? staticBanners : dynBanners
        }()

        let contentSnap = state.embeddedContentFeeds[widget.instanceId]
        let formSnap = state.embeddedFormLists[widget.instanceId].map { f in
            PortalFormListWidgetData(
                applicationId: f.applicationId,
                pageId: f.pageId,
                total: f.total,
                rows: f.rows.map { PortalFormRowSummary(id: $0.recordId, primaryText: $0.primaryText, secondaryText: $0.secondaryText) },
                errorMessage: f.errorMessage
            )
        }
        let metricSnap = state.embeddedMetrics[widget.instanceId].map { m in
            PortalMetricWidgetData(
                applicationId: m.applicationId,
                pageId: m.pageId,
                formattedValue: m.formattedValue,
                progressRatio: m.progressRatio.map { Double($0.floatValue) },
                errorMessage: m.errorMessage
            )
        }
        let approvalSnap = state.embeddedApprovals[widget.instanceId].map { a in
            PortalApprovalWidgetData(
                pendingCount: a.pendingCount,
                pendingRows: a.pendingRows.map { r in
                    PortalApprovalRowItem(id: r.id, taskId: r.taskId, processInstanceId: r.processInstanceId, title: r.title, subtitle: r.subtitle, claimable: r.claimable)
                },
                startedRows: a.startedRows.map { r in
                    PortalApprovalRowItem(id: r.id, taskId: r.taskId, processInstanceId: r.processInstanceId, title: r.title, subtitle: r.subtitle, claimable: r.claimable)
                },
                errorMessage: a.errorMessage
            )
        }
        let teamSnap = state.embeddedTeamDirectories[widget.instanceId].map { t in
            PortalTeamWidgetData(
                total: t.total,
                members: t.members.map { m in
                    PortalTeamMemberSummary(id: m.userId, name: m.name, jobTitle: m.jobTitle, orgName: m.orgName, departmentLeader: m.departmentLeader)
                },
                errorMessage: t.errorMessage
            )
        }
        let eval = state.embeddedAnalytics[widget.instanceId]
        let kpiPairs: [(label: String, value: String)] = (eval?.widgets ?? [])
            .filter { $0.kind == .kpi }
            .prefix(4)
            .map { (label: $0.title, value: $0.formattedMetricValue) }

        let children: [PortalWidgetItem] = widget.widgetType == "layout.tabs"
            ? widget.tabItems(locale: activeLocale).map { tab in
                projectPortalWidget(tab.toVirtualWidget(parent: widget), state: state)
            }
            : []

        return PortalWidgetItem(
            id: widget.instanceId,
            widgetType: widget.widgetType,
            title: widget.localizedTitle(locale: activeLocale),
            subtitle: widget.localizedSubtitle(locale: activeLocale),
            locked: widget.locked,
            markdownContent: IosRuntimeBridge.shared.widgetConfigString(widget: widget, key: "content") ?? "",
            agentCode: IosRuntimeBridge.shared.widgetConfigString(widget: widget, key: "agentCode"),
            placeholderText: IosRuntimeBridge.shared.widgetConfigString(widget: widget, key: "placeholder"),
            presetPrompts: IosRuntimeBridge.shared.widgetPresetPrompts(widget: widget),
            dashboardId: IosRuntimeBridge.shared.widgetConfigString(widget: widget, key: "dashboardId"),
            quickLinks: Array(widget.quickLinks().enumerated()).map { idx, q in
                PortalQuickLinkItem(id: "\(widget.instanceId)-ql-\(idx)", title: q.title, subtitle: q.subtitle, url: q.url)
            },
            quickCreateItems: Array(widget.quickCreateItems().enumerated()).map { idx, item in
                PortalQuickCreateEntry(id: "\(widget.instanceId)-qc-\(idx)", applicationId: item.applicationId, pageId: item.pageId, label: item.label)
            },
            bannerSlides: mergedBanners,
            featuredDocs: widget.featuredDocs(locale: activeLocale).map { d in
                PortalFeaturedDocItem(id: d.docId, title: d.title, category: d.category, summary: d.summary, url: d.url)
            },
            contentItems: (contentSnap?.items ?? []).map(projectContentItem),
            contentError: contentSnap?.errorMessage,
            formListData: formSnap,
            metricData: metricSnap,
            approvalData: approvalSnap,
            teamData: teamSnap,
            analyticsSummaryTitle: eval?.name,
            analyticsKpiPairs: kpiPairs,
            analyticsError: state.embeddedAnalyticsErrors[widget.instanceId],
            childTabWidgets: children
        )
    }

    private func projectContentItem(_ item: UnifiedContentItem) -> ContentEntryItem {
        ContentEntryItem(
            id: item.id,
            kind: ContentCategoryTab(rawValue: item.kind.name) ?? .announcement,
            code: item.code,
            title: item.title,
            summary: item.summary,
            contentMarkdown: item.contentMarkdown,
            categoryOrChannel: item.categoryOrChannel,
            priority: item.priority,
            versionLabel: item.versionLabel,
            pinnedOrHeadline: item.pinnedOrHeadline,
            requireAck: item.requireAck,
            acknowledged: item.acknowledged,
            acknowledgedAt: item.acknowledgedAt,
            ackProgressLabel: item.ackProgressLabel,
            publisherName: item.publisherName,
            departmentName: item.departmentName,
            publishTime: item.publishTime,
            effectiveDate: item.effectiveDate,
            attachments: Array(item.attachments.enumerated()).map { idx, a in
                ContentAttachmentRow(
                    id: "\(item.id)-att-\(idx)",
                    objectId: a.objectId,
                    fileName: a.fileName,
                    contentType: a.contentType,
                    sizeBytes: a.sizeBytes?.int64Value
                )
            },
            viewCount: item.viewCount,
            likeCount: item.likeCount,
            commentCount: item.commentCount,
            currentUserLiked: item.currentUserLiked,
            allowComments: item.allowComments
        )
    }

    private func projectAiModel(_ m: AiAgentModelOption) -> AiModelChoiceItem {
        AiModelChoiceItem(id: m.id, modelId: m.modelId, displayName: m.displayName, scopeType: m.scopeType)
    }
    #endif
}

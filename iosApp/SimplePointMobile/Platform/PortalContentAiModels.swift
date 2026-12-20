import Foundation

// MARK: - Swift Presentation Models for Portal, Enterprise Content Center, Global AI Assistant & Unified Search

struct PortalOptionItem: Identifiable, Hashable {
    let id: String
    let code: String
    let name: String
    let scopeType: String
    let summary: String?
}

struct PortalBannerSlideItem: Identifiable, Hashable {
    let id: String
    let title: String
    let subtitle: String?
    let badge: String?
    let linkUrl: String?
    let tone: String?
}

struct PortalQuickLinkItem: Identifiable, Hashable {
    let id: String
    let title: String
    let subtitle: String?
    let url: String
}

struct PortalFeaturedDocItem: Identifiable, Hashable {
    let id: String
    let title: String
    let category: String?
    let summary: String?
    let url: String?
}

struct PortalQuickCreateEntry: Identifiable, Hashable {
    let id: String
    let applicationId: String
    let pageId: String
    let label: String
}

struct PortalFormRowSummary: Identifiable, Hashable {
    let id: String
    let primaryText: String
    let secondaryText: String?
}

struct PortalFormListWidgetData {
    let applicationId: String
    let pageId: String
    let total: Int64
    let rows: [PortalFormRowSummary]
    let errorMessage: String?
}

struct PortalMetricWidgetData {
    let applicationId: String
    let pageId: String
    let formattedValue: String
    let progressRatio: Double?
    let errorMessage: String?
}

struct PortalApprovalRowItem: Identifiable, Hashable {
    let id: String
    let taskId: String?
    let processInstanceId: String
    let title: String
    let subtitle: String?
    let claimable: Bool
}

struct PortalApprovalWidgetData {
    let pendingCount: Int64
    let pendingRows: [PortalApprovalRowItem]
    let startedRows: [PortalApprovalRowItem]
    let errorMessage: String?
}

struct PortalTeamMemberSummary: Identifiable, Hashable {
    let id: String
    let name: String
    let jobTitle: String?
    let orgName: String?
    let departmentLeader: Bool
}

struct PortalTeamWidgetData {
    let total: Int64
    let members: [PortalTeamMemberSummary]
    let errorMessage: String?
}

struct PortalInfraServiceSummary: Identifiable, Hashable {
    let id: String
    let healthStatus: String
    let healthyInstances: Int
    let totalInstances: Int
}

struct PortalInfraConfigRevisionSummary: Identifiable, Hashable {
    let id: String
    let groupName: String
    let dataId: String
    let versionNo: Int64
    let action: String
}

struct PortalInfraOverviewData {
    let totalServices: Int
    let healthyServices: Int
    let totalInstances: Int
    let healthyInstances: Int
    let rpcRouteCount: Int
    let httpRouteCount: Int
    let gatewayRouteCount: Int
    let rpcFailedCalls: Int64
    let brokerStatus: String
    let deadEventsCount: Int64
    let recentConfigChangeCount: Int64
    let services: [PortalInfraServiceSummary]
    let recentConfigChanges: [PortalInfraConfigRevisionSummary]
}

struct PortalWidgetItem: Identifiable {
    let id: String
    let widgetType: String
    let title: String
    let subtitle: String?
    let locked: Bool
    let markdownContent: String
    let agentCode: String?
    let placeholderText: String?
    let presetPrompts: [String]
    let dashboardId: String?
    let quickLinks: [PortalQuickLinkItem]
    let quickCreateItems: [PortalQuickCreateEntry]
    let bannerSlides: [PortalBannerSlideItem]
    let featuredDocs: [PortalFeaturedDocItem]
    let contentItems: [ContentEntryItem]
    let contentError: String?
    let formListData: PortalFormListWidgetData?
    let metricData: PortalMetricWidgetData?
    let approvalData: PortalApprovalWidgetData?
    let teamData: PortalTeamWidgetData?
    let analyticsSummaryTitle: String?
    let analyticsKpiPairs: [(label: String, value: String)]
    let analyticsError: String?
    let childTabWidgets: [PortalWidgetItem]
}

// MARK: - Enterprise Content Center Models

enum ContentCategoryTab: String, CaseIterable, Identifiable {
    case announcement = "ANNOUNCEMENT"
    case policy = "POLICY"
    case news = "NEWS"

    var id: String { rawValue }
    var title: String {
        switch self {
        case .announcement: return "通知公告"
        case .policy: return "规章制度"
        case .news: return "新闻动态"
        }
    }
    var systemImage: String {
        switch self {
        case .announcement: return "megaphone"
        case .policy: return "book.closed"
        case .news: return "newspaper"
        }
    }
}

struct ContentAttachmentRow: Identifiable, Hashable {
    let id: String
    let objectId: String?
    let fileName: String
    let contentType: String?
    let sizeBytes: Int64?
}

struct ContentCommentRow: Identifiable, Hashable {
    let id: String
    let userName: String
    let body: String
    let createdAt: String?
}

struct ContentEntryItem: Identifiable, Hashable {
    let id: String
    let kind: ContentCategoryTab
    let code: String
    let title: String
    let summary: String?
    let contentMarkdown: String
    let categoryOrChannel: String
    let priority: String?
    let versionLabel: String?
    let pinnedOrHeadline: Bool
    let requireAck: Bool
    let acknowledged: Bool
    let acknowledgedAt: String?
    let ackProgressLabel: String
    let publisherName: String?
    let departmentName: String?
    let publishTime: String?
    let effectiveDate: String?
    let attachments: [ContentAttachmentRow]
    let viewCount: Int64
    let likeCount: Int64
    let commentCount: Int64
    let currentUserLiked: Bool
    let allowComments: Bool
}

// MARK: - Global AI Assistant Models

struct AiModelChoiceItem: Identifiable, Hashable {
    let id: String
    let modelId: String
    let displayName: String
    let scopeType: String
}

struct AiAgentChoiceItem: Identifiable, Hashable {
    let id: String
    let code: String
    let name: String
    let summaryText: String?
    let defaultModelId: String?
    let defaultModelName: String?
    let allowUserModelSwitch: Bool
    let allowUserThinkingSwitch: Bool
    let defaultThinkingEffort: String
    let allowedThinkingEfforts: [String]
    let publishToGlobalCopilot: Bool
    let availableModels: [AiModelChoiceItem]
}

struct AiConversationSummaryRow: Identifiable, Hashable {
    let id: String
    let agentCode: String
    let agentName: String
    let title: String
    let messageCount: Int
    let lastMessageAt: String?
}

struct AiDraftAttachmentRow: Identifiable, Hashable {
    let id: String
    let index: Int
    let fileName: String
    let mimeType: String
    let size: Int64
    let kind: String
}

struct AiToolTraceRow: Identifiable, Hashable {
    let id: String
    let toolCode: String
    let toolName: String
    let status: String
    let resultPreview: String?
}

struct AiCitationRow: Identifiable, Hashable {
    let id: String
    let sourceType: String
    let title: String
    let snippet: String?
    let linkUrl: String?
}

struct AiPendingActionModel: Identifiable, Hashable {
    let id: String
    let toolCode: String
    let toolName: String
    let argumentsJson: String
    let status: String
}

struct AiMessageRow: Identifiable, Hashable {
    let id: String
    let role: String
    let content: String
    let reasoningContent: String?
    let thinkingEffort: String?
    let attachmentNames: [String]
    let toolTraces: [AiToolTraceRow]
    let citations: [AiCitationRow]
    let pendingAction: AiPendingActionModel?
}

// MARK: - Unified Global Search Models (/common/search)

struct GlobalServerSearchHitItem: Identifiable, Hashable {
    let id: String
    let type: String
    let category: String
    let title: String
    let snippet: String?
    let url: String
    let badge: String?
}

struct GlobalServerSearchCategoryItem: Identifiable, Hashable {
    let id: String
    let key: String
    let type: String
    let items: [GlobalServerSearchHitItem]
}

package org.simplepoint.mobile.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.personal.PersonalHomeUiState
import org.simplepoint.mobile.feature.portal.PortalApprovalSnapshot
import org.simplepoint.mobile.feature.portal.PortalBannerSlide
import org.simplepoint.mobile.feature.portal.PortalMetricSnapshot
import org.simplepoint.mobile.feature.portal.PortalTeamDirectorySnapshot
import org.simplepoint.mobile.feature.portal.PortalUiState
import org.simplepoint.mobile.feature.portal.PortalWidgetInstance
import org.simplepoint.mobile.feature.workspace.MobileAppEntry
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState
import kotlin.math.roundToInt

internal val PORTAL_DYNAMIC_WIDGET_TYPES = setOf(
    "platform.welcome",
    "platform.quick-apps",
    "platform.local-context",
    "platform.section",
    "analytics.dashboard",
    "analytics.widget-slice",
    "app.form-list",
    "content.markdown",
    "content.announcements",
    "content.policies",
    "content.news-feed",
    "platform.quick-links",
    "workflow.approval-center",
    "app.form-quick-create",
    "app.metric-card",
    "layout.tabs",
    "ai.assistant-entry",
    "ai.agent-chat",
    "content.banner-carousel",
    "personal.schedule-agenda",
    "contacts.team-directory",
    "storage.featured-docs",
    "infra.service-health",
    "infra.mq-overview",
    "infra.service-routes",
    "infra.config-changes",
    "ops.admin-health"
)

@Composable
fun PortalDynamicWidgetCard(
    widget: PortalWidgetInstance,
    portalState: PortalUiState,
    personalState: PersonalHomeUiState,
    workspaceState: WorkspaceUiState = WorkspaceUiState(),
    quickApps: List<MobileAppEntry> = workspaceState.publishedAppEntries,
    hasAiAccess: Boolean = false,
    onOpenPublishedPage: (String, String) -> Unit,
    onOpenAnalyticsDashboard: (String?) -> Unit,
    onOpenWorkflowPending: () -> Unit,
    onOpenWorkflowStarted: () -> Unit,
    onOpenWorkflowTaskId: (String) -> Unit,
    onOpenWorkflowInstanceId: (String) -> Unit,
    onOpenPersonalTodos: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenContactMemberDetail: (String) -> Unit,
    onOpenContentCenter: (ContentKind) -> Unit = {},
    onOpenContentDetail: (ContentKind, String) -> Unit = { _, _ -> },
    onOpenAiAssistant: (agentCode: String?, initialPrompt: String?) -> Unit = { _, _ -> },
    onOpenGlobalSearch: () -> Unit = {},
    onOpenRoute: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    when (widget.widgetType) {
        "platform.welcome" -> PortalWelcomeCard(
            widget = widget,
            workspaceState = workspaceState,
            personalState = personalState,
            hasAiAccess = hasAiAccess,
            onOpenAiAssistant = onOpenAiAssistant,
            onOpenGlobalSearch = onOpenGlobalSearch
        )
        "platform.quick-apps" -> PortalQuickAppsCard(
            widget = widget,
            apps = quickApps,
            onOpenPublishedPage = onOpenPublishedPage,
            onOpenRoute = onOpenRoute
        )
        "platform.local-context" -> PortalLocalContextCard(
            widget = widget,
            workspaceState = workspaceState,
            personalState = personalState
        )
        "platform.section" -> PortalSectionWidgetCard(widget = widget)
        "analytics.dashboard", "analytics.widget-slice" -> PortalEmbeddedAnalyticsCard(
            widget = widget,
            evaluation = portalState.embeddedAnalytics[widget.instanceId],
            errorMessage = portalState.embeddedAnalyticsErrors[widget.instanceId],
            onOpenCockpit = onOpenAnalyticsDashboard
        )
        "app.form-list" -> PortalFormListWidgetCard(
            widget = widget,
            snapshot = portalState.embeddedFormLists[widget.instanceId],
            onOpenPublishedPage = onOpenPublishedPage
        )
        "content.markdown" -> PortalMarkdownWidgetCard(widget = widget)
        "content.announcements" -> PortalContentFeedCard(
            widget = widget,
            kind = ContentKind.ANNOUNCEMENT,
            snapshot = portalState.embeddedContentFeeds[widget.instanceId],
            onOpenContentCenter = onOpenContentCenter,
            onOpenContentDetail = onOpenContentDetail
        )
        "content.policies" -> PortalContentFeedCard(
            widget = widget,
            kind = ContentKind.POLICY,
            snapshot = portalState.embeddedContentFeeds[widget.instanceId],
            onOpenContentCenter = onOpenContentCenter,
            onOpenContentDetail = onOpenContentDetail
        )
        "content.news-feed" -> PortalContentFeedCard(
            widget = widget,
            kind = ContentKind.NEWS,
            snapshot = portalState.embeddedContentFeeds[widget.instanceId],
            onOpenContentCenter = onOpenContentCenter,
            onOpenContentDetail = onOpenContentDetail
        )
        "platform.quick-links" -> PortalQuickLinksWidgetCard(
            widget = widget,
            onOpenRoute = onOpenRoute,
            onOpenExternalUrl = onOpenExternalUrl
        )
        "workflow.approval-center" -> PortalApprovalCenterCard(
            widget = widget,
            snapshot = portalState.embeddedApprovals[widget.instanceId],
            onOpenPending = onOpenWorkflowPending,
            onOpenStarted = onOpenWorkflowStarted,
            onOpenTask = onOpenWorkflowTaskId,
            onOpenInstance = onOpenWorkflowInstanceId
        )
        "app.form-quick-create" -> PortalFormQuickCreateCard(
            widget = widget,
            onOpenPublishedPage = onOpenPublishedPage
        )
        "app.metric-card" -> PortalMetricCardWidget(
            widget = widget,
            snapshot = portalState.embeddedMetrics[widget.instanceId],
            onOpenPublishedPage = onOpenPublishedPage
        )
        "layout.tabs" -> PortalTabContainerCard(
            widget = widget,
            portalState = portalState,
            personalState = personalState,
            workspaceState = workspaceState,
            quickApps = quickApps,
            hasAiAccess = hasAiAccess,
            onOpenPublishedPage = onOpenPublishedPage,
            onOpenAnalyticsDashboard = onOpenAnalyticsDashboard,
            onOpenWorkflowPending = onOpenWorkflowPending,
            onOpenWorkflowStarted = onOpenWorkflowStarted,
            onOpenWorkflowTaskId = onOpenWorkflowTaskId,
            onOpenWorkflowInstanceId = onOpenWorkflowInstanceId,
            onOpenPersonalTodos = onOpenPersonalTodos,
            onOpenContacts = onOpenContacts,
            onOpenContactMemberDetail = onOpenContactMemberDetail,
            onOpenContentCenter = onOpenContentCenter,
            onOpenContentDetail = onOpenContentDetail,
            onOpenAiAssistant = onOpenAiAssistant,
            onOpenGlobalSearch = onOpenGlobalSearch,
            onOpenRoute = onOpenRoute,
            onOpenExternalUrl = onOpenExternalUrl
        )
        "ai.agent-chat" -> PortalAgentChatCard(
            widget = widget,
            agents = portalState.embeddedAiAgents,
            onOpenAiAssistant = onOpenAiAssistant
        )
        "ai.assistant-entry" -> PortalAiAssistantCard(
            widget = widget,
            onOpenAiAssistant = onOpenAiAssistant,
            onOpenRoute = onOpenRoute
        )
        "content.banner-carousel" -> PortalBannerCarouselCard(
            widget = widget,
            dynamicBanners = portalState.embeddedBanners[widget.instanceId].orEmpty(),
            onOpenRoute = onOpenRoute,
            onOpenExternalUrl = onOpenExternalUrl
        )
        "personal.schedule-agenda" -> PortalScheduleAgendaCard(
            widget = widget,
            personalState = personalState,
            onOpenPersonalTodos = onOpenPersonalTodos,
            onOpenRoute = onOpenRoute
        )
        "contacts.team-directory" -> PortalTeamDirectoryCard(
            widget = widget,
            snapshot = portalState.embeddedTeamDirectories[widget.instanceId],
            onOpenContacts = onOpenContacts,
            onOpenMember = onOpenContactMemberDetail
        )
        "storage.featured-docs" -> PortalFeaturedDocsCard(
            widget = widget,
            onOpenRoute = onOpenRoute,
            onOpenExternalUrl = onOpenExternalUrl
        )
        "infra.service-health",
        "infra.mq-overview",
        "infra.service-routes",
        "infra.config-changes",
        "ops.admin-health" -> PortalInfraMonitorCard(
            widget = widget,
            snapshot = portalState.infraSnapshot,
            errorMessage = portalState.infraError
        )
    }
}

@Composable
fun PortalApprovalCenterCard(
    widget: PortalWidgetInstance,
    snapshot: PortalApprovalSnapshot?,
    onOpenPending: () -> Unit,
    onOpenStarted: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenInstance: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    var tabIndex by remember(widget.instanceId) { mutableIntStateOf(0) }

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Approval,
                        contentDescription = null,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.localizedTitle(tr.locale).ifBlank { if (isEn) "Approval Center" else "审批中心" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (snapshot != null && snapshot.pendingCount > 0L) {
                        SimplePointStatusBadge(
                            label = snapshot.pendingCount.toString(),
                            tone = SemanticStatusTone.WARNING
                        )
                    }
                }
                TextButton(
                    onClick = { if (tabIndex == 0) onOpenPending() else onOpenStarted() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isEn) "View All" else "全部审批",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    label = { Text(if (isEn) "Pending" else "待我审批") }
                )
                FilterChip(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    label = { Text(if (isEn) "Started" else "我发起的") }
                )
            }

            val snapshotError = snapshot?.errorMessage
            if (snapshot == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (snapshotError != null) {
                Text(
                    text = snapshotError,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                val rows = if (tabIndex == 0) snapshot.pendingRows else snapshot.startedRows
                if (rows.isEmpty()) {
                    Text(
                        text = if (isEn) "No items in this queue" else "当前暂无审批记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor
                    )
                } else {
                    rows.forEachIndexed { idx, row ->
                        if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val tid = row.taskId?.takeIf { it.isNotBlank() }
                                    if (tid != null) onOpenTask(tid)
                                    else if (row.processInstanceId.isNotBlank()) onOpenInstance(row.processInstanceId)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                row.subtitle?.let { sub ->
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SimplePointStatusBadge(
                                label = if (tabIndex == 0 && row.claimable) tr.workflowBadgeClaimable
                                else if (tabIndex == 0) tr.workflowBadgePending
                                else tr.workflowStatusLabel(row.status),
                                tone = if (tabIndex == 0) {
                                    if (row.claimable) SemanticStatusTone.WARNING else SemanticStatusTone.PRIMARY
                                } else {
                                    SimplePointDesignSystem.statusTone(row.status)
                                }
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortalFormQuickCreateCard(
    widget: PortalWidgetInstance,
    onOpenPublishedPage: (String, String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val items = widget.quickCreateItems()
    if (items.isEmpty()) return

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddCircleOutline,
                    contentDescription = null,
                    tint = sp.primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = widget.localizedTitle(tr.locale),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { entry ->
                        val accent = toneColor(entry.tone, sp.primaryColor)
                        Surface(
                            onClick = { onOpenPublishedPage(entry.applicationId, entry.pageId) },
                            shape = RoundedCornerShape(10.dp),
                            color = accent.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddCircleOutline,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun PortalMetricCardWidget(
    widget: PortalWidgetInstance,
    snapshot: PortalMetricSnapshot?,
    onOpenPublishedPage: (String, String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val accent = toneColor(widget.configString("tone"), sp.primaryColor)
    val appId = widget.configString("applicationId")
    val pageId = widget.configString("pageId")
    val isEn = tr.locale.startsWith("en", ignoreCase = true)

    SimplePointCard(
        onClick = if (appId != null && pageId != null) {
            { onOpenPublishedPage(appId, pageId) }
        } else {
            null
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Insights,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.localizedTitle(tr.locale),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                snapshot?.progressRatio?.let { ratio ->
                    val pct = (ratio * 100f).roundToInt()
                    SimplePointStatusBadge(
                        label = "$pct%",
                        tone = if (pct >= 100) SemanticStatusTone.SUCCESS
                        else if (pct >= 60) SemanticStatusTone.PRIMARY
                        else SemanticStatusTone.WARNING
                    )
                }
            }

            val snapshotError = snapshot?.errorMessage
            if (snapshot == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
            } else if (snapshotError != null) {
                Text(
                    text = snapshotError,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                Text(
                    text = snapshot.formattedValue,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                widget.localizedSubtitle(tr.locale)?.let { sub ->
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
                snapshot.progressRatio?.let { ratio ->
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = accent
                    )
                    snapshot.target?.let { tgt ->
                        Text(
                            text = if (isEn) "Target: ${tgt.toLong()} · Samples: ${snapshot.sampleCount}"
                            else "目标值：${tgt.toLong()} · 样本数：${snapshot.sampleCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = sp.onSurfaceVariantColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PortalTabContainerCard(
    widget: PortalWidgetInstance,
    portalState: PortalUiState,
    personalState: PersonalHomeUiState,
    workspaceState: WorkspaceUiState = WorkspaceUiState(),
    quickApps: List<MobileAppEntry> = workspaceState.publishedAppEntries,
    hasAiAccess: Boolean = false,
    onOpenPublishedPage: (String, String) -> Unit,
    onOpenAnalyticsDashboard: (String?) -> Unit,
    onOpenWorkflowPending: () -> Unit,
    onOpenWorkflowStarted: () -> Unit,
    onOpenWorkflowTaskId: (String) -> Unit,
    onOpenWorkflowInstanceId: (String) -> Unit,
    onOpenPersonalTodos: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenContactMemberDetail: (String) -> Unit,
    onOpenContentCenter: (ContentKind) -> Unit = {},
    onOpenContentDetail: (ContentKind, String) -> Unit = { _, _ -> },
    onOpenAiAssistant: (agentCode: String?, initialPrompt: String?) -> Unit = { _, _ -> },
    onOpenGlobalSearch: () -> Unit = {},
    onOpenRoute: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val tabs = remember(widget, tr.locale) { widget.tabItems(tr.locale) }
    if (tabs.isEmpty()) return
    var selectedIdx by remember(widget.instanceId, tabs.size) { mutableIntStateOf(0) }
    val activeTab = tabs[selectedIdx.coerceIn(0, tabs.lastIndex)]
    val virtualChild = remember(widget, activeTab) { activeTab.toVirtualWidget(widget) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Tab,
                contentDescription = null,
                tint = sp.primaryColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = widget.localizedTitle(tr.locale),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, tab ->
                FilterChip(
                    selected = idx == selectedIdx,
                    onClick = { selectedIdx = idx },
                    label = { Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
        PortalDynamicWidgetCard(
            widget = virtualChild,
            portalState = portalState,
            personalState = personalState,
            workspaceState = workspaceState,
            quickApps = quickApps,
            hasAiAccess = hasAiAccess,
            onOpenPublishedPage = onOpenPublishedPage,
            onOpenAnalyticsDashboard = onOpenAnalyticsDashboard,
            onOpenWorkflowPending = onOpenWorkflowPending,
            onOpenWorkflowStarted = onOpenWorkflowStarted,
            onOpenWorkflowTaskId = onOpenWorkflowTaskId,
            onOpenWorkflowInstanceId = onOpenWorkflowInstanceId,
            onOpenPersonalTodos = onOpenPersonalTodos,
            onOpenContacts = onOpenContacts,
            onOpenContactMemberDetail = onOpenContactMemberDetail,
            onOpenContentCenter = onOpenContentCenter,
            onOpenContentDetail = onOpenContentDetail,
            onOpenAiAssistant = onOpenAiAssistant,
            onOpenGlobalSearch = onOpenGlobalSearch,
            onOpenRoute = onOpenRoute,
            onOpenExternalUrl = onOpenExternalUrl
        )
    }
}

@Composable
fun PortalBannerCarouselCard(
    widget: PortalWidgetInstance,
    dynamicBanners: List<org.simplepoint.mobile.feature.content.PortalBannerFeedItem> = emptyList(),
    onOpenRoute: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val slides = remember(widget, tr.locale, dynamicBanners) {
        val dynamicSlides = dynamicBanners.map { b ->
            PortalBannerSlide(
                slideId = "dyn-${b.id}",
                title = b.title,
                subtitle = b.subtitle,
                badge = when (b.sourceType.uppercase()) {
                    "ANNOUNCEMENT" -> if (isEn) "Notice" else "公告"
                    else -> if (isEn) "News" else "新闻"
                },
                imageUrl = b.imageUrl,
                linkUrl = b.linkUrl.takeIf { it.isNotBlank() },
                tone = b.tone
            )
        }
        val staticSlides = widget.bannerSlides(tr.locale)
        val mode = widget.configString("sourceMode")?.uppercase() ?: "CONTENT_NEWS"
        when (mode) {
            "STATIC" -> staticSlides
            "CONTENT_MIXED" -> (dynamicSlides + staticSlides).ifEmpty { staticSlides }
            else -> dynamicSlides.ifEmpty { staticSlides }
        }
    }
    if (slides.isEmpty()) return
    var currentIdx by remember(widget.instanceId, slides.size) { mutableIntStateOf(0) }
    val slide = slides[currentIdx.coerceIn(0, slides.lastIndex)]
    val accent = toneColor(slide.tone, sp.primaryColor)

    Surface(
        onClick = {
            slide.linkUrl?.let { url ->
                if (url.startsWith("/")) onOpenRoute(url) else onOpenExternalUrl(url)
            }
        },
        enabled = slide.linkUrl != null,
        shape = sp.cardShape,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.16f),
                            accent.copy(alpha = 0.05f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Campaign,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        slide.badge?.let { badge ->
                            SimplePointStatusBadge(label = badge, tone = SemanticStatusTone.PRIMARY)
                        }
                    }
                    if (slides.size > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { currentIdx = if (currentIdx <= 0) slides.lastIndex else currentIdx - 1 },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "${currentIdx + 1}/${slides.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                            IconButton(
                                onClick = { currentIdx = (currentIdx + 1) % slides.size },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Text(
                    text = slide.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                slide.subtitle?.let { sub ->
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortalAiAssistantCard(
    widget: PortalWidgetInstance,
    onOpenAiAssistant: (agentCode: String?, initialPrompt: String?) -> Unit = { _, _ -> },
    onOpenRoute: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val agentCode = widget.configString("agentCode")
    val prompts = widget.presetPrompts()

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.localizedTitle(tr.locale).ifBlank { if (isEn) "AI Assistant" else "AI 智能助手" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor
                    )
                }
                TextButton(
                    onClick = { onOpenAiAssistant(agentCode, null) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(if (isEn) "Ask AI" else "发起对话", style = MaterialTheme.typography.labelMedium)
                }
            }
            widget.localizedSubtitle(tr.locale)?.let { sub ->
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            }
            if (prompts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    prompts.take(4).forEach { prompt ->
                        Surface(
                            onClick = { onOpenAiAssistant(agentCode, prompt) },
                            shape = RoundedCornerShape(14.dp),
                            color = sp.selectedColor.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortalScheduleAgendaCard(
    widget: PortalWidgetInstance,
    personalState: PersonalHomeUiState,
    onOpenPersonalTodos: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val limit = widget.configInt("limit", 5).coerceIn(1, 10)
    val items = personalState.overview?.todos.orEmpty()
        .filterNot { it.status.equals("DONE", ignoreCase = true) }
        .take(limit)

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.localizedTitle(tr.locale).ifBlank { if (isEn) "Schedule & Deadlines" else "日程与待办提醒" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor
                    )
                }
                TextButton(
                    onClick = onOpenPersonalTodos,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(if (isEn) "All" else "全部", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (items.isEmpty()) {
                Text(
                    text = if (isEn) "No upcoming schedule items" else "近期暂无待办日程",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                items.forEachIndexed { idx, todo ->
                    if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val lp = todo.linkPath?.takeIf { it.isNotBlank() }
                                if (lp != null) onOpenRoute(lp) else onOpenPersonalTodos()
                            }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = todo.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            todo.dueAt?.takeIf { it.isNotBlank() }?.let { due ->
                                Text(
                                    text = "${tr.duePrefix}${TemporalFormatter.formatInstant(due)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor
                                )
                            }
                        }
                        SimplePointStatusBadge(
                            label = when {
                                todo.priority >= 3 -> tr.todoPriorityUrgent
                                todo.priority == 2 -> tr.todoPriorityHigh
                                else -> tr.todoPriorityNormal
                            },
                            tone = when {
                                todo.priority >= 3 -> SemanticStatusTone.DANGER
                                todo.priority == 2 -> SemanticStatusTone.WARNING
                                else -> SemanticStatusTone.INFO
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PortalTeamDirectoryCard(
    widget: PortalWidgetInstance,
    snapshot: PortalTeamDirectorySnapshot?,
    onOpenContacts: () -> Unit,
    onOpenMember: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = null,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.localizedTitle(tr.locale).ifBlank { if (isEn) "Team Directory" else "团队通讯录" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onOpenContacts,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(tr.tabContacts, style = MaterialTheme.typography.labelMedium)
                }
            }

            val snapshotError = snapshot?.errorMessage
            if (snapshot == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (snapshotError != null) {
                Text(
                    text = snapshotError,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else if (snapshot.members.isEmpty()) {
                Text(
                    text = tr.emptyDash,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                snapshot.members.forEachIndexed { idx, member ->
                    if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMember(member.userId) }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(sp.primaryColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = member.name.take(1).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.primaryColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor
                                )
                                if (member.departmentLeader) {
                                    SimplePointStatusBadge(
                                        label = if (isEn) "Lead" else "负责人",
                                        tone = SemanticStatusTone.PRIMARY
                                    )
                                }
                            }
                            val meta = listOfNotNull(member.jobTitle, member.orgName).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PortalFeaturedDocsCard(
    widget: PortalWidgetInstance,
    onOpenRoute: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val docs = remember(widget, tr.locale) { widget.featuredDocs(tr.locale) }
    if (docs.isEmpty()) return

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = sp.primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = widget.localizedTitle(tr.locale),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }
            docs.forEachIndexed { idx, doc ->
                if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = doc.url != null) {
                            doc.url?.let { u ->
                                if (u.startsWith("/")) onOpenRoute(u) else onOpenExternalUrl(u)
                            }
                        }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        doc.summary?.let { s ->
                            Text(
                                text = s,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    doc.category?.let { cat ->
                        SimplePointStatusBadge(label = cat, tone = SemanticStatusTone.INFO)
                    }
                    if (doc.url != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

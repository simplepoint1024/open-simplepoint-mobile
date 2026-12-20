package org.simplepoint.mobile.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointMetricTile
import org.simplepoint.mobile.android.theme.SimplePointSectionHeader
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.apps.AppIconGridTile
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.design.SimplePointDesignSystem
import org.simplepoint.mobile.core.server.MobileAppReleaseMetadata
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.invoice.InvoiceMoneyFormatter
import org.simplepoint.mobile.feature.invoice.InvoiceSummaryView
import org.simplepoint.mobile.feature.personal.NotificationInboxItem
import org.simplepoint.mobile.feature.personal.PersonalHomeUiState
import org.simplepoint.mobile.feature.personal.PersonalItemView
import org.simplepoint.mobile.feature.personal.PersonalMessageView
import org.simplepoint.mobile.feature.personal.PersonalTodoCreateInput
import org.simplepoint.mobile.feature.personal.PersonalTodoView
import org.simplepoint.mobile.feature.personal.WorkflowOverviewMatter
import org.simplepoint.mobile.feature.personal.WorkflowOverviewTodo
import org.simplepoint.mobile.feature.portal.PortalUiState
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    workspaceState: WorkspaceUiState,
    personalState: PersonalHomeUiState,
    portalState: PortalUiState = PortalUiState(),
    hasAttendanceAccess: Boolean = false,
    hasInvoiceAccess: Boolean = false,
    hasContentAccess: Boolean = false,
    hasAiAccess: Boolean = false,
    invoiceSummary: InvoiceSummaryView? = null,
    pinnedAppPaths: List<String> = emptyList(),
    isNetworkOnline: Boolean = true,
    availableAppUpdate: MobileAppReleaseMetadata? = null,
    onRefresh: () -> Unit,
    onSwitchPortal: (String) -> Unit = {},
    onSavePortalMobileOverlay: (portalId: String, mobileHiddenIds: List<String>, mobileOrder: List<String>) -> Unit = { _, _, _ -> },
    onResetPortalOverlay: (String) -> Unit = {},
    onOpenGlobalSearch: () -> Unit = {},
    onOpenPublishedPage: (applicationId: String, pageId: String) -> Unit = { _, _ -> },
    onOpenAnalytics: () -> Unit,
    onOpenAnalyticsDashboard: (String?) -> Unit = { onOpenAnalytics() },
    onOpenAttendance: () -> Unit = {},
    onOpenInvoiceWallet: () -> Unit = {},
    onOpenContentCenter: (ContentKind) -> Unit = {},
    onOpenContentDetail: (ContentKind, String) -> Unit = { _, _ -> },
    onOpenAiAssistant: (agentCode: String?, initialPrompt: String?) -> Unit = { _, _ -> },
    onOpenPersonalCenter: (PersonalCenterSection, String, Boolean) -> Unit = { _, _, _ -> },
    onOpenWorkflowPending: () -> Unit = {},
    onOpenWorkflowStarted: () -> Unit = {},
    onOpenWorkflowTaskId: (String) -> Unit = {},
    onOpenWorkflowInstanceId: (String) -> Unit = {},
    onOpenContacts: () -> Unit = {},
    onOpenContactMemberDetail: (String) -> Unit = {},
    onCreateTodo: (PersonalTodoCreateInput) -> Unit = {},
    onToggleTodoComplete: (PersonalTodoView) -> Unit = {},
    onDeleteTodo: (PersonalTodoView) -> Unit = {},
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onPersonalMessageAction: (PersonalMessageView, String) -> Unit = { _, _ -> },
    onDeletePersonalMessage: (PersonalMessageView) -> Unit = {},
    onMarkAllPersonalMessagesRead: () -> Unit = {},
    onOpenNotificationRoute: (String?) -> Unit,
    onOpenUpdateUrl: (String) -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {}
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val overview = personalState.overview
    var showCreateTodoSheet by remember { mutableStateOf(false) }
    var showPortalSwitcherSheet by remember { mutableStateOf(false) }
    var showPortalCustomizeSheet by remember { mutableStateOf(false) }
    var pendingDeleteTodo by remember { mutableStateOf<PersonalTodoView?>(null) }
    var activeNotificationDetail by remember { mutableStateOf<NotificationDetailTarget?>(null) }

    val activePortalBundle = portalState.bundle
    val orderedPortalWidgets = remember(portalState.bundle) { portalState.orderedMobileWidgets() }
    val portalHasCustomContent = remember(orderedPortalWidgets) {
        orderedPortalWidgets.any { it.widgetType in PORTAL_DYNAMIC_WIDGET_TYPES || it.widgetType == "attendance.quick-punch" }
    }
    val portalRenderedAttendance = remember(orderedPortalWidgets) {
        orderedPortalWidgets.any { it.widgetType == "attendance.quick-punch" }
    }
    val portalRenderedQuickApps = remember(orderedPortalWidgets) {
        orderedPortalWidgets.any { it.widgetType == "platform.quick-apps" }
    }
    val portalRenderedContent = remember(orderedPortalWidgets) {
        orderedPortalWidgets.any {
            it.widgetType == "content.announcements" ||
                it.widgetType == "content.policies" ||
                it.widgetType == "content.news-feed"
        }
    }
    val showOverviewSection = activePortalBundle == null ||
        orderedPortalWidgets.any { it.widgetType == "personal.overview" } ||
        activePortalBundle.baseDocument.widgets.none { it.widgetType == "personal.overview" }
    val showAttendanceSection = hasAttendanceAccess && !portalRenderedAttendance && (activePortalBundle == null ||
        activePortalBundle.baseDocument.widgets.none { it.widgetType == "attendance.quick-punch" })
    val showNotificationsSection = activePortalBundle == null ||
        orderedPortalWidgets.any { it.widgetType == "personal.notifications" } ||
        activePortalBundle.baseDocument.widgets.none { it.widgetType == "personal.notifications" }

    val pinnedApps = remember(workspaceState.publishedAppEntries, pinnedAppPaths) {
        if (pinnedAppPaths.isEmpty()) emptyList()
        else {
            val byPath = workspaceState.publishedAppEntries.associateBy { it.path }
            pinnedAppPaths.mapNotNull { byPath[it] }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(sp.workspaceColor)
    ) {
        PullToRefreshBox(
            isRefreshing = personalState.loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (personalState.loading || personalState.todoActionBusy || portalState.loading || portalState.switching || portalState.savingOverlay) {
                    item {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = sp.primaryColor
                        )
                    }
                }

                // Offline / Read-Only Cache Banner
            if (!isNetworkOnline || personalState.fromOfflineCache) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.cardShape,
                        color = Color(0xFFFFF7E6),
                        border = BorderStroke(1.dp, Color(0xFFFFD591))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = Color(0xFFD46B08),
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr.offlineBannerTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF873800)
                                )
                                Text(
                                    text = tr.offlineBannerSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFAD4E00)
                                )
                            }
                            if (personalState.fromOfflineCache) {
                                SimplePointStatusBadge(
                                    label = tr.offlineCachedBadge,
                                    tone = SemanticStatusTone.WARNING
                                )
                            }
                        }
                    }
                }
            }

            // In-App Release Update Banner (when self-hosted server advertises a newer version)
            availableAppUpdate?.let { release ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = sp.cardShape,
                        color = sp.selectedColor.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                tint = sp.primaryColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${tr.appUpdateTitlePrefix}${release.latestVersion}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    if (release.forceUpdate) {
                                        SimplePointStatusBadge(
                                            label = tr.appUpdateForceBadge,
                                            tone = SemanticStatusTone.DANGER
                                        )
                                    }
                                }
                                release.releaseNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                                    Text(
                                        text = notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!release.forceUpdate) {
                                TextButton(onClick = onDismissUpdateBanner) {
                                    Text(tr.appUpdateDismissAction, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            release.androidDownloadUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                Button(
                                    onClick = { onOpenUpdateUrl(url) },
                                    shape = sp.buttonShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(tr.appUpdateDownloadAction, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Global Cross-Module Search Entry Pill
            item {
                Surface(
                    onClick = onOpenGlobalSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = RoundedCornerShape(21.dp),
                    color = sp.surfaceColor,
                    border = BorderStroke(1.dp, sp.outlineVariantColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = sp.onSurfaceVariantColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr.globalSearchPlaceholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            personalState.errorMessage?.takeIf { it.isNotBlank() && isNetworkOnline }?.let { err ->
                item { SimplePointErrorBanner(message = err) }
            }

            // Dynamic Enterprise Portal Declarative Blocks (Portal V1 + V2 + 4-Space standardized widgets in portal order)
            if (portalHasCustomContent) {
                val quickAppsList = if (pinnedApps.isNotEmpty()) {
                    (pinnedApps + workspaceState.publishedAppEntries).distinctBy { it.path }
                } else {
                    workspaceState.publishedAppEntries
                }
                items(
                    items = orderedPortalWidgets.filter {
                        it.widgetType in PORTAL_DYNAMIC_WIDGET_TYPES ||
                            (it.widgetType == "attendance.quick-punch" && hasAttendanceAccess)
                    },
                    key = { "portal-widget-${it.instanceId}" }
                ) { widget ->
                    if (widget.widgetType == "attendance.quick-punch") {
                        SimplePointCard(onClick = onOpenAttendance) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.MyLocation,
                                        contentDescription = null,
                                        tint = sp.primaryColor,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column {
                                        Text(
                                            text = widget.localizedTitle(tr.locale).ifBlank { tr.attendanceEntryTitle },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = sp.onSurfaceColor
                                        )
                                        Text(
                                            text = widget.localizedSubtitle(tr.locale) ?: tr.attendanceEntrySubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceVariantColor
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor
                                )
                            }
                        }
                    } else {
                        PortalDynamicWidgetCard(
                            widget = widget,
                            portalState = portalState,
                            personalState = personalState,
                            workspaceState = workspaceState,
                            quickApps = quickAppsList,
                            hasAiAccess = hasAiAccess,
                            onOpenPublishedPage = onOpenPublishedPage,
                            onOpenAnalyticsDashboard = onOpenAnalyticsDashboard,
                            onOpenWorkflowPending = onOpenWorkflowPending,
                            onOpenWorkflowStarted = onOpenWorkflowStarted,
                            onOpenWorkflowTaskId = onOpenWorkflowTaskId,
                            onOpenWorkflowInstanceId = onOpenWorkflowInstanceId,
                            onOpenPersonalTodos = { onOpenPersonalCenter(PersonalCenterSection.TODOS, "ACTIVE", false) },
                            onOpenContacts = onOpenContacts,
                            onOpenContactMemberDetail = onOpenContactMemberDetail,
                            onOpenContentCenter = onOpenContentCenter,
                            onOpenContentDetail = onOpenContentDetail,
                            onOpenAiAssistant = onOpenAiAssistant,
                            onOpenGlobalSearch = onOpenGlobalSearch,
                            onOpenRoute = { path -> onOpenNotificationRoute(path) },
                            onOpenExternalUrl = { url -> onOpenUpdateUrl(url) }
                        )
                    }
                }
            }

            // Enterprise Content Center shortcut when not already rendered by active portal
            if (hasContentAccess && !portalRenderedContent) {
                item(key = "home-content-center-entry") {
                    val isEn = tr.locale.startsWith("en", ignoreCase = true)
                    SimplePointCard(onClick = { onOpenContentCenter(ContentKind.ANNOUNCEMENT) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Campaign,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Text(
                                        text = if (isEn) "Enterprise Content Center" else "企业内容中心",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    Text(
                                        text = if (isEn) "Announcements, policies & company news" else "通知公告 · 规章制度 · 新闻动态",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // Greeting & Overview KPI Grid (Every tile navigates to its full list!)
            val wfOverview = personalState.workflowOverview
            val totalActiveMatters = (wfOverview?.activeMatters ?: 0L) + (overview?.activeItems ?: 0L)
            val totalPendingTodos = (wfOverview?.pendingTodos ?: 0L) + (overview?.pendingTodos ?: 0L)
            if (showOverviewSection) {
            item {
                SimplePointSectionHeader(
                    title = tr.homeOverviewTitle,
                    trailing = {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh, tint = sp.onSurfaceVariantColor)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SimplePointMetricTile(
                        label = tr.kpiActiveItems,
                        value = totalActiveMatters.toString(),
                        tone = SemanticStatusTone.PRIMARY,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = { onOpenPersonalCenter(PersonalCenterSection.ITEMS, "ACTIVE", false) }
                    )
                    SimplePointMetricTile(
                        label = tr.kpiOverdueItems,
                        value = (overview?.overdueItems ?: 0L).toString(),
                        tone = if ((overview?.overdueItems ?: 0L) > 0L) SemanticStatusTone.DANGER else SemanticStatusTone.DEFAULT,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = { onOpenPersonalCenter(PersonalCenterSection.ITEMS, "OVERDUE", false) }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SimplePointMetricTile(
                        label = tr.kpiPendingTodos,
                        value = totalPendingTodos.toString(),
                        tone = SemanticStatusTone.WARNING,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            if ((wfOverview?.pendingTodos ?: 0L) > 0L && (overview?.pendingTodos ?: 0L) == 0L) {
                                onOpenWorkflowPending()
                            } else {
                                onOpenPersonalCenter(PersonalCenterSection.TODOS, "ACTIVE", false)
                            }
                        }
                    )
                    SimplePointMetricTile(
                        label = tr.kpiUnreadNotifications,
                        value = personalState.totalUnreadCount.toString(),
                        tone = if (personalState.totalUnreadCount > 0L) SemanticStatusTone.INFO else SemanticStatusTone.DEFAULT,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = {
                            onOpenPersonalCenter(
                                PersonalCenterSection.MESSAGES,
                                "ACTIVE",
                                personalState.totalUnreadCount > 0L
                            )
                        }
                    )
                }
            }
            }

            // Pinned Favorite Business Apps Quick Grid (workspace-scoped)
            if (pinnedApps.isNotEmpty() && !portalRenderedQuickApps) {
                item { SimplePointSectionHeader(title = tr.pinnedAppsTitle) }
                item {
                    SimplePointCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            pinnedApps.chunked(4).forEach { rowApps ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowApps.forEach { entry ->
                                        AppIconGridTile(
                                            entry = entry,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            onClick = {
                                                val appPair = entry.parseAppAndPageIds()
                                                if (appPair != null) {
                                                    onOpenPublishedPage(appPair.first, appPair.second)
                                                } else {
                                                    onOpenNotificationRoute(entry.path)
                                                }
                                            }
                                        )
                                    }
                                    repeat(4 - rowApps.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Authorized Attendance Check-In Entry
            if (showAttendanceSection) {
                item {
                    SimplePointCard(onClick = onOpenAttendance) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Text(
                                        text = tr.attendanceEntryTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    Text(
                                        text = tr.attendanceEntrySubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // Authorized Invoice Wallet Quick Entry (when server capability `invoice` is enabled)
            if (hasInvoiceAccess) {
                item(key = "home-invoice-wallet-entry") {
                    SimplePointCard(onClick = onOpenInvoiceWallet) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = tr.invoiceEntryTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = sp.onSurfaceColor
                                        )
                                        invoiceSummary?.takeIf { it.availableCount > 0L }?.let { sum ->
                                            SimplePointStatusBadge(
                                                label = "${sum.availableCount} 张 · ${InvoiceMoneyFormatter.formatCurrency(sum.ownAvailableGross)}",
                                                tone = SemanticStatusTone.SUCCESS
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr.invoiceEntrySubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // Authorized Cross-App Analytics Entry
            if (workspaceState.hasAnalyticsAccess) {
                item {
                    SimplePointCard(onClick = onOpenAnalytics) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BarChart,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column {
                                    Text(
                                        text = tr.analyticsEntryTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor
                                    )
                                    Text(
                                        text = tr.analyticsEntrySubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // Workflow Pending Approvals preview (matches PC PersonalOverview.tsx)
            val wfPendingTodos = wfOverview?.todos.orEmpty()
            if (wfOverview?.canViewTodos == true && wfPendingTodos.isNotEmpty()) {
                item {
                    SimplePointSectionHeader(
                        title = if (tr.locale.startsWith("en")) "Pending Approvals" else if (tr.locale.startsWith("ja")) "承認待ち" else "待办审批",
                        trailing = {
                            TextButton(onClick = onOpenWorkflowPending) {
                                Text(if (tr.locale.startsWith("en")) "View All" else if (tr.locale.startsWith("ja")) "すべて表示" else "查看全部")
                            }
                        }
                    )
                }
                items(wfPendingTodos.take(5), key = { "home-wf-todo-${it.id}" }) { todo: WorkflowOverviewTodo ->
                    SimplePointCard(
                        onClick = {
                            val tid = todo.taskId?.takeIf { it.isNotBlank() }
                            if (tid != null) onOpenWorkflowTaskId(tid)
                            else if (todo.processInstanceId.isNotBlank()) onOpenWorkflowInstanceId(todo.processInstanceId)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = todo.title.ifBlank { todo.taskName ?: todo.definitionName ?: todo.id },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            SimplePointStatusBadge(
                                label = if (todo.claimable) tr.workflowBadgeClaimable else tr.workflowBadgePending,
                                tone = if (todo.claimable) SemanticStatusTone.WARNING else SemanticStatusTone.PRIMARY
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        val sub = listOfNotNull(todo.definitionName, todo.taskName, todo.starterName).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Active Workflow Matters & Personal Items preview (clickable to detail & full list)
            val wfActiveMatters = wfOverview?.matters.orEmpty()
            val personalItems = overview?.items.orEmpty()
            if (wfActiveMatters.isNotEmpty() || personalItems.isNotEmpty()) {
                item {
                    SimplePointSectionHeader(
                        title = if (tr.locale.startsWith("en")) "My Matters" else if (tr.locale.startsWith("ja")) "マイ案件" else "我的事项",
                        trailing = {
                            TextButton(onClick = { onOpenPersonalCenter(PersonalCenterSection.ITEMS, "ACTIVE", false) }) {
                                Text(if (tr.locale.startsWith("en")) "View All" else if (tr.locale.startsWith("ja")) "すべて表示" else "查看全部")
                            }
                        }
                    )
                }
                items(wfActiveMatters.take(4), key = { "home-wf-matter-${it.id}" }) { matter: WorkflowOverviewMatter ->
                    SimplePointCard(onClick = { onOpenWorkflowInstanceId(matter.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = matter.title.ifBlank { matter.definitionName ?: matter.id },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            SimplePointStatusBadge(
                                label = tr.workflowStatusLabel(matter.status),
                                tone = SimplePointDesignSystem.statusTone(matter.status)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = sp.onSurfaceVariantColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        val sub = listOfNotNull(matter.definitionName, TemporalFormatter.formatInstant(matter.startedAt).takeIf { it.isNotBlank() }).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                items(personalItems.take(4), key = { "home-item-${it.id}" }) { pItem: PersonalItemView ->
                    PersonalItemCard(
                        item = pItem,
                        onClick = { onOpenPersonalCenter(PersonalCenterSection.ITEMS, "ACTIVE", false) }
                    )
                }
            }

            // Personal Todos (Full Create / Complete / Reopen / Delete for MANUAL todos)
            val todos = overview?.todos.orEmpty()
            item {
                SimplePointSectionHeader(
                    title = tr.recentTodosTitle,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onOpenPersonalCenter(PersonalCenterSection.TODOS, "ACTIVE", false) }) {
                                Text(if (tr.locale.startsWith("en")) "All" else "全部")
                            }
                            TextButton(
                                onClick = { showCreateTodoSheet = true },
                                enabled = isNetworkOnline
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr.todoNewAction)
                            }
                        }
                    }
                )
            }
            if (todos.isEmpty()) {
                item {
                    SimplePointCard {
                        Text(
                            text = tr.todoEmptyTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor
                        )
                    }
                }
            } else {
                items(todos.take(8), key = { "todo-${it.id}" }) { todo: PersonalTodoView ->
                    val isManual = todo.source.equals("MANUAL", ignoreCase = true)
                    val isDone = todo.status.equals("DONE", ignoreCase = true)
                    SimplePointCard(
                        onClick = {
                            if (!isManual && !todo.linkPath.isNullOrBlank()) {
                                onOpenNotificationRoute(todo.linkPath)
                            } else if (isManual && isNetworkOnline) {
                                onToggleTodoComplete(todo)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isManual) {
                                Checkbox(
                                    checked = isDone,
                                    enabled = isNetworkOnline && !personalState.todoActionBusy,
                                    onCheckedChange = { onToggleTodoComplete(todo) },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = todo.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (isDone) sp.onSurfaceVariantColor else sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                todo.content?.takeIf { it.isNotBlank() }?.let { body ->
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            SimplePointStatusBadge(
                                label = tr.workflowStatusLabel(todo.status),
                                tone = SimplePointDesignSystem.statusTone(todo.status)
                            )
                            if (isManual) {
                                IconButton(
                                    onClick = { pendingDeleteTodo = todo },
                                    enabled = isNetworkOnline && !personalState.todoActionBusy,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = tr.delete,
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        val due = TemporalFormatter.formatInstant(todo.dueAt)
                        if (due.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${tr.duePrefix}$due",
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }

            // Notification & Business Messages Inbox
            val recentMessages = personalState.overview?.messages.orEmpty()
                .ifEmpty { personalState.personalMessages }
                .take(5)
            val recentSystem = personalState.notifications.take(5)
            item {
                SimplePointSectionHeader(
                    title = tr.notificationsTitle,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onOpenPersonalCenter(PersonalCenterSection.MESSAGES, "ACTIVE", false) }) {
                                Text(if (tr.locale.startsWith("en")) "View All" else "查看全部")
                            }
                            if (personalState.totalUnreadCount > 0L) {
                                TextButton(
                                    onClick = {
                                        if (personalState.unreadNotifications > 0L) onMarkAllRead()
                                        if (personalState.unreadPersonalMessages > 0L) onMarkAllPersonalMessagesRead()
                                    }
                                ) {
                                    Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text(tr.markAllRead)
                                }
                            }
                        }
                    }
                )
            }

            if (recentMessages.isEmpty() && recentSystem.isEmpty()) {
                item {
                    SimplePointEmptyState(
                        title = tr.notificationsEmptyTitle,
                        subtitle = tr.notificationsEmptySubtitle,
                        icon = Icons.Outlined.NotificationsNone
                    )
                }
            } else {
                items(recentMessages, key = { "pmsg-${it.id}" }) { msg: PersonalMessageView ->
                    SimplePointCard(
                        onClick = {
                            if (msg.isUnread && isNetworkOnline) {
                                onPersonalMessageAction(msg, "READ")
                                activeNotificationDetail = NotificationDetailTarget.BusinessMessage(
                                    msg.copy(readAt = msg.readAt ?: "read")
                                )
                            } else {
                                activeNotificationDetail = NotificationDetailTarget.BusinessMessage(msg)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = msg.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (msg.isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (msg.isUnread) {
                                SimplePointStatusBadge(label = tr.unreadBadge, tone = SemanticStatusTone.PRIMARY)
                            }
                        }
                        msg.content?.takeIf { it.isNotBlank() }?.let { body ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SimplePointStatusBadge(
                                    label = localizedMessageSourceLabel(msg.source, tr.locale),
                                    tone = SemanticStatusTone.PRIMARY
                                )
                                if (msg.priority >= 2) {
                                    SimplePointStatusBadge(
                                        label = localizedNotificationPriorityLabel(msg.priority.toString(), tr.locale),
                                        tone = notificationPriorityTone(msg.priority.toString())
                                    )
                                }
                            }
                            Text(
                                text = TemporalFormatter.formatInstant(msg.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
                items(recentSystem, key = { "notif-${it.id}" }) { item: NotificationInboxItem ->
                    SimplePointCard(
                        onClick = {
                            if (!item.read && isNetworkOnline) {
                                onMarkNotificationRead(item.id)
                                activeNotificationDetail = NotificationDetailTarget.System(item.copy(read = true))
                            } else {
                                activeNotificationDetail = NotificationDetailTarget.System(item)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (item.read) FontWeight.Normal else FontWeight.SemiBold,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (!item.read) {
                                SimplePointStatusBadge(label = tr.unreadBadge, tone = SemanticStatusTone.PRIMARY)
                            }
                        }
                        item.content?.takeIf { it.isNotBlank() }?.let { body ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SimplePointStatusBadge(
                                    label = localizedNotificationCategoryLabel(item.category, tr.locale),
                                    tone = notificationCategoryTone(item.category)
                                )
                                if (item.priority.equals("HIGH", true) || item.priority.equals("URGENT", true)) {
                                    SimplePointStatusBadge(
                                        label = localizedNotificationPriorityLabel(item.priority, tr.locale),
                                        tone = notificationPriorityTone(item.priority)
                                    )
                                }
                            }
                            Text(
                                text = TemporalFormatter.formatInstant(item.publishAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor
                            )
                        }
                    }
                }
            }
        }
        }

        // Bottom-right collapsible Floating Action Dock for portal switching & personal layout customization
        activePortalBundle?.let { bundle ->
            PortalFloatingActionDock(
                bundle = bundle,
                hasMobileOverrides = portalState.hasMobileOverrides(),
                busy = portalState.switching || portalState.savingOverlay,
                onOpenSwitcher = { showPortalSwitcherSheet = true },
                onOpenCustomize = { showPortalCustomizeSheet = true },
                onResetOverlay = { onResetPortalOverlay(bundle.activePortal.id) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
            )
        }
    }

    // Mobile Enterprise Portal Switcher BottomSheet
    if (showPortalSwitcherSheet && activePortalBundle != null) {
        PortalSwitcherBottomSheet(
            bundle = activePortalBundle,
            switching = portalState.switching || portalState.savingOverlay,
            onSelectPortal = onSwitchPortal,
            onDismiss = { showPortalSwitcherSheet = false }
        )
    }

    // Mobile Enterprise Portal Personal Customization Sheet (non-locked widgets only)
    if (showPortalCustomizeSheet && activePortalBundle != null) {
        PortalMobileCustomizeSheet(
            portalId = activePortalBundle.activePortal.id,
            widgets = portalState.customizableMobileWidgets(),
            hiddenIds = activePortalBundle.personalOverlay?.mobileHiddenInstanceIds.orEmpty().toSet(),
            saving = portalState.savingOverlay,
            canReset = activePortalBundle.effectiveCanReset,
            onDismiss = { showPortalCustomizeSheet = false },
            onSave = onSavePortalMobileOverlay,
            onReset = onResetPortalOverlay
        )
    }

    // Create Personal Todo ModalBottomSheet
    if (showCreateTodoSheet) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var priority by remember { mutableIntStateOf(1) }

        ModalBottomSheet(
            onDismissRequest = { showCreateTodoSheet = false },
            containerColor = sp.surfaceColor,
            shape = sp.modalShape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = tr.todoCreateTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr.todoTitleLabel) },
                    singleLine = true,
                    shape = sp.inputShape
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr.todoContentLabel) },
                    minLines = 2,
                    maxLines = 4,
                    shape = sp.inputShape
                )
                Text(
                    text = tr.todoPriorityLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = sp.onSurfaceVariantColor
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to tr.todoPriorityLow,
                        1 to tr.todoPriorityNormal,
                        2 to tr.todoPriorityHigh,
                        3 to tr.todoPriorityUrgent
                    ).forEach { (level, label) ->
                        FilterChip(
                            selected = priority == level,
                            onClick = { priority = level },
                            label = { Text(label) }
                        )
                    }
                }
                Button(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isNotEmpty()) {
                            onCreateTodo(
                                PersonalTodoCreateInput(
                                    title = clean,
                                    content = content.trim().takeIf { it.isNotEmpty() },
                                    priority = priority
                                )
                            )
                            showCreateTodoSheet = false
                        }
                    },
                    enabled = title.isNotBlank(),
                    shape = sp.buttonShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr.todoCreateSubmit)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Delete Personal Todo Confirmation
    pendingDeleteTodo?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTodo = null },
            shape = sp.modalShape,
            title = { Text(tr.todoDeleteConfirmTitle) },
            text = {
                Text(
                    text = "${tr.todoDeleteConfirmBody}\n${target.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val item = target
                        pendingDeleteTodo = null
                        onDeleteTodo(item)
                    },
                    shape = sp.buttonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(sp.colors.error))
                ) {
                    Text(tr.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTodo = null }) { Text(tr.cancel) }
            }
        )
    }

    // Full Notification / Business Message Detail Bottom Sheet
    activeNotificationDetail?.let { detailTarget ->
        NotificationDetailBottomSheet(
            target = detailTarget,
            actionBusy = personalState.notificationActionBusy,
            isNetworkOnline = isNetworkOnline,
            onDismiss = { activeNotificationDetail = null },
            onMarkSystemRead = onMarkNotificationRead,
            onPersonalMessageAction = onPersonalMessageAction,
            onDeletePersonalMessage = onDeletePersonalMessage,
            onOpenNotificationLink = { link -> onOpenNotificationRoute(link) }
        )
    }
}

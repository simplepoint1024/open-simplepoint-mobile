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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointMetricTile
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.android.ui.apps.AppIconGridTile
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.ai.AiAgentItem
import org.simplepoint.mobile.feature.content.ContentKind
import org.simplepoint.mobile.feature.personal.PersonalHomeUiState
import org.simplepoint.mobile.feature.portal.PortalContentFeedSnapshot
import org.simplepoint.mobile.feature.portal.PortalInfraSnapshot
import org.simplepoint.mobile.feature.portal.PortalWidgetInstance
import org.simplepoint.mobile.feature.workspace.MobileAppEntry
import org.simplepoint.mobile.feature.workspace.WorkspaceUiState

@Composable
fun PortalWelcomeCard(
    widget: PortalWidgetInstance,
    workspaceState: WorkspaceUiState,
    personalState: PersonalHomeUiState,
    hasAiAccess: Boolean,
    onOpenAiAssistant: (agentCode: String?, initialPrompt: String?) -> Unit,
    onOpenGlobalSearch: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val userName = workspaceState.user?.displayName?.takeIf { it.isNotBlank() }
        ?: (if (isEn) "Welcome" else "欢迎回来")
    val tenantName = workspaceState.activeTenant?.let { tr.tenantDisplayName(it) }.orEmpty()
    val roleName = workspaceState.activeRole?.displayName.orEmpty()
    val customTitle = widget.localizedTitle(tr.locale).takeIf { it.isNotBlank() }
    val customSubtitle = widget.localizedSubtitle(tr.locale)
    val pendingCount = (personalState.workflowOverview?.pendingTodos ?: 0L) +
        (personalState.overview?.pendingTodos ?: 0L)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = sp.cardShape,
        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.22f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            sp.primaryColor.copy(alpha = 0.14f),
                            sp.surfaceColor
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = customTitle ?: (if (isEn) "Hello, $userName" else "你好，$userName"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = customSubtitle ?: listOfNotNull(
                            tenantName.takeIf { it.isNotBlank() },
                            roleName.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceVariantColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (hasAiAccess) {
                        Surface(
                            onClick = { onOpenAiAssistant(null, null) },
                            shape = RoundedCornerShape(16.dp),
                            color = sp.primaryColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isEn) "AI Copilot" else "AI 助手",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.primaryColor
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SimplePointStatusBadge(
                        label = if (isEn) "$pendingCount Pending" else "$pendingCount 待办",
                        tone = if (pendingCount > 0L) SemanticStatusTone.WARNING else SemanticStatusTone.SUCCESS
                    )
                    SimplePointStatusBadge(
                        label = if (isEn) "${personalState.totalUnreadCount} Unread" else "${personalState.totalUnreadCount} 未读",
                        tone = if (personalState.totalUnreadCount > 0L) SemanticStatusTone.INFO else SemanticStatusTone.DEFAULT
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onOpenGlobalSearch,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text(if (isEn) "Quick Search" else "全局搜索", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun PortalQuickAppsCard(
    widget: PortalWidgetInstance,
    apps: List<MobileAppEntry>,
    onOpenPublishedPage: (String, String) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val limit = widget.configInt("maxItems", 8).coerceIn(4, 12)
    val shown = apps.take(limit)
    if (shown.isEmpty()) return

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Apps, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(18.dp))
                Text(
                    text = widget.localizedTitle(tr.locale).ifBlank { if (isEn) "Quick Apps" else "常用应用" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }
            shown.chunked(4).forEach { rowApps ->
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
                                val pair = entry.parseAppAndPageIds()
                                if (pair != null) {
                                    onOpenPublishedPage(pair.first, pair.second)
                                } else {
                                    onOpenRoute(entry.path)
                                }
                            }
                        )
                    }
                    repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun PortalLocalContextCard(
    widget: PortalWidgetInstance,
    workspaceState: WorkspaceUiState,
    personalState: PersonalHomeUiState
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val scopeLabel = workspaceState.activeTenant?.tenantType?.let { tr.tenantTypeLabel(it) }
        ?: workspaceState.workspaceContext?.scopeType?.name.orEmpty()
    val tenantName = workspaceState.activeTenant?.let { tr.tenantDisplayName(it) }.orEmpty()

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = sp.primaryColor,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = widget.localizedTitle(tr.locale).ifBlank { if (isEn) "Workspace Context" else "当前工作空间" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                Text(
                    text = listOfNotNull(
                        tenantName.takeIf { it.isNotBlank() },
                        workspaceState.activeRole?.displayName?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ").ifBlank { scopeLabel },
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (scopeLabel.isNotBlank()) {
                SimplePointStatusBadge(label = scopeLabel, tone = SemanticStatusTone.PRIMARY)
            }
        }
    }
}

@Composable
fun PortalContentFeedCard(
    widget: PortalWidgetInstance,
    kind: ContentKind,
    snapshot: PortalContentFeedSnapshot?,
    onOpenContentCenter: (ContentKind) -> Unit,
    onOpenContentDetail: (ContentKind, String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val icon = when (kind) {
        ContentKind.ANNOUNCEMENT -> Icons.Outlined.Campaign
        ContentKind.POLICY -> Icons.AutoMirrored.Outlined.MenuBook
        ContentKind.NEWS -> Icons.Outlined.Newspaper
    }
    val fallbackTitle = when (kind) {
        ContentKind.ANNOUNCEMENT -> if (isEn) "Company Announcements" else "企业通知公告"
        ContentKind.POLICY -> if (isEn) "Policies & Regulations" else "规章制度速查"
        ContentKind.NEWS -> if (isEn) "Company News" else "企业新闻动态"
    }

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
                    Icon(icon, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = widget.localizedTitle(tr.locale).ifBlank { fallbackTitle },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { onOpenContentCenter(kind) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(if (isEn) "More" else "更多", style = MaterialTheme.typography.labelMedium)
                }
            }

            val feedErr = snapshot?.errorMessage
            if (snapshot == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (feedErr != null) {
                Text(
                    text = feedErr,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else if (snapshot.items.isEmpty()) {
                Text(
                    text = if (isEn) "No published items yet" else "暂无已发布内容",
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                snapshot.items.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenContentDetail(kind, item.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (item.priority.equals("URGENT", ignoreCase = true)) {
                                    SimplePointStatusBadge(label = if (isEn) "Urgent" else "急", tone = SemanticStatusTone.DANGER)
                                } else if (item.pinnedOrHeadline) {
                                    SimplePointStatusBadge(label = if (isEn) "Top" else "置顶", tone = SemanticStatusTone.PRIMARY)
                                }
                                item.versionLabel?.takeIf { it.isNotBlank() }?.let { ver ->
                                    SimplePointStatusBadge(label = ver, tone = SemanticStatusTone.INFO)
                                }
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val subMeta = listOfNotNull(
                                item.departmentName?.takeIf { it.isNotBlank() } ?: item.publisherName?.takeIf { it.isNotBlank() },
                                item.publishTime?.takeIf { it.isNotBlank() }?.let { TemporalFormatter.formatInstant(it) }
                            ).joinToString(" · ")
                            if (subMeta.isNotBlank()) {
                                Text(
                                    text = subMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (item.requireAck && !item.acknowledged) {
                            SimplePointStatusBadge(
                                label = if (isEn) "Ack" else "待签收",
                                tone = SemanticStatusTone.WARNING
                            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortalAgentChatCard(
    widget: PortalWidgetInstance,
    agents: List<AiAgentItem>,
    onOpenAiAssistant: (agentCode: String?, initialPrompt: String?) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val agentCode = widget.configString("agentCode")
    val matchedAgent = agentCode?.let { code ->
        agents.firstOrNull { it.code.equals(code, ignoreCase = true) }
    } ?: agents.firstOrNull { it.publishToGlobalCopilot } ?: agents.firstOrNull()
    val prompts = widget.presetPrompts().ifEmpty {
        if (isEn) {
            listOf("Search company policies", "List my available apps")
        } else {
            listOf("检索最新差旅与费用报销制度", "列出我可访问的业务应用与表单")
        }
    }
    val placeholder = widget.configString("placeholder")
        ?: (if (isEn) "Ask the enterprise AI agent..." else "直接向企业 AI 智能体提问，查制度、查数据、办业务...")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = sp.cardShape,
        color = sp.surfaceColor,
        border = BorderStroke(1.dp, sp.primaryColor.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(20.dp))
                    Column {
                        Text(
                            text = widget.localizedTitle(tr.locale).ifBlank { matchedAgent?.name ?: (if (isEn) "AI Agent" else "AI 智能体助手") },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.onSurfaceColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        (widget.localizedSubtitle(tr.locale) ?: matchedAgent?.summaryText)?.takeIf { it.isNotBlank() }?.let { sub ->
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
                TextButton(
                    onClick = { onOpenAiAssistant(matchedAgent?.code ?: agentCode, null) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(if (isEn) "Open" else "进入对话", style = MaterialTheme.typography.labelMedium)
                }
            }

            // Quick interactive prompt trigger pill
            Surface(
                onClick = { onOpenAiAssistant(matchedAgent?.code ?: agentCode, null) },
                shape = RoundedCornerShape(12.dp),
                color = sp.surfaceContainerColor,
                border = BorderStroke(1.dp, sp.outlineVariantColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            if (prompts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    prompts.take(4).forEach { prompt ->
                        Surface(
                            onClick = { onOpenAiAssistant(matchedAgent?.code ?: agentCode, prompt) },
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
fun PortalInfraMonitorCard(
    widget: PortalWidgetInstance,
    snapshot: PortalInfraSnapshot?,
    errorMessage: String?
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isEn = tr.locale.startsWith("en", ignoreCase = true)
    val icon = when (widget.widgetType) {
        "infra.service-health" -> Icons.Outlined.Dns
        "infra.mq-overview" -> Icons.Outlined.CloudQueue
        "infra.service-routes" -> Icons.Outlined.Hub
        "infra.config-changes" -> Icons.Outlined.Tune
        else -> Icons.Outlined.Security
    }

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = sp.primaryColor, modifier = Modifier.size(18.dp))
                Text(
                    text = widget.localizedTitle(tr.locale).ifBlank { widget.widgetType },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }

            if (snapshot == null && errorMessage == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else if (snapshot == null) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                when (widget.widgetType) {
                    "infra.service-health" -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SimplePointMetricTile(
                                label = if (isEn) "Healthy Services" else "健康服务",
                                value = "${snapshot.healthyServices}/${snapshot.totalServices}",
                                tone = if (snapshot.healthyServices == snapshot.totalServices) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING,
                                modifier = Modifier.weight(1f)
                            )
                            SimplePointMetricTile(
                                label = if (isEn) "Instances" else "健康实例",
                                value = "${snapshot.healthyInstances}/${snapshot.totalInstances}",
                                tone = SemanticStatusTone.INFO,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        snapshot.services.take(widget.configInt("maxItems", 4)).forEach { svc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(svc.serviceId, style = MaterialTheme.typography.bodySmall, color = sp.onSurfaceColor)
                                SimplePointStatusBadge(
                                    label = "${svc.healthStatus} (${svc.healthyInstances}/${svc.totalInstances})",
                                    tone = if (svc.healthStatus.equals("UP", true)) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING
                                )
                            }
                        }
                    }
                    "infra.mq-overview" -> {
                        val broker = snapshot.brokerOverview
                        val ledger = snapshot.eventLedger
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SimplePointMetricTile(
                                label = if (isEn) "MQ Status" else "消息队列",
                                value = broker?.status ?: "UNKNOWN",
                                tone = if (broker?.status.equals("UP", true)) SemanticStatusTone.SUCCESS else SemanticStatusTone.WARNING,
                                modifier = Modifier.weight(1f)
                            )
                            SimplePointMetricTile(
                                label = if (isEn) "Dead Events" else "死信事件",
                                value = ((ledger?.outboxDead ?: 0L) + (ledger?.inboxDead ?: 0L)).toString(),
                                tone = if (((ledger?.outboxDead ?: 0L) + (ledger?.inboxDead ?: 0L)) > 0L) SemanticStatusTone.DANGER else SemanticStatusTone.SUCCESS,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    "infra.service-routes" -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SimplePointMetricTile(
                                label = "RPC / HTTP",
                                value = "${snapshot.rpcRouteCount} / ${snapshot.httpRouteCount}",
                                tone = SemanticStatusTone.PRIMARY,
                                modifier = Modifier.weight(1f)
                            )
                            SimplePointMetricTile(
                                label = if (isEn) "Gateway" else "网关路由",
                                value = snapshot.gatewayRouteCount.toString(),
                                tone = SemanticStatusTone.INFO,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    "infra.config-changes" -> {
                        Text(
                            text = if (isEn) "${snapshot.recentConfigChangeCount} recent config changes" else "近期配置变更 ${snapshot.recentConfigChangeCount} 次",
                            style = MaterialTheme.typography.bodySmall,
                            color = sp.onSurfaceVariantColor
                        )
                        snapshot.recentConfigChanges.take(widget.configInt("maxItems", 4)).forEach { rev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${rev.groupName}/${rev.dataId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                SimplePointStatusBadge(label = "v${rev.versionNo} · ${rev.action}", tone = SemanticStatusTone.INFO)
                            }
                        }
                    }
                    else -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SimplePointMetricTile(
                                label = if (isEn) "Services Up" else "在线服务",
                                value = "${snapshot.healthyServices}/${snapshot.totalServices}",
                                tone = SemanticStatusTone.SUCCESS,
                                modifier = Modifier.weight(1f)
                            )
                            SimplePointMetricTile(
                                label = if (isEn) "RPC Errors" else "RPC 失败",
                                value = snapshot.rpcFailedCalls.toString(),
                                tone = if (snapshot.rpcFailedCalls > 0L) SemanticStatusTone.DANGER else SemanticStatusTone.DEFAULT,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

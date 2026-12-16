package org.simplepoint.mobile.android.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointMetricTile
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.feature.analytics.AnalyticsDashboardEvaluation
import org.simplepoint.mobile.feature.analytics.AnalyticsWidgetKind
import org.simplepoint.mobile.feature.portal.ActivePortalBundle
import org.simplepoint.mobile.feature.portal.PortalFormListSnapshot
import org.simplepoint.mobile.feature.portal.PortalWidgetInstance

/**
 * Bottom-right collapsible Floating Action Dock mirroring PC Web's lightweight portal controls:
 * removes the full-width top toolbar and unfolds icon-first Switcher, Customize, and Reset actions.
 */
@Composable
fun PortalFloatingActionDock(
    bundle: ActivePortalBundle,
    hasMobileOverrides: Boolean,
    busy: Boolean,
    onOpenSwitcher: () -> Unit,
    onOpenCustomize: () -> Unit,
    onResetOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val canSwitch = bundle.effectiveCanSwitch
    val canCustomize = bundle.effectiveCanCustomize
    val canReset = bundle.effectiveCanReset && hasMobileOverrides
    if (!canSwitch && !canCustomize && !canReset) return

    var expanded by remember(bundle.activePortal.id) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 })
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canSwitch) {
                    PortalDockMiniAction(
                        label = tr.portalDockSwitch,
                        icon = Icons.Outlined.SwapHoriz,
                        badgeCount = bundle.availablePortals.size,
                        enabled = !busy,
                        onClick = {
                            expanded = false
                            onOpenSwitcher()
                        }
                    )
                }
                if (canCustomize) {
                    PortalDockMiniAction(
                        label = tr.portalCustomizeAction,
                        icon = Icons.Outlined.Tune,
                        enabled = !busy,
                        onClick = {
                            expanded = false
                            onOpenCustomize()
                        }
                    )
                }
                if (canReset) {
                    PortalDockMiniAction(
                        label = tr.portalResetDefault,
                        icon = Icons.Outlined.RestartAlt,
                        enabled = !busy,
                        onClick = {
                            expanded = false
                            onResetOverlay()
                        }
                    )
                }
            }
        }

        BadgedBox(
            badge = {
                if (!expanded && canSwitch) {
                    Badge(containerColor = sp.primaryColor) {
                        Text(bundle.availablePortals.size.toString())
                    }
                }
            }
        ) {
            FloatingActionButton(
                onClick = { expanded = !expanded },
                shape = CircleShape,
                containerColor = sp.primaryColor,
                contentColor = Color.White,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Outlined.Close else Icons.Outlined.Dashboard,
                    contentDescription = if (expanded) tr.portalDockCollapse else tr.portalDockExpand,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun PortalDockMiniAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeCount: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = sp.surfaceColor,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, sp.outlineVariantColor)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = sp.onSurfaceColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        BadgedBox(
            badge = {
                if (badgeCount != null && badgeCount > 1) {
                    Badge(containerColor = sp.primaryColor) {
                        Text(badgeCount.toString())
                    }
                }
            }
        ) {
            SmallFloatingActionButton(
                onClick = { if (enabled) onClick() },
                shape = CircleShape,
                containerColor = sp.surfaceColor,
                contentColor = sp.primaryColor
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Material3 ModalBottomSheet allowing users to switch between authorized workspace portals. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalSwitcherBottomSheet(
    bundle: ActivePortalBundle,
    switching: Boolean,
    onSelectPortal: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sp.surfaceColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = sp.primaryColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tr.portalSwitcherSheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
                SimplePointStatusBadge(
                    label = bundle.availablePortals.size.toString(),
                    tone = SemanticStatusTone.PRIMARY
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bundle.availablePortals.forEachIndexed { index, option ->
                    val isActive = option.id == bundle.activePortal.id
                    val name = option.localizedName(tr.locale)
                    val desc = option.localizedDescription(tr.locale)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) sp.selectedColor else sp.surfaceColor,
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) sp.primaryColor else sp.outlineVariantColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !switching) {
                                if (!isActive) onSelectPortal(option.id)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Dashboard,
                                contentDescription = null,
                                tint = if (isActive) sp.primaryColor else sp.onSurfaceVariantColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (index == 0) {
                                        SimplePointStatusBadge(
                                            label = tr.portalDefaultBadge,
                                            tone = SemanticStatusTone.PRIMARY
                                        )
                                    }
                                    if (isActive) {
                                        SimplePointStatusBadge(
                                            label = tr.portalActiveBadge,
                                            tone = SemanticStatusTone.SUCCESS
                                        )
                                    }
                                }
                                if (!desc.isNullOrBlank()) {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = tr.portalActiveBadge,
                                    tint = sp.primaryColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun PortalSwitcherBar(
    bundle: ActivePortalBundle,
    switching: Boolean,
    onSwitchPortal: (String) -> Unit,
    onOpenCustomize: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val showMultiple = bundle.availablePortals.size > 1

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showMultiple) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                bundle.availablePortals.forEachIndexed { index, option ->
                    val selected = option.id == bundle.activePortal.id
                    val name = option.localizedName(tr.locale)
                    FilterChip(
                        selected = selected,
                        enabled = !switching,
                        onClick = { if (!selected) onSwitchPortal(option.id) },
                        label = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (index == 0) {
                                    Text(
                                        text = "· ${tr.portalDefaultBadge}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) sp.primaryColor else sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Dashboard,
                    contentDescription = null,
                    tint = sp.primaryColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = bundle.activePortal.localizedName(tr.locale),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (bundle.canCustomize) {
            Surface(
                onClick = onOpenCustomize,
                shape = RoundedCornerShape(16.dp),
                color = sp.surfaceColor,
                border = BorderStroke(1.dp, sp.outlineVariantColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = tr.portalCustomizeAction,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tr.portalCustomizeAction,
                        style = MaterialTheme.typography.labelMedium,
                        color = sp.onSurfaceColor
                    )
                }
            }
        }
    }
}

@Composable
fun PortalSectionWidgetCard(widget: PortalWidgetInstance) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val accentColor = toneColor(widget.configString("tone"), sp.primaryColor)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = widget.localizedTitle(tr.locale),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            widget.localizedSubtitle(tr.locale)?.let { sub ->
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor
                )
            }
        }
    }
}

@Composable
fun PortalMarkdownWidgetCard(widget: PortalWidgetInstance) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val content = widget.configString("content").orEmpty()
    val accent = toneColor(widget.configString("tone"), sp.primaryColor)

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = widget.localizedTitle(tr.locale),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor
                )
            }
            HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.6f))
            if (content.isBlank()) {
                Text(
                    text = tr.emptyDash,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                content.replace("\r\n", "\n").split("\n").forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty()) return@forEach
                    when {
                        line.startsWith("# ") || line.startsWith("## ") || line.startsWith("### ") -> {
                            Text(
                                text = line.trimStart('#', ' '),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = sp.onSurfaceColor
                            )
                        }
                        line.startsWith("> ") -> {
                            Surface(
                                color = accent.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stripInlineMarkdown(line.removePrefix("> ")),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sp.onSurfaceVariantColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        line.startsWith("- ") || line.startsWith("* ") -> {
                            Text(
                                text = "• ${stripInlineMarkdown(line.drop(2))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor
                            )
                        }
                        else -> {
                            Text(
                                text = stripInlineMarkdown(line),
                                style = MaterialTheme.typography.bodySmall,
                                color = sp.onSurfaceColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortalQuickLinksWidgetCard(
    widget: PortalWidgetInstance,
    onOpenRoute: (String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val links = widget.quickLinks()
    if (links.isEmpty()) return

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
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
            links.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { link ->
                        Surface(
                            onClick = {
                                if (link.url.startsWith("/")) onOpenRoute(link.url)
                                else onOpenExternalUrl(link.url)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = sp.workspaceColor,
                            border = BorderStroke(1.dp, sp.outlineVariantColor),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = link.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                link.subtitle?.let { sub ->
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
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun PortalEmbeddedAnalyticsCard(
    widget: PortalWidgetInstance,
    evaluation: AnalyticsDashboardEvaluation?,
    errorMessage: String?,
    onOpenCockpit: (String?) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val isSlice = widget.widgetType == "analytics.widget-slice"
    val dashboardId = widget.configString("dashboardId")
    val sliceIds = widget.configStringList("widgetIds")

    val allWidgets = evaluation?.widgets.orEmpty().filter { it.kind != AnalyticsWidgetKind.SECTION }
    val selectedWidgets = if (isSlice && sliceIds.isNotEmpty()) {
        val byId = allWidgets.associateBy { it.widgetId }
        sliceIds.mapNotNull { byId[it] }
    } else {
        allWidgets
    }
    val kpiWidgets = selectedWidgets.filter { it.kind == AnalyticsWidgetKind.KPI || it.kind == AnalyticsWidgetKind.GAUGE }.take(4)
    val breakdownWidget = selectedWidgets.firstOrNull {
        it.accessible && (it.kind == AnalyticsWidgetKind.BREAKDOWN || it.kind == AnalyticsWidgetKind.TREND) && it.buckets.isNotEmpty()
    }

    SimplePointCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = sp.primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = widget.localizedTitle(tr.locale).ifBlank { evaluation?.name ?: tr.analyticsEntryTitle },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { onOpenCockpit(dashboardId) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(tr.portalOpenFullCockpit, style = MaterialTheme.typography.labelMedium)
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else if (evaluation == null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            } else {
                if (kpiWidgets.isNotEmpty()) {
                    kpiWidgets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { metric ->
                                SimplePointMetricTile(
                                    label = metric.title,
                                    value = metric.formattedMetricValue,
                                    tone = metric.tone.toSemanticTone(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = { onOpenCockpit(dashboardId) }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (breakdownWidget != null && widget.mobile.mode != "COMPACT") {
                    HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.6f))
                    Text(
                        text = breakdownWidget.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = sp.onSurfaceVariantColor
                    )
                    val topBuckets = breakdownWidget.buckets.take(4)
                    val maxVal = topBuckets.maxOfOrNull { it.numericValue }?.takeIf { it > 0.0 } ?: 1.0
                    topBuckets.forEach { bucket ->
                        val ratio = (bucket.numericValue / maxVal).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bucket.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = bucket.formattedValue,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sp.primaryColor
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = sp.primaryColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PortalFormListWidgetCard(
    widget: PortalWidgetInstance,
    snapshot: PortalFormListSnapshot?,
    onOpenPublishedPage: (String, String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val appId = widget.configString("applicationId")
    val pageId = widget.configString("pageId")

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
                        imageVector = Icons.Outlined.TableChart,
                        contentDescription = null,
                        tint = sp.primaryColor,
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
                    if (snapshot != null && snapshot.errorMessage == null) {
                        SimplePointStatusBadge(
                            label = snapshot.total.toString(),
                            tone = SemanticStatusTone.INFO
                        )
                    }
                }
                if (appId != null && pageId != null) {
                    TextButton(
                        onClick = { onOpenPublishedPage(appId, pageId) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(tr.portalOpenFormLedger, style = MaterialTheme.typography.labelMedium)
                    }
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
            } else if (snapshot.rows.isEmpty()) {
                Text(
                    text = tr.emptyDash,
                    style = MaterialTheme.typography.bodySmall,
                    color = sp.onSurfaceVariantColor
                )
            } else {
                snapshot.rows.forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.primaryText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            row.secondaryText?.let { sub ->
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (appId != null && pageId != null) {
                            IconButton(
                                onClick = { onOpenPublishedPage(appId, pageId) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = sp.onSurfaceVariantColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalMobileCustomizeSheet(
    portalId: String,
    widgets: List<PortalWidgetInstance>,
    hiddenIds: Set<String>,
    saving: Boolean,
    canReset: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (portalId: String, mobileHiddenIds: List<String>, mobileOrder: List<String>) -> Unit,
    onReset: (portalId: String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val ordered = remember(widgets) { mutableStateListOf<PortalWidgetInstance>().apply { addAll(widgets) } }
    val hiddenMap = remember(widgets, hiddenIds) {
        mutableStateMapOf<String, Boolean>().apply {
            widgets.forEach { w -> put(w.instanceId, !w.locked && (hiddenIds.contains(w.instanceId) || !w.mobile.visible)) }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = tr.portalCustomizeTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            Text(
                text = tr.portalCustomizeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ordered.forEachIndexed { index, widget ->
                    val isHidden = hiddenMap[widget.instanceId] == true
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sp.surfaceColor,
                        border = BorderStroke(1.dp, sp.outlineVariantColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = widget.localizedTitle(tr.locale),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (widget.locked) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = tr.portalLockedBadge,
                                            tint = Color(0xFFD48806),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                if (widget.locked) {
                                    Text(
                                        text = tr.portalLockedBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD48806)
                                    )
                                }
                            }

                            IconButton(
                                enabled = !saving && index > 0,
                                onClick = {
                                    val moved = ordered.removeAt(index)
                                    ordered.add(index - 1, moved)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                enabled = !saving && index < ordered.lastIndex,
                                onClick = {
                                    val moved = ordered.removeAt(index)
                                    ordered.add(index + 1, moved)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Switch(
                                checked = !isHidden,
                                enabled = !saving && !widget.locked,
                                onCheckedChange = { visible ->
                                    if (!widget.locked) {
                                        hiddenMap[widget.instanceId] = !visible
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canReset) {
                    OutlinedButton(
                        enabled = !saving,
                        onClick = {
                            onReset(portalId)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr.portalResetDefault, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Button(
                    enabled = !saving,
                    onClick = {
                        val nextOrder = ordered.map { it.instanceId }
                        val nextHidden = ordered
                            .filter { !it.locked && hiddenMap[it.instanceId] == true }
                            .map { it.instanceId }
                        onSave(portalId, nextHidden, nextOrder)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr.portalSaveLayout, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

internal fun toneColor(tone: String?, primary: Color): Color = when (tone?.uppercase()) {
    "SUCCESS" -> Color(0xFF52C41A)
    "WARNING" -> Color(0xFFFAAD14)
    "DANGER" -> Color(0xFFFF4D4F)
    "INFO" -> Color(0xFF1677FF)
    "DEFAULT" -> Color(0xFF8C8C8C)
    else -> primary
}

private fun stripInlineMarkdown(input: String): String =
    input
        .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
        .replace(Regex("`([^`]+)`"), "$1")
        .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")

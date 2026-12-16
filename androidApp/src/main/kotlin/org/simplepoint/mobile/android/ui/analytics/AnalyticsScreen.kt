package org.simplepoint.mobile.android.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.i18n.MobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.android.theme.SimplePointCard
import org.simplepoint.mobile.android.theme.SimplePointEmptyState
import org.simplepoint.mobile.android.theme.SimplePointErrorBanner
import org.simplepoint.mobile.android.theme.SimplePointStatusBadge
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.core.temporal.TemporalFormatter
import org.simplepoint.mobile.feature.analytics.AnalyticsBreakdownBucket
import org.simplepoint.mobile.feature.analytics.AnalyticsChartType
import org.simplepoint.mobile.feature.analytics.AnalyticsDateRangePreset
import org.simplepoint.mobile.feature.analytics.AnalyticsUiState
import org.simplepoint.mobile.feature.analytics.AnalyticsWidgetKind
import org.simplepoint.mobile.feature.analytics.AnalyticsWidgetResult

private sealed interface AnalyticsDisplayRow {
    val rowKey: String

    data class CompactPair(
        val first: AnalyticsWidgetResult,
        val second: AnalyticsWidgetResult?
    ) : AnalyticsDisplayRow {
        override val rowKey: String = "pair_${first.widgetId}_${second?.widgetId ?: "solo"}"
    }

    data class SingleWidget(val widget: AnalyticsWidgetResult) : AnalyticsDisplayRow {
        override val rowKey: String = "single_${widget.widgetId}"
    }
}

private fun buildAnalyticsDisplayRows(widgets: List<AnalyticsWidgetResult>): List<AnalyticsDisplayRow> {
    val rows = mutableListOf<AnalyticsDisplayRow>()
    val pendingCompact = mutableListOf<AnalyticsWidgetResult>()

    fun flushCompact() {
        var i = 0
        while (i < pendingCompact.size) {
            val first = pendingCompact[i]
            val second = pendingCompact.getOrNull(i + 1)
            rows.add(AnalyticsDisplayRow.CompactPair(first, second))
            i += 2
        }
        pendingCompact.clear()
    }

    for (widget in widgets) {
        val isCompact = (widget.kind == AnalyticsWidgetKind.KPI || widget.kind == AnalyticsWidgetKind.GAUGE) &&
            widget.span <= 12
        if (isCompact) {
            pendingCompact.add(widget)
        } else {
            flushCompact()
            rows.add(AnalyticsDisplayRow.SingleWidget(widget))
        }
    }
    flushCompact()
    return rows
}

private val ChartSeriesPalette = listOf(
    Color(0xFF1677FF),
    Color(0xFF13C2C2),
    Color(0xFF52C41A),
    Color(0xFFFAAD14),
    Color(0xFF722ED1),
    Color(0xFFEB2F96),
    Color(0xFFFA8C16),
    Color(0xFF2F54EB)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    analyticsState: AnalyticsUiState,
    onBack: () -> Unit,
    onSelectDashboard: (String) -> Unit,
    onSelectDateRange: (AnalyticsDateRangePreset) -> Unit = {},
    onRefresh: () -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current

    Scaffold(
        containerColor = sp.workspaceColor,
        topBar = {
            TopAppBar(
                title = { Text(tr.analyticsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = tr.back)
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Outlined.Refresh, contentDescription = tr.refresh)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = sp.surfaceColor,
                    titleContentColor = sp.onSurfaceColor
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (analyticsState.dashboards.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sp.surfaceColor)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(analyticsState.dashboards, key = { it.id }) { dash ->
                        FilterChip(
                            selected = dash.id == analyticsState.activeDashboardId,
                            onClick = { onSelectDashboard(dash.id) },
                            label = { Text(dash.name) }
                        )
                    }
                }
                HorizontalDivider(color = sp.outlineVariantColor)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(sp.surfaceColor)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AnalyticsDateRangePreset.entries, key = { it.name }) { preset ->
                        FilterChip(
                            selected = preset == analyticsState.activeDateRange,
                            onClick = { onSelectDateRange(preset) },
                            label = { Text(dateRangeLabel(preset, tr)) }
                        )
                    }
                }
            }

            if (analyticsState.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = sp.primaryColor)
            }

            PullToRefreshBox(
                isRefreshing = analyticsState.loading,
                onRefresh = onRefresh,
                modifier = Modifier.weight(1f)
            ) {
                val evaluation = analyticsState.evaluation
                val displayRows = remember(evaluation?.widgets) {
                    buildAnalyticsDisplayRows(evaluation?.widgets.orEmpty())
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    analyticsState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                        item(key = "error_banner") { SimplePointErrorBanner(message = err) }
                    }

                    if (evaluation == null) {
                        if (!analyticsState.loading) {
                            item(key = "empty_state") {
                                SimplePointEmptyState(
                                    title = tr.analyticsEmptyTitle,
                                    subtitle = tr.analyticsEmptySubtitle,
                                    icon = Icons.Outlined.BarChart
                                )
                            }
                        }
                    } else {
                        item(key = "eval_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = evaluation.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = TemporalFormatter.formatInstant(evaluation.evaluatedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                                evaluation.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                            }
                        }

                        items(displayRows, key = { it.rowKey }) { row ->
                            when (row) {
                                is AnalyticsDisplayRow.CompactPair -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CompactAnalyticsWidgetCard(
                                            widget = row.first,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        )
                                        if (row.second != null) {
                                            CompactAnalyticsWidgetCard(
                                                widget = row.second,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                            )
                                        } else {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }

                                is AnalyticsDisplayRow.SingleWidget -> {
                                    FullWidthAnalyticsWidget(row.widget)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun dateRangeLabel(preset: AnalyticsDateRangePreset, tr: MobileStrings): String = when (preset) {
    AnalyticsDateRangePreset.ALL -> tr.analyticsDateRangeAll
    AnalyticsDateRangePreset.LAST_7_DAYS -> tr.analyticsDateRangeLast7
    AnalyticsDateRangePreset.LAST_30_DAYS -> tr.analyticsDateRangeLast30
    AnalyticsDateRangePreset.THIS_MONTH -> tr.analyticsDateRangeThisMonth
    AnalyticsDateRangePreset.THIS_QUARTER -> tr.analyticsDateRangeThisQuarter
    AnalyticsDateRangePreset.THIS_YEAR -> tr.analyticsDateRangeThisYear
}

@Composable
private fun CompactAnalyticsWidgetCard(
    widget: AnalyticsWidgetResult,
    modifier: Modifier = Modifier
) {
    when (widget.kind) {
        AnalyticsWidgetKind.GAUGE -> AnalyticsGaugeCard(widget = widget, modifier = modifier)
        else -> AnalyticsKpiCard(widget = widget, modifier = modifier)
    }
}

@Composable
private fun FullWidthAnalyticsWidget(widget: AnalyticsWidgetResult) {
    when (widget.kind) {
        AnalyticsWidgetKind.SECTION -> AnalyticsSectionHeader(widget)
        AnalyticsWidgetKind.KPI -> AnalyticsKpiCard(widget)
        AnalyticsWidgetKind.GAUGE -> AnalyticsGaugeCard(widget)
        AnalyticsWidgetKind.TREND -> AnalyticsTrendCard(widget)
        AnalyticsWidgetKind.BREAKDOWN -> AnalyticsBreakdownCard(widget)
        AnalyticsWidgetKind.ALERT_LIST -> AnalyticsAlertListCard(widget)
        AnalyticsWidgetKind.UNKNOWN -> AnalyticsUnsupportedCard(widget)
    }
}

@Composable
private fun AnalyticsSectionHeader(widget: AnalyticsWidgetResult) {
    val sp = LocalSimplePointTheme.current
    val semanticTone = widget.tone.toSemanticTone()
    val toneColors = sp.colors.tones[semanticTone]
    val accent = if (semanticTone == SemanticStatusTone.DEFAULT || toneColors == null) {
        sp.primaryColor
    } else {
        Color(toneColors.foreground)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Text(
                text = widget.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = sp.onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        widget.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    widget: AnalyticsWidgetResult,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val semanticTone = widget.tone.toSemanticTone()
    val toneColors = sp.colors.tones[semanticTone] ?: sp.colors.tones.getValue(SemanticStatusTone.DEFAULT)
    val accentColor = if (semanticTone == SemanticStatusTone.DEFAULT) sp.primaryColor else Color(toneColors.foreground)

    SimplePointCard(modifier = modifier) {
        Text(
            text = widget.title,
            style = MaterialTheme.typography.labelMedium,
            color = sp.onSurfaceVariantColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        if (!widget.accessible) {
            FailClosedNotice(widget.errorReason)
        } else {
            Text(
                text = widget.formattedMetricValue,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (semanticTone == SemanticStatusTone.DEFAULT) sp.onSurfaceColor else accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            widget.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (widget.chartType == AnalyticsChartType.SPARKLINE && widget.buckets.size >= 2) {
                Spacer(Modifier.height(8.dp))
                MiniSparklineChart(
                    buckets = widget.buckets,
                    strokeColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                )
            }
            widget.sourceLabel?.let { src ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = src,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MiniSparklineChart(
    buckets: List<AnalyticsBreakdownBucket>,
    strokeColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val values = buckets.map { it.numericValue.toFloat() }
        if (values.size < 2) return@Canvas
        val minVal = values.minOrNull() ?: 0f
        val maxVal = values.maxOrNull() ?: 0f
        val span = (maxVal - minVal).takeIf { it > 0.0001f } ?: 1f
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        val padY = 4.dp.toPx()
        val drawHeight = (size.height - padY * 2f).coerceAtLeast(2f)

        val linePath = Path()
        val areaPath = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val normalized = ((v - minVal) / span).coerceIn(0f, 1f)
            val y = size.height - padY - (normalized * drawHeight)
            if (idx == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, size.height)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
        }
        areaPath.lineTo(size.width, size.height)
        areaPath.close()

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(strokeColor.copy(alpha = 0.22f), strokeColor.copy(alpha = 0.0f))
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun AnalyticsGaugeCard(
    widget: AnalyticsWidgetResult,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val semanticTone = widget.tone.toSemanticTone()
    val toneColors = sp.colors.tones[semanticTone] ?: sp.colors.tones.getValue(SemanticStatusTone.PRIMARY)
    val accentColor = if (semanticTone == SemanticStatusTone.DEFAULT) sp.primaryColor else Color(toneColors.foreground)
    val trackColor = sp.surfaceContainerHighColor
    val isRing = widget.chartType == AnalyticsChartType.RING

    SimplePointCard(modifier = modifier) {
        Text(
            text = widget.title,
            style = MaterialTheme.typography.labelMedium,
            color = sp.onSurfaceVariantColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        if (!widget.accessible) {
            FailClosedNotice(widget.errorReason)
        } else {
            val fraction = widget.targetProgressFraction
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isRing) 92.dp else 78.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier.size(if (isRing) 88.dp else 112.dp, if (isRing) 88.dp else 74.dp)
                ) {
                    val strokePx = 10.dp.toPx()
                    if (isRing) {
                        val diameter = size.minDimension - strokePx
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accentColor,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    } else {
                        val diameter = minOf(size.width - strokePx, (size.height - strokePx) * 1.75f)
                        val topLeft = Offset((size.width - diameter) / 2f, strokePx / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = accentColor,
                            startAngle = 180f,
                            sweepAngle = 180f * fraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = if (isRing) 0.dp else 22.dp)
                ) {
                    Text(
                        text = "${widget.targetPercentInt}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Text(
                        text = widget.formattedMetricValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            widget.formattedTargetValue?.let { target ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = String.format(tr.analyticsTargetFormat, target),
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
            widget.sourceLabel?.let { src ->
                Spacer(Modifier.height(2.dp))
                Text(
                    text = src,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AnalyticsTrendCard(widget: AnalyticsWidgetResult) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val semanticTone = widget.tone.toSemanticTone()
    val toneColors = sp.colors.tones[semanticTone] ?: sp.colors.tones.getValue(SemanticStatusTone.PRIMARY)
    val accentColor = if (semanticTone == SemanticStatusTone.DEFAULT) sp.primaryColor else Color(toneColors.foreground)
    val gridColor = sp.outlineVariantColor
    val chartType = widget.chartType ?: AnalyticsChartType.LINE

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = widget.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val caption = widget.subtitle?.takeIf { it.isNotBlank() } ?: widget.sourceLabel
                if (!caption.isNullOrBlank()) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (widget.accessible && widget.buckets.isNotEmpty()) {
                val latest = widget.buckets.last()
                val latestText = if (widget.unit.isNullOrBlank()) latest.formattedValue else "${latest.formattedValue} ${widget.unit}"
                SimplePointStatusBadge(label = latestText, tone = semanticTone)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (!widget.accessible) {
            FailClosedNotice(widget.errorReason)
        } else if (widget.buckets.isEmpty()) {
            Text(
                text = tr.analyticsNoTrendData,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
        } else {
            val values = widget.buckets.map { it.numericValue.toFloat() }
            val maxVal = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
            val minVal = if (chartType == AnalyticsChartType.BAR) 0f else (values.minOrNull() ?: 0f).coerceAtMost(0f)
            val range = (maxVal - minVal).takeIf { it > 0.0001f } ?: 1f

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatCompactAxisNumber(maxVal),
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor
                )
                if (widget.truncated) {
                    SimplePointStatusBadge(label = tr.analyticsTruncatedBadge, tone = SemanticStatusTone.INFO)
                }
            }
            Spacer(Modifier.height(4.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val padTop = 8.dp.toPx()
                val padBottom = 8.dp.toPx()
                val drawHeight = (size.height - padTop - padBottom).coerceAtLeast(10f)

                // Horizontal grid lines (top, mid, bottom)
                for (g in 0..2) {
                    val gy = padTop + drawHeight * (g / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(size.width, gy),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (chartType == AnalyticsChartType.BAR) {
                    val slotWidth = size.width / values.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.58f).coerceIn(4.dp.toPx(), 24.dp.toPx())
                    values.forEachIndexed { idx, v ->
                        val frac = ((v - minVal) / range).coerceIn(0f, 1f)
                        val barH = (drawHeight * frac).coerceAtLeast(2.dp.toPx())
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = padTop + drawHeight - barH
                        drawRoundRect(
                            color = accentColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                } else {
                    val stepX = if (values.size <= 1) 0f else size.width / (values.size - 1)
                    val linePath = Path()
                    val areaPath = Path()
                    val points = values.mapIndexed { idx, v ->
                        val x = if (values.size == 1) size.width / 2f else idx * stepX
                        val frac = ((v - minVal) / range).coerceIn(0f, 1f)
                        val y = padTop + drawHeight - (frac * drawHeight)
                        Offset(x, y)
                    }
                    points.forEachIndexed { idx, pt ->
                        if (idx == 0) {
                            linePath.moveTo(pt.x, pt.y)
                            areaPath.moveTo(pt.x, padTop + drawHeight)
                            areaPath.lineTo(pt.x, pt.y)
                        } else {
                            linePath.lineTo(pt.x, pt.y)
                            areaPath.lineTo(pt.x, pt.y)
                        }
                    }
                    areaPath.lineTo(points.last().x, padTop + drawHeight)
                    areaPath.close()

                    if (chartType == AnalyticsChartType.AREA || points.size >= 2) {
                        val alphaTop = if (chartType == AnalyticsChartType.AREA) 0.28f else 0.12f
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(accentColor.copy(alpha = alphaTop), accentColor.copy(alpha = 0f)),
                                startY = padTop,
                                endY = padTop + drawHeight
                            )
                        )
                    }
                    if (points.size >= 2) {
                        drawPath(
                            path = linePath,
                            color = accentColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    if (points.size <= 16) {
                        points.forEach { pt ->
                            drawCircle(color = accentColor, radius = 3.5.dp.toPx(), center = pt)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val firstLabel = widget.buckets.first().displayLabel
                val midLabel = if (widget.buckets.size >= 3) widget.buckets[widget.buckets.size / 2].displayLabel else ""
                val lastLabel = if (widget.buckets.size >= 2) widget.buckets.last().displayLabel else ""
                Text(
                    text = firstLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (midLabel.isNotBlank()) {
                    Text(
                        text = midLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (lastLabel.isNotBlank()) {
                    Text(
                        text = lastLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsBreakdownCard(widget: AnalyticsWidgetResult) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val semanticTone = widget.tone.toSemanticTone()
    val toneColors = sp.colors.tones[semanticTone] ?: sp.colors.tones.getValue(SemanticStatusTone.PRIMARY)
    val accentColor = if (semanticTone == SemanticStatusTone.DEFAULT) sp.primaryColor else Color(toneColors.foreground)
    val chartType = widget.chartType ?: AnalyticsChartType.PROGRESS

    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = widget.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val caption = widget.subtitle?.takeIf { it.isNotBlank() } ?: widget.sourceLabel
                if (!caption.isNullOrBlank()) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (widget.accessible && widget.truncated) {
                Spacer(Modifier.width(8.dp))
                SimplePointStatusBadge(label = tr.analyticsTruncatedBadge, tone = SemanticStatusTone.INFO)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (!widget.accessible) {
            FailClosedNotice(widget.errorReason)
        } else if (widget.buckets.isEmpty()) {
            Text(
                text = tr.analyticsNoBreakdownData,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
        } else {
            when (chartType) {
                AnalyticsChartType.DONUT, AnalyticsChartType.PIE -> {
                    AnalyticsDonutOrPieSection(
                        buckets = widget.buckets,
                        isDonut = chartType == AnalyticsChartType.DONUT,
                        unit = widget.unit
                    )
                }

                AnalyticsChartType.BAR -> {
                    AnalyticsVerticalBarSection(
                        buckets = widget.buckets,
                        barColor = accentColor,
                        unit = widget.unit
                    )
                }

                else -> {
                    val isFunnel = chartType == AnalyticsChartType.FUNNEL
                    val maxBucketVal = widget.buckets.maxOfOrNull { it.numericValue }?.coerceAtLeast(1.0) ?: 1.0
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        widget.buckets.forEachIndexed { idx, bucket ->
                            val pct = (bucket.shareFraction * 100f).toInt()
                            val barFillColor = if (isFunnel) {
                                ChartSeriesPalette[idx % ChartSeriesPalette.size]
                            } else {
                                accentColor
                            }
                            val barFraction = if (isFunnel) {
                                (bucket.numericValue / maxBucketVal).toFloat().coerceIn(0.08f, 1f)
                            } else {
                                bucket.shareFraction.coerceAtLeast(0.02f)
                            }
                            val metricText = if (widget.unit.isNullOrBlank()) {
                                "${bucket.formattedValue} ($pct%)"
                            } else {
                                "${bucket.formattedValue} ${widget.unit} ($pct%)"
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bucket.displayLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sp.onSurfaceColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = metricText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = sp.onSurfaceVariantColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(sp.surfaceContainerHighColor),
                                    contentAlignment = if (isFunnel) Alignment.Center else Alignment.CenterStart
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(barFraction)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(barFillColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsDonutOrPieSection(
    buckets: List<AnalyticsBreakdownBucket>,
    isDonut: Boolean,
    unit: String?
) {
    val sp = LocalSimplePointTheme.current
    val totalVal = buckets.sumOf { it.numericValue.coerceAtLeast(0.0) }.takeIf { it > 0.0 } ?: 1.0

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Canvas(modifier = Modifier.size(112.dp)) {
            val strokePx = if (isDonut) 20.dp.toPx() else size.minDimension / 2f
            val inset = if (isDonut) strokePx / 2f else 0f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            var startAngle = -90f
            buckets.forEachIndexed { idx, b ->
                val rawSweep = ((b.numericValue.coerceAtLeast(0.0) / totalVal) * 360.0).toFloat()
                val sweep = rawSweep.coerceAtLeast(2f)
                val color = ChartSeriesPalette[idx % ChartSeriesPalette.size]
                if (isDonut) {
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                } else {
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                        topLeft = Offset.Zero,
                        size = size
                    )
                }
                startAngle += sweep
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            buckets.take(8).forEachIndexed { idx, bucket ->
                val pct = (bucket.shareFraction * 100f).toInt()
                val color = ChartSeriesPalette[idx % ChartSeriesPalette.size]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Text(
                        text = bucket.displayLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = sp.onSurfaceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val valueStr = if (unit.isNullOrBlank()) bucket.formattedValue else "${bucket.formattedValue}$unit"
                    Text(
                        text = "$valueStr · $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsVerticalBarSection(
    buckets: List<AnalyticsBreakdownBucket>,
    barColor: Color,
    unit: String?
) {
    val sp = LocalSimplePointTheme.current
    val maxVal = buckets.maxOfOrNull { it.numericValue }?.coerceAtLeast(1.0) ?: 1.0
    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        buckets.forEachIndexed { idx, bucket ->
            val frac = (bucket.numericValue / maxVal).toFloat().coerceIn(0.06f, 1f)
            val color = if (buckets.size > 1) ChartSeriesPalette[idx % ChartSeriesPalette.size] else barColor
            Column(
                modifier = Modifier.width(56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (unit.isNullOrBlank()) bucket.formattedValue else "${bucket.formattedValue}$unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceVariantColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(104.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(color)
                    )
                }
                Text(
                    text = bucket.displayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AnalyticsAlertListCard(widget: AnalyticsWidgetResult) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    SimplePointCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = widget.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = sp.onSurfaceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                widget.sourceLabel?.let { src ->
                    Text(
                        text = src,
                        style = MaterialTheme.typography.labelSmall,
                        color = sp.onSurfaceVariantColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (widget.accessible) {
                Spacer(Modifier.width(8.dp))
                SimplePointStatusBadge(
                    label = String.format(tr.analyticsRowsCountFormat, widget.rows.size),
                    tone = widget.tone.toSemanticTone()
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (!widget.accessible) {
            FailClosedNotice(widget.errorReason)
        } else if (widget.rows.isEmpty()) {
            Text(
                text = tr.analyticsNoAlertRows,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )
        } else {
            widget.rows.forEachIndexed { rowIdx, row ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    widget.columns.forEach { col ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = col.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = sp.onSurfaceVariantColor,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Text(
                                text = widget.cellText(row, col.fieldId, col.type),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = sp.onSurfaceColor,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (rowIdx < widget.rows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = sp.outlineVariantColor
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsUnsupportedCard(widget: AnalyticsWidgetResult) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    SimplePointCard {
        Text(
            text = widget.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = sp.onSurfaceColor
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr.analyticsUnsupportedWidget,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor
        )
    }
}

/** Fail-Closed placeholder ensuring unauthorized widgets NEVER display partial numbers or rows. */
@Composable
private fun FailClosedNotice(reason: String?) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = sp.onSurfaceVariantColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = reason?.takeIf { it.isNotBlank() } ?: tr.analyticsFailClosedFallback,
            style = MaterialTheme.typography.bodySmall,
            color = sp.onSurfaceVariantColor
        )
    }
}

private fun formatCompactAxisNumber(value: Float): String {
    val abs = kotlin.math.abs(value)
    return when {
        abs >= 1_000_000f -> String.format(java.util.Locale.US, "%.1fM", value / 1_000_000f)
        abs >= 10_000f -> String.format(java.util.Locale.US, "%.1fK", value / 1_000f)
        abs == kotlin.math.floor(abs.toDouble()).toFloat() -> value.toLong().toString()
        else -> String.format(java.util.Locale.US, "%.1f", value)
    }
}

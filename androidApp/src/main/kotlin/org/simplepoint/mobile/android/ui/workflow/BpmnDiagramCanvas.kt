package org.simplepoint.mobile.android.ui.workflow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.feature.workflow.BpmnNode
import org.simplepoint.mobile.feature.workflow.BpmnNodeKind
import org.simplepoint.mobile.feature.workflow.ParsedBpmnDiagram

private data class BpmnNodePalette(
    val fill: Color,
    val border: Color,
    val text: Color,
    val dot: Color
)

private fun paletteForStatus(status: String): BpmnNodePalette = when (status.uppercase()) {
    "ACTIVE" -> BpmnNodePalette(
        fill = Color(0xFFE6F4FF),
        border = Color(0xFF1677FF),
        text = Color(0xFF0958D9),
        dot = Color(0xFF1677FF)
    )
    "COMPLETED" -> BpmnNodePalette(
        fill = Color(0xFFF6FFED),
        border = Color(0xFF52C41A),
        text = Color(0xFF237804),
        dot = Color(0xFF52C41A)
    )
    "REJECTED", "FAILED" -> BpmnNodePalette(
        fill = Color(0xFFFFF2F0),
        border = Color(0xFFFF4D4F),
        text = Color(0xFFCF1322),
        dot = Color(0xFFFF4D4F)
    )
    "CANCELED", "CANCELLED", "WITHDRAWN" -> BpmnNodePalette(
        fill = Color(0xFFFFF7E6),
        border = Color(0xFFFA8C16),
        text = Color(0xFFD46B08),
        dot = Color(0xFFFA8C16)
    )
    else -> BpmnNodePalette(
        fill = Color(0xFFF5F7FA),
        border = Color(0xFFBFBFBF),
        text = Color(0xFF595959),
        dot = Color(0xFFBFBFBF)
    )
}

/**
 * Interactive native Compose BPMN 2.0 execution-state diagram matching PC Web `ProcessStatusDiagram`:
 * supports pinch-to-zoom, pan, zoom +/-/fit toolbar, color-coded node statuses, tap-to-inspect any
 * node on canvas, and quick node chips underneath.
 */
@Composable
fun BpmnDiagramCanvas(
    diagram: ParsedBpmnDiagram,
    selectedNodeId: String?,
    onSelectNode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sp = LocalSimplePointTheme.current
    val textMeasurer = rememberTextMeasurer()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var userZoom by remember(diagram) { mutableFloatStateOf(1f) }
    var panOffset by remember(diagram) { mutableStateOf(Offset.Zero) }

    val fitScale = remember(canvasSize, diagram) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) 1f
        else {
            val sx = canvasSize.width.toFloat() / diagram.contentWidth
            val sy = canvasSize.height.toFloat() / diagram.contentHeight
            min(sx, sy).coerceIn(0.35f, 1.6f)
        }
    }
    val effectiveScale = (fitScale * userZoom).coerceIn(0.25f, 3.5f)
    val baseOriginX = remember(canvasSize, diagram, effectiveScale) {
        (canvasSize.width - diagram.contentWidth * effectiveScale) / 2f - diagram.minX * effectiveScale
    }
    val baseOriginY = remember(canvasSize, diagram, effectiveScale) {
        (canvasSize.height - diagram.contentHeight * effectiveScale) / 2f - diagram.minY * effectiveScale
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Legend + Zoom toolbar (exact parity with PC ProcessStatusDiagram)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                LegendDot(Color(0xFF1677FF), "当前")
                LegendDot(Color(0xFF52C41A), "已完成")
                LegendDot(Color(0xFFFF4D4F), "驳回/异常")
                LegendDot(Color(0xFFBFBFBF), "未到达")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { userZoom = (userZoom - 0.2f).coerceIn(0.5f, 3f) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "缩小", modifier = Modifier.size(18.dp), tint = sp.onSurfaceVariantColor)
                }
                IconButton(
                    onClick = { userZoom = (userZoom + 0.2f).coerceIn(0.5f, 3f) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "放大", modifier = Modifier.size(18.dp), tint = sp.onSurfaceVariantColor)
                }
                IconButton(
                    onClick = {
                        userZoom = 1f
                        panOffset = Offset.Zero
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Outlined.CenterFocusWeak, contentDescription = "适配画布", modifier = Modifier.size(18.dp), tint = sp.primaryColor)
                }
            }
        }

        // Interactive BPMN Canvas Box
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(10.dp)),
            shape = RoundedCornerShape(10.dp),
            color = sp.surfaceColor,
            border = BorderStroke(1.dp, sp.outlineVariantColor)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(diagram) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            userZoom = (userZoom * zoom).coerceIn(0.5f, 3f)
                            panOffset += pan
                        }
                    }
                    .pointerInput(diagram, effectiveScale, baseOriginX, baseOriginY, panOffset) {
                        detectTapGestures { tap ->
                            val worldX = (tap.x - baseOriginX - panOffset.x) / effectiveScale
                            val worldY = (tap.y - baseOriginY - panOffset.y) / effectiveScale
                            val hit = diagram.nodes.firstOrNull { n ->
                                val pad = 12f
                                worldX in (n.x - pad)..(n.x + n.width + pad) &&
                                    worldY in (n.y - pad)..(n.y + n.height + pad)
                            }
                            if (hit != null) onSelectNode(hit.id)
                        }
                    }
            ) {
                val ox = baseOriginX + panOffset.x
                val oy = baseOriginY + panOffset.y
                fun mapPt(wx: Float, wy: Float) = Offset(ox + wx * effectiveScale, oy + wy * effectiveScale)

                // Subtle blueprint dot grid
                val gridStep = (28f * effectiveScale).coerceAtLeast(16f)
                val dotColor = sp.outlineVariantColor.copy(alpha = 0.35f)
                var gx = (ox % gridStep + gridStep) % gridStep
                while (gx < size.width) {
                    var gy = (oy % gridStep + gridStep) % gridStep
                    while (gy < size.height) {
                        drawCircle(dotColor, radius = 1.2f, center = Offset(gx, gy))
                        gy += gridStep
                    }
                    gx += gridStep
                }

                // 1. Draw sequence flows with arrows
                diagram.edges.forEach { edge ->
                    val pts = edge.waypoints.map { mapPt(it.x, it.y) }
                    if (pts.size < 2) return@forEach
                    val edgeColor = if (edge.traversed) Color(0xFF52C41A) else Color(0xFF94A3B8)
                    val strokeW = if (edge.traversed) 2.2f else 1.6f
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        pts.drop(1).forEach { p -> lineTo(p.x, p.y) }
                    }
                    drawPath(
                        path = path,
                        color = edgeColor,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Arrowhead on last segment
                    val p1 = pts[pts.lastIndex - 1]
                    val p2 = pts.last()
                    drawArrowHead(p1, p2, edgeColor, arrowLen = (9f * effectiveScale).coerceIn(6f, 13f))
                    // Optional edge label at midpoint
                    edge.name?.takeIf { it.isNotBlank() }?.let { lbl ->
                        val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)
                        val fontSp = (9.5f * effectiveScale).coerceIn(7f, 12f).sp
                        val layout = textMeasurer.measure(
                            text = lbl,
                            style = TextStyle(fontSize = fontSp, color = Color(0xFF475569), fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(maxWidth = (110f * effectiveScale).toInt().coerceAtLeast(40))
                        )
                        drawText(
                            textLayoutResult = layout,
                            topLeft = Offset(mid.x - layout.size.width / 2f, mid.y - layout.size.height - 2f)
                        )
                    }
                }

                // 2. Draw BPMN nodes
                diagram.nodes.forEach { node ->
                    val pal = paletteForStatus(node.status)
                    val isSelected = node.id == selectedNodeId
                    val tl = mapPt(node.x, node.y)
                    val w = node.width * effectiveScale
                    val h = node.height * effectiveScale
                    val center = Offset(tl.x + w / 2f, tl.y + h / 2f)

                    // Selection glow halo
                    if (isSelected) {
                        val haloPad = 5f
                        when (node.kind) {
                            BpmnNodeKind.START_EVENT, BpmnNodeKind.END_EVENT -> {
                                drawCircle(
                                    color = Color(0xFF1677FF).copy(alpha = 0.22f),
                                    radius = min(w, h) / 2f + haloPad,
                                    center = center
                                )
                            }
                            else -> {
                                drawRoundRect(
                                    color = Color(0xFF1677FF).copy(alpha = 0.2f),
                                    topLeft = Offset(tl.x - haloPad, tl.y - haloPad),
                                    size = Size(w + haloPad * 2, h + haloPad * 2),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }

                    when (node.kind) {
                        BpmnNodeKind.START_EVENT, BpmnNodeKind.END_EVENT -> {
                            val r = min(w, h) / 2f
                            drawCircle(color = pal.fill, radius = r, center = center)
                            drawCircle(
                                color = if (isSelected) Color(0xFF1677FF) else pal.border,
                                radius = r,
                                center = center,
                                style = Stroke(width = if (node.kind == BpmnNodeKind.END_EVENT) 3.4f else 2f)
                            )
                            if (node.kind == BpmnNodeKind.END_EVENT) {
                                drawCircle(color = pal.border, radius = r * 0.45f, center = center)
                            }
                            drawNodeBelowLabel(textMeasurer, node.name, center.x, tl.y + h + 3f, effectiveScale, pal.text)
                        }
                        BpmnNodeKind.GATEWAY_EXCLUSIVE, BpmnNodeKind.GATEWAY_PARALLEL, BpmnNodeKind.GATEWAY_INCLUSIVE -> {
                            val diamond = Path().apply {
                                moveTo(center.x, tl.y)
                                lineTo(tl.x + w, center.y)
                                lineTo(center.x, tl.y + h)
                                lineTo(tl.x, center.y)
                                close()
                            }
                            drawPath(diamond, color = pal.fill)
                            drawPath(
                                diamond,
                                color = if (isSelected) Color(0xFF1677FF) else pal.border,
                                style = Stroke(width = if (isSelected) 2.6f else 2f)
                            )
                            val marker = when (node.kind) {
                                BpmnNodeKind.GATEWAY_PARALLEL -> "+"
                                BpmnNodeKind.GATEWAY_INCLUSIVE -> "O"
                                else -> "×"
                            }
                            val mLayout = textMeasurer.measure(
                                text = marker,
                                style = TextStyle(
                                    fontSize = (14f * effectiveScale).coerceIn(10f, 18f).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pal.text
                                )
                            )
                            drawText(
                                mLayout,
                                topLeft = Offset(center.x - mLayout.size.width / 2f, center.y - mLayout.size.height / 2f)
                            )
                            drawNodeBelowLabel(textMeasurer, node.name, center.x, tl.y + h + 3f, effectiveScale, pal.text)
                        }
                        else -> {
                            val corner = CornerRadius((8f * effectiveScale).coerceIn(5f, 12f))
                            drawRoundRect(color = pal.fill, topLeft = tl, size = Size(w, h), cornerRadius = corner)
                            drawRoundRect(
                                color = if (isSelected) Color(0xFF1677FF) else pal.border,
                                topLeft = tl,
                                size = Size(w, h),
                                cornerRadius = corner,
                                style = Stroke(width = if (isSelected || node.status == "ACTIVE") 2.6f else 1.8f)
                            )
                            val fontSp = (11f * effectiveScale).coerceIn(8f, 14f).sp
                            val padPx = (6f * effectiveScale).coerceIn(3f, 10f)
                            val maxW = (w - padPx * 2).toInt().coerceAtLeast(20)
                            val maxH = (h - padPx * 2).toInt().coerceAtLeast(16)
                            val layout = textMeasurer.measure(
                                text = node.name,
                                style = TextStyle(
                                    fontSize = fontSp,
                                    fontWeight = if (node.status == "ACTIVE" || isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = pal.text,
                                    textAlign = TextAlign.Center
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                constraints = Constraints(maxWidth = maxW, maxHeight = maxH)
                            )
                            drawText(
                                textLayoutResult = layout,
                                topLeft = Offset(
                                    center.x - layout.size.width / 2f,
                                    center.y - layout.size.height / 2f
                                )
                            )
                        }
                    }
                }
            }
        }

        // Scrollable quick-selector chips for every BPMN node (exact mobile parity with PC node buttons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            diagram.nodes.forEach { node: BpmnNode ->
                val pal = paletteForStatus(node.status)
                FilterChip(
                    selected = node.id == selectedNodeId,
                    onClick = { onSelectNode(node.id) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(pal.dot)
                        )
                    },
                    label = {
                        Text(
                            text = node.name,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val sp = LocalSimplePointTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = sp.onSurfaceVariantColor, maxLines = 1)
    }
}

private fun DrawScope.drawArrowHead(from: Offset, to: Offset, color: Color, arrowLen: Float) {
    val angle = atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble())
    val spread = 0.45
    val pLeft = Offset(
        (to.x - arrowLen * cos(angle - spread)).toFloat(),
        (to.y - arrowLen * sin(angle - spread)).toFloat()
    )
    val pRight = Offset(
        (to.x - arrowLen * cos(angle + spread)).toFloat(),
        (to.y - arrowLen * sin(angle + spread)).toFloat()
    )
    val arrow = Path().apply {
        moveTo(to.x, to.y)
        lineTo(pLeft.x, pLeft.y)
        lineTo(pRight.x, pRight.y)
        close()
    }
    drawPath(arrow, color = color)
}

private fun DrawScope.drawNodeBelowLabel(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    centerX: Float,
    topY: Float,
    scale: Float,
    color: Color
) {
    if (text.isBlank()) return
    val fontSp = (9.5f * scale).coerceIn(7f, 12f).sp
    val layout = textMeasurer.measure(
        text = text,
        style = TextStyle(fontSize = fontSp, color = color, textAlign = TextAlign.Center),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = (110f * scale).toInt().coerceAtLeast(36))
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(centerX - layout.size.width / 2f, topY)
    )
}

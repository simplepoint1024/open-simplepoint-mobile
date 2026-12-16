package org.simplepoint.mobile.android.ui.media

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import java.io.ByteArrayOutputStream

/**
 * Native handwritten signature pad modal sheet that captures multi-stroke finger/stylus input and
 * exports a crisp 1024x480 white-background PNG ready for SimplePoint attachment upload.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignaturePadSheet(
    onDismiss: () -> Unit,
    onConfirmPngBytes: (ByteArray) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    val hasInk = strokes.isNotEmpty() || activeStroke.size >= 2

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sp.surfaceColor,
        shape = sp.modalShape,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = tr.formSignatureTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = sp.onSurfaceColor
            )
            Text(
                text = tr.formSignatureHint,
                style = MaterialTheme.typography.bodySmall,
                color = sp.onSurfaceVariantColor
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.2.dp, sp.outlineVariantColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    activeStroke = listOf(start)
                                },
                                onDragEnd = {
                                    if (activeStroke.size >= 2) {
                                        strokes.add(activeStroke)
                                    }
                                    activeStroke = emptyList()
                                },
                                onDragCancel = {
                                    activeStroke = emptyList()
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activeStroke = activeStroke + change.position
                                }
                            )
                        }
                ) {
                    if (!hasInk) {
                        Text(
                            text = tr.formSignatureTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFD0D5DD),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeStyle = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val allStrokes = if (activeStroke.size >= 2) strokes + listOf(activeStroke) else strokes
                        allStrokes.forEach { pts ->
                            if (pts.size < 2) return@forEach
                            val path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                for (i in 1 until pts.size) {
                                    lineTo(pts[i].x, pts[i].y)
                                }
                            }
                            drawPath(path = path, color = Color(0xFF111827), style = strokeStyle)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        activeStroke = emptyList()
                    },
                    enabled = hasInk,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(tr.formSignatureClear)
                }
                Button(
                    onClick = {
                        val allStrokes = if (activeStroke.size >= 2) strokes + listOf(activeStroke) else strokes.toList()
                        val bytes = renderSignaturePng(allStrokes, canvasSize.width, canvasSize.height)
                        onConfirmPngBytes(bytes)
                    },
                    enabled = hasInk,
                    shape = sp.buttonShape,
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(tr.formSignatureConfirm)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun renderSignaturePng(
    strokes: List<List<Offset>>,
    sourceWidth: Int,
    sourceHeight: Int
): ByteArray {
    val outWidth = 1024
    val outHeight = 480
    val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    canvas.drawColor(AndroidColor.WHITE)

    val scaleX = outWidth.toFloat() / sourceWidth.coerceAtLeast(1)
    val scaleY = outHeight.toFloat() / sourceHeight.coerceAtLeast(1)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(17, 24, 39)
        style = AndroidPaint.Style.STROKE
        strokeWidth = 8f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    strokes.forEach { pts ->
        if (pts.size < 2) return@forEach
        val path = AndroidPath().apply {
            moveTo(pts.first().x * scaleX, pts.first().y * scaleY)
            for (i in 1 until pts.size) {
                lineTo(pts[i].x * scaleX, pts[i].y * scaleY)
            }
        }
        canvas.drawPath(path, paint)
    }

    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
    bitmap.recycle()
    return out.toByteArray()
}

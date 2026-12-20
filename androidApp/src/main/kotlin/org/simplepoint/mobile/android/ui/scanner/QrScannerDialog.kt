package org.simplepoint.mobile.android.ui.scanner

import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.simplepoint.mobile.android.i18n.LocalMessageCatalog
import org.simplepoint.mobile.android.i18n.LocalMobileStrings
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme
import org.simplepoint.mobile.core.network.MobileErrorContext
import org.simplepoint.mobile.core.network.MobileErrorFormatter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen pure-open-source CameraX + ZXing QR & 1D/2D barcode scanner with zero Google Play
 * Services dependency (works identically on Huawei, Xiaomi, Samsung, OPPO, and global Android ROMs).
 */
@Composable
fun QrScannerDialog(
    title: String? = null,
    hint: String? = null,
    onDismiss: () -> Unit,
    onScanned: (String) -> Unit
) {
    val sp = LocalSimplePointTheme.current
    val tr = LocalMobileStrings.current
    val catalog = LocalMessageCatalog.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val delivered = remember { AtomicBoolean(false) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundProvider?.unbindAll() }
            runCatching { analysisExecutor.shutdown() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener(
                        {
                            runCatching {
                                val provider = providerFuture.get()
                                boundProvider = provider
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analysis = ImageAnalysis.Builder()
                                    .setResolutionSelector(
                                        ResolutionSelector.Builder()
                                            .setResolutionStrategy(
                                                ResolutionStrategy(
                                                    Size(1280, 720),
                                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                )
                                            )
                                            .build()
                                    )
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also {
                                        it.setAnalyzer(
                                            analysisExecutor,
                                            ZxingBarcodeAnalyzer { code ->
                                                if (delivered.compareAndSet(false, true)) {
                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                        runCatching { provider.unbindAll() }
                                                        onScanned(code)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                } else {
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                }
                                provider.unbindAll()
                                boundCamera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    selector,
                                    preview,
                                    analysis
                                )
                                cameraError = null
                            }.onFailure { ex ->
                                cameraError = MobileErrorFormatter.format(
                                    throwable = ex,
                                    catalog = catalog,
                                    context = MobileErrorContext.CAMERA
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx)
                    )
                    previewView
                }
            )

            // Dark translucent scrim with crisp rounded viewfinder cutout
            val accent = sp.primaryColor
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                drawRect(Color.Black.copy(alpha = 0.56f))
                val frameSide = (size.minDimension * 0.68f).coerceAtMost(280.dp.toPx())
                val left = (size.width - frameSide) / 2f
                val top = (size.height - frameSide) / 2f - 24.dp.toPx()
                val rect = Rect(left, top, left + frameSide, top + frameSide)
                val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = rect.topLeft,
                    size = rect.size,
                    cornerRadius = radius,
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = accent,
                    topLeft = rect.topLeft,
                    size = rect.size,
                    cornerRadius = radius,
                    style = Stroke(width = 2.5.dp.toPx())
                )
                // Horizontal laser indicator line
                drawLine(
                    color = accent.copy(alpha = 0.85f),
                    start = Offset(rect.left + 16.dp.toPx(), rect.center.y),
                    end = Offset(rect.right - 16.dp.toPx(), rect.center.y),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Top bar: Close + Title + Torch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = tr.close,
                            tint = Color.White
                        )
                    }
                }
                Text(
                    text = title ?: tr.scanQrTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                if (hasFlash) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.45f)
                    ) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                boundCamera?.cameraControl?.enableTorch(next)
                            }
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Outlined.FlashOff else Icons.Outlined.FlashOn,
                                contentDescription = if (torchEnabled) tr.scanQrTorchOff else tr.scanQrTorchOn,
                                tint = if (torchEnabled) Color(0xFFFFD54F) else Color.White
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }

            // Bottom hint text
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = cameraError ?: hint ?: tr.scanQrHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (cameraError != null) Color(0xFFFFB4AB) else Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private class ZxingBarcodeAnalyzer(
    private val onDecoded: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(
                    BarcodeFormat.QR_CODE,
                    BarcodeFormat.CODE_128,
                    BarcodeFormat.CODE_39,
                    BarcodeFormat.EAN_13,
                    BarcodeFormat.EAN_8,
                    BarcodeFormat.UPC_A,
                    BarcodeFormat.DATA_MATRIX,
                    BarcodeFormat.PDF_417
                ),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    override fun analyze(image: ImageProxy) {
        try {
            val yPlane = image.planes.firstOrNull() ?: return
            val buffer = yPlane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)
            val width = image.width
            val height = image.height
            val rowStride = yPlane.rowStride

            // Copy contiguous luminance bytes safely regardless of rowStride / trailing padding
            val expectedSize = width * height
            val yBytes = if (rowStride == width && data.size >= expectedSize) {
                data
            } else {
                ByteArray(expectedSize).also { out ->
                    for (row in 0 until height) {
                        val srcOffset = row * rowStride
                        val available = (data.size - srcOffset).coerceIn(0, width)
                        if (available > 0) {
                            System.arraycopy(data, srcOffset, out, row * width, available)
                        }
                    }
                }
            }

            val source = PlanarYUVLuminanceSource(
                yBytes, width, height,
                0, 0, width, height,
                false
            )
            val result = runCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))) }
                .getOrNull()
                ?: runCatching {
                    // Try rotated 90 degrees for vertical 1D barcodes
                    val rotated = ByteArray(yBytes.size)
                    for (y in 0 until height) {
                        for (x in 0 until width) {
                            rotated[x * height + height - y - 1] = yBytes[x + y * width]
                        }
                    }
                    val rotSource = PlanarYUVLuminanceSource(
                        rotated, height, width,
                        0, 0, height, width,
                        false
                    )
                    reader.decodeWithState(BinaryBitmap(HybridBinarizer(rotSource)))
                }.getOrNull()

            result?.text?.takeIf { it.isNotBlank() }?.let(onDecoded)
        } finally {
            reader.reset()
            image.close()
        }
    }
}

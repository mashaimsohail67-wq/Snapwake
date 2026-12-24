package com.example.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.EmberPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalTeal
import com.example.ui.theme.VoidBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class CameraCaptureMode {
    REFERENCE_CAPTURE,
    LIVE_VERIFY,
}

data class ReferenceCaptureResult(
    val filePath: String,
    val signatureEncoded: String,
    val capturedAtMillis: Long,
)

/**
 * Direct CameraX live-only viewfinder.
 * STRICT ANTI-CHEAT:
 * - Zero gallery, file picker, or Photo Picker UI or permissions.
 * - Live capture goes strictly to app-private filesDir (reference) or temporary cacheDir (verify, deleted immediately).
 * - Stamps real-time millisecond clock + random session nonce.
 */
@Composable
fun LiveCameraProofView(
    mode: CameraCaptureMode,
    targetLabel: String,
    referencePhotoPath: String? = null,
    referenceSignature: ImageSignature? = null,
    similarityThreshold: Float = 0.58f,
    allowManualFallback: Boolean = false,
    onReferenceCaptured: (ReferenceCaptureResult) -> Unit = {},
    onVerified: (VerificationResult) -> Unit = {},
    onVerificationFailed: (VerificationResult) -> Unit = {},
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<VerificationResult?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var liveClockText by remember { mutableStateOf("") }
    val sessionNonce = remember { UUID.randomUUID().toString().take(8).uppercase(Locale.US) }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm:ss.S", Locale.US)
        while (true) {
            liveClockText = fmt.format(Date())
            delay(100L)
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        }
    }

    val scanTransition = rememberInfiniteTransition(label = "scan")
    val scanProgress by scanTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scanY",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBackground),
    ) {
        // Strict Anti-Cheat Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Gallery disabled",
                    tint = SignalTeal,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (mode == CameraCaptureMode.REFERENCE_CAPTURE) {
                            "CAPTURE TARGET: ${targetLabel.uppercase(Locale.US)}"
                        } else {
                            "SNAP LIVE PROOF: ${targetLabel.uppercase(Locale.US)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "LIVE CAMERA ONLY • GALLERY DISABLED • #$sessionNonce",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalTeal,
                    )
                }
                if (onCancel != null) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("camera_cancel_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cancel camera",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (!hasCameraPermission || cameraError != null) {
            CameraUnavailableFallback(
                hasPermission = hasCameraPermission,
                errorMessage = cameraError,
                targetLabel = targetLabel,
                allowManualFallback = allowManualFallback,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onRetry = { cameraError = null },
                onManualFallbackPass = {
                    val now = System.currentTimeMillis()
                    if (mode == CameraCaptureMode.LIVE_VERIFY) {
                        onVerified(
                            VerificationResult(
                                passed = true,
                                overallScore = 1f,
                                colorScore = 1f,
                                structureScore = 1f,
                                hashScore = 1f,
                                brightnessOk = true,
                                isLensCovered = false,
                                capturedAtMillis = now,
                                reason = "Completed via Test Fallback Override (no camera).",
                            ),
                        )
                    } else {
                        onCancel?.invoke()
                    }
                },
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        // CameraX Live Viewfinder Box
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(
                    width = 1.5.dp,
                    color = when {
                        lastResult?.passed == true -> SignalTeal
                        lastResult?.passed == false -> AlertCrimson
                        else -> MaterialTheme.colorScheme.outline
                    },
                    shape = RoundedCornerShape(22.dp),
                ),
        ) {
            val previewView = remember {
                PreviewView(context).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }

            DisposableEffect(lensFacing, lifecycleOwner) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val executor = ContextCompat.getMainExecutor(context)
                var provider: ProcessCameraProvider? = null

                cameraProviderFuture.addListener(
                    {
                        runCatching {
                            provider = cameraProviderFuture.get()
                            val selector = CameraSelector.Builder()
                                .requireLensFacing(lensFacing)
                                .build()

                            if (provider?.hasCamera(selector) != true) {
                                cameraError = "No camera lens detected on this device."
                                return@runCatching
                            }

                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()

                            provider?.unbindAll()
                            boundCamera = provider?.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                preview,
                                capture,
                            )
                            imageCapture = capture
                            cameraError = null
                        }.onFailure { err ->
                            cameraError = err.message ?: "Unable to open hardware camera."
                        }
                    },
                    executor,
                )

                onDispose {
                    runCatching {
                        boundCamera?.cameraControl?.enableTorch(false)
                        provider?.unbindAll()
                    }
                }
            }

            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )

            // Viewfinder Reticle & Laser Scan Line
            Canvas(modifier = Modifier.fillMaxSize()) {
                val margin = 28.dp.toPx()
                val cornerLen = 30.dp.toPx()
                val stroke = 3.dp.toPx()
                val color = if (lastResult?.passed == false) AlertCrimson else SignalTeal

                // Top-left
                drawLine(color, Offset(margin, margin), Offset(margin + cornerLen, margin), stroke)
                drawLine(color, Offset(margin, margin), Offset(margin, margin + cornerLen), stroke)
                // Top-right
                drawLine(color, Offset(size.width - margin, margin), Offset(size.width - margin - cornerLen, margin), stroke)
                drawLine(color, Offset(size.width - margin, margin), Offset(size.width - margin, margin + cornerLen), stroke)
                // Bottom-left
                drawLine(color, Offset(margin, size.height - margin), Offset(margin + cornerLen, size.height - margin), stroke)
                drawLine(color, Offset(margin, size.height - margin), Offset(margin, size.height - margin - cornerLen), stroke)
                // Bottom-right
                drawLine(color, Offset(size.width - margin, size.height - margin), Offset(size.width - margin - cornerLen, size.height - margin), stroke)
                drawLine(color, Offset(size.width - margin, size.height - margin), Offset(size.width - margin, size.height - margin - cornerLen), stroke)

                if (isCapturing) {
                    val y = size.height * scanProgress
                    drawLine(
                        color = EmberPrimary,
                        start = Offset(margin, y),
                        end = Offset(size.width - margin, y),
                        strokeWidth = 3.dp.toPx(),
                    )
                }
            }

            // Live Timestamp Watermark Overlay (anti-cheat)
            Surface(
                color = VoidBackground.copy(alpha = 0.78f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AlertCrimson, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "LIVE $liveClockText",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }

            // Corner reference thumbnail when verifying
            if (mode == CameraCaptureMode.LIVE_VERIFY && referencePhotoPath != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidBackground.copy(alpha = 0.9f),
                    border = BorderStroke(1.5.dp, EmberPrimary),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .width(86.dp),
                ) {
                    Column {
                        AsyncImage(
                            model = File(referencePhotoPath),
                            contentDescription = "Reference target photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                        Text(
                            text = "MATCH THIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmberPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                        )
                    }
                }
            }

            // Lens & Flash Quick Controls inside viewfinder bottom
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            ) {
                Surface(
                    color = VoidBackground.copy(alpha = 0.72f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier.testTag("camera_flash_button"),
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            contentDescription = "Toggle flash",
                            tint = if (torchEnabled) EmberPrimary else Color.White,
                        )
                    }
                }
                Surface(
                    color = VoidBackground.copy(alpha = 0.72f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    IconButton(
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        },
                        modifier = Modifier.testTag("camera_switch_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White,
                        )
                    }
                }
            }

            if (isCapturing) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VoidBackground.copy(alpha = 0.45f)),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            CircularProgressIndicator(
                                color = EmberPrimary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (mode == CameraCaptureMode.REFERENCE_CAPTURE) {
                                    "Saving reference..."
                                } else {
                                    "Verifying live capture..."
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        }

        // Verification feedback banner if previous attempt failed
        lastResult?.let { result ->
            Surface(
                color = if (result.passed) SignalTeal.copy(alpha = 0.14f) else AlertCrimson.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, if (result.passed) SignalTeal else AlertCrimson),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Icon(
                        imageVector = if (result.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (result.passed) SignalTeal else AlertCrimson,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = result.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Color ${(result.colorScore * 100).toInt()}% • Structure ${(result.structureScore * 100).toInt()}% • Hash ${(result.hashScore * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Bottom Capture Controls (Giant groggy-friendly shutter button)
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Button(
                onClick = {
                    val capture = imageCapture ?: return@Button
                    if (isCapturing) return@Button
                    isCapturing = true
                    lastResult = null
                    val now = System.currentTimeMillis()
                    val outputFile = if (mode == CameraCaptureMode.REFERENCE_CAPTURE) {
                        val refDir = File(context.filesDir, "references").apply { mkdirs() }
                        File(refDir, "ref_$now.jpg")
                    } else {
                        File(context.cacheDir, "live_proof_$now.jpg")
                    }
                    val opts = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                    capture.takePicture(
                        opts,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                scope.launch {
                                    val liveSig = withContext(Dispatchers.Default) {
                                        ImageSimilarityAnalyzer.extractSignatureFromFile(outputFile)
                                    }
                                    if (liveSig == null) {
                                        isCapturing = false
                                        cameraError = "Failed to analyze captured frame."
                                        return@launch
                                    }
                                    if (mode == CameraCaptureMode.REFERENCE_CAPTURE) {
                                        isCapturing = false
                                        onReferenceCaptured(
                                            ReferenceCaptureResult(
                                                filePath = outputFile.absolutePath,
                                                signatureEncoded = liveSig.encode(),
                                                capturedAtMillis = now,
                                            ),
                                        )
                                    } else {
                                        // Delete temporary live capture immediately after extracting signature (anti-cheat)
                                        val result = if (referenceSignature != null) {
                                            ImageSimilarityAnalyzer.compare(
                                                reference = referenceSignature,
                                                live = liveSig,
                                                threshold = similarityThreshold,
                                                capturedAtMillis = now,
                                            )
                                        } else {
                                            // If no reference image was saved yet, still require non-covered live capture!
                                            val covered = liveSig.avgBrightness < 0.045f || liveSig.luminanceStdDev < 0.025f
                                            VerificationResult(
                                                passed = !covered,
                                                overallScore = if (covered) 0f else 1f,
                                                colorScore = if (covered) 0f else 1f,
                                                structureScore = if (covered) 0f else 1f,
                                                hashScore = if (covered) 0f else 1f,
                                                brightnessOk = !covered,
                                                isLensCovered = covered,
                                                capturedAtMillis = now,
                                                reason = if (covered) {
                                                    "Lens appears covered or pitch black! Turn on a light."
                                                } else {
                                                    "Live camera proof captured at ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(now))}."
                                                },
                                            )
                                        }
                                        withContext(Dispatchers.IO) {
                                            runCatching { outputFile.delete() }
                                        }
                                        isCapturing = false
                                        lastResult = result
                                        if (result.passed) {
                                            onVerified(result)
                                        } else {
                                            onVerificationFailed(result)
                                        }
                                    }
                                }
                            }

                            override fun onError(exc: ImageCaptureException) {
                                isCapturing = false
                                cameraError = "Capture failed: ${exc.message}"
                            }
                        },
                    )
                },
                enabled = !isCapturing && imageCapture != null,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == CameraCaptureMode.REFERENCE_CAPTURE) SignalTeal else EmberPrimary,
                    contentColor = VoidBackground,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("camera_shutter_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (mode == CameraCaptureMode.REFERENCE_CAPTURE) {
                        "SET REFERENCE PHOTO"
                    } else {
                        "SNAP & VERIFY NOW"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Test fallback link ONLY if explicitly enabled in Settings
        if (allowManualFallback && mode == CameraCaptureMode.LIVE_VERIFY) {
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onVerified(
                            VerificationResult(
                                passed = true,
                                overallScore = 1f,
                                colorScore = 1f,
                                structureScore = 1f,
                                hashScore = 1f,
                                brightnessOk = true,
                                isLensCovered = false,
                                capturedAtMillis = System.currentTimeMillis(),
                                reason = "Completed via Settings Test Override.",
                            ),
                        )
                    },
                    modifier = Modifier.testTag("camera_manual_fallback_button"),
                ) {
                    Text(
                        text = "Test Mode Override (Bypass Camera)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraUnavailableFallback(
    hasPermission: Boolean,
    errorMessage: String?,
    targetLabel: String,
    allowManualFallback: Boolean,
    onRequestPermission: () -> Unit,
    onRetry: () -> Unit,
    onManualFallbackPass: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = CircleShape,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.NoPhotography,
                    contentDescription = null,
                    tint = AlertCrimson,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (!hasPermission) "Camera Access Required" else "Camera Unavailable",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (!hasPermission) {
                "Anti-cheat Live Photo Proof opens your camera directly to capture \"$targetLabel\". Gallery uploads are permanently disabled."
            } else {
                errorMessage ?: "No working hardware camera was found. Testing without a physical camera requires enabling Test Fallback Override in Settings."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = if (!hasPermission) onRequestPermission else onRetry,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("camera_permission_retry_button"),
        ) {
            Icon(
                imageVector = if (!hasPermission) Icons.Filled.PhotoCamera else Icons.Filled.Refresh,
                contentDescription = null,
            )
            Spacer(Modifier.width(8.dp))
            Text(if (!hasPermission) "Grant Camera Permission" else "Retry Camera")
        }
        if (allowManualFallback) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onManualFallbackPass,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, EmberPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("camera_hardware_fallback_button"),
            ) {
                Text("Use Test Fallback Override", color = EmberPrimary)
            }
        }
    }
}

package com.framed.camera.ui.camera

import android.graphics.BitmapFactory
import android.view.ViewGroup
import androidx.camera.core.ImageCapture
import androidx.camera.extensions.ExtensionMode
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.framed.camera.camera.AspectRatioMode
import com.framed.camera.camera.CameraViewModel
import com.framed.camera.ui.theme.FilmAmber
import com.framed.camera.ui.theme.ReadyEmerald
import com.framed.camera.vision.CoachingCue
import com.framed.camera.vision.FramingMode
import java.io.File

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenFilmLab: (File) -> Unit,
    onError: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    var wasAligned by remember { mutableStateOf(false) }

    LaunchedEffect(state.isShutterReady) {
        if (state.isShutterReady && !wasAligned) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasAligned = state.isShutterReady
    }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        viewModel.startSensors()
        viewModel.bindCamera(lifecycleOwner, previewView) { error ->
            onError(error.message ?: "Camera could not be started")
        }
        onDispose {
            viewModel.stopSensors()
            viewModel.unbindCamera()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Aspect-ratio masked viewfinder centered on screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(state.aspectRatio.ratio)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(4.dp))
                .pointerInput(viewModel, state.minZoomRatio, state.maxZoomRatio) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) viewModel.zoomBy(zoom)
                    }
                }
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            PoseOverlayCanvas(poseGuide = state.selectedPoseGuide, compositionGrid = state.activeGrid)

            if (state.showGrid && state.selectedPoseGuide != com.framed.camera.vision.PoseGuide.RULE_OF_THIRDS) {
                PoseOverlayCanvas(poseGuide = com.framed.camera.vision.PoseGuide.RULE_OF_THIRDS)
            }

            FramingOverlay(
                framingMode = state.framingMode,
                detectedSubject = state.detectedSubjectBox,
                targetBox = state.targetFrameBox,
                isAligned = state.isShutterReady,
                focusPoint = state.focusPointNormalized,
                onTapToFocus = viewModel::onTapToFocus,
                onCustomBoxDrawn = viewModel::setCustomDrawBox
            )

            SpiritLevelHud(
                reading = state.spiritLevel,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.sceneInsight?.let { insight ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = state.compositionAi?.let { "${it.sceneName} • ${it.lightingTag} • ${it.compositionScore}% • ${it.recommendedGrid.label} • ${it.recommendedLens.focalMm}mm" } ?: "${insight.category} • ${(insight.confidence * 100).toInt()}%",
                            color = FilmAmber,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                Surface(
                    color = if (state.captureFormat == com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG) {
                        FilmAmber
                    } else {
                        Color.Black.copy(alpha = if (state.rawCaptureSupported) 0.65f else 0.35f)
                    },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable(enabled = state.rawCaptureSupported) {
                        viewModel.toggleCaptureFormat(lifecycleOwner, previewView)
                    }
                ) {
                    Text(
                        text = if (state.captureFormat == com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG) {
                            "RAW + JPEG"
                        } else {
                            "JPEG"
                        },
                        color = if (state.captureFormat == com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Aspect Ratio Cycle Chip
            val ratios = AspectRatioMode.entries
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.clickable {
                    val next = ratios[(state.aspectRatio.ordinal + 1) % ratios.size]
                    viewModel.setAspectRatio(next)
                }
            ) {
                Text(
                    text = state.aspectRatio.label,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val extLabel = if (
                    state.captureFormat == com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG
                ) {
                    "STD RAW"
                } else {
                    when (state.extensionMode) {
                        ExtensionMode.HDR -> "HDR"
                        ExtensionMode.NIGHT -> "NIGHT"
                        else -> "STD"
                    }
                }
                Surface(
                    color = if (state.extensionMode != ExtensionMode.NONE &&
                        state.captureFormat != com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG
                    ) FilmAmber else Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable(
                        enabled = state.captureFormat != com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG
                    ) {
                        viewModel.cycleExtensionMode(lifecycleOwner, previewView)
                    }
                ) {
                    Text(
                        text = extLabel,
                        color = if (state.extensionMode != ExtensionMode.NONE &&
                            state.captureFormat != com.framed.camera.camera.CaptureFormat.RAW_DNG_AND_JPEG
                        ) Color.Black else Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    color = if (state.rawSensorTuning) FilmAmber else Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.clickable {
                        viewModel.toggleRawSensorTuning(lifecycleOwner, previewView)
                    }
                ) {
                    Text(
                        text = if (state.rawSensorTuning) "RAW-TUNED" else "OEM",
                        color = if (state.rawSensorTuning) Color.Black else Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                IconButton(onClick = viewModel::cycleFlashMode) {
                    val flashIcon = when (state.flashMode) {
                        ImageCapture.FLASH_MODE_ON -> Icons.Default.FlashOn
                        ImageCapture.FLASH_MODE_OFF -> Icons.Default.FlashOff
                        else -> Icons.Default.FlashAuto
                    }
                    Icon(
                        imageVector = flashIcon,
                        contentDescription = "Flash Mode",
                        tint = if (state.flashMode == ImageCapture.FLASH_MODE_ON) FilmAmber else Color.White
                    )
                }
                IconButton(onClick = viewModel::cycleGridMode) {
                    Icon(
                        imageVector = Icons.Default.GridOn,
                        contentDescription = "Rule of Thirds Grid",
                        tint = if (state.showGrid) FilmAmber else Color.White
                    )
                }
                IconButton(onClick = viewModel::toggleManualSheet) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Manual Controls",
                        tint = if (state.manualExposure.isManual) FilmAmber else Color.White
                    )
                }
                IconButton(onClick = { viewModel.toggleLens(lifecycleOwner, previewView) }) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = "Switch Camera",
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom Controls & Live Guidance HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(visible = state.showManualSheet) {
                ManualControlsSheet(
                    state = state.manualExposure,
                    onUpdate = viewModel::updateManualExposure
                )
            }

            if (state.coachingCue != CoachingCue.Idle) {
                Surface(
                    color = if (state.isShutterReady) {
                        ReadyEmerald.copy(alpha = 0.9f)
                    } else {
                        Color.Black.copy(alpha = 0.72f)
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text(
                        text = if (state.isShutterReady) "● LOCKED — SHOOT!" else state.coachingCue.message,
                        color = if (state.isShutterReady) Color.Black else Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Quick Lens / Zoom Pills (Ultrawide, 1x, 2x, 5x based on device hardware)
            if (state.maxZoomRatio > state.minZoomRatio) {
                val zoomStops = buildList {
                    if (state.minZoomRatio < 0.9f) add(state.minZoomRatio)
                    add(1f)
                    if (state.maxZoomRatio >= 2f) add(2f)
                    if (state.maxZoomRatio >= 5f) add(5f)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    zoomStops.forEach { stop ->
                        val isSelected = kotlin.math.abs(state.zoomRatio - stop) < 0.15f
                        val label = if (stop < 1f) {
                            String.format(java.util.Locale.US, "%.1fx", stop)
                        } else {
                            "${stop.toInt()}x"
                        }
                        Surface(
                            color = if (isSelected) FilmAmber else Color.Black.copy(alpha = 0.6f),
                            shape = CircleShape,
                            modifier = Modifier.clickable { viewModel.setZoomRatio(stop) }
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // AI Coach & Pose Toggle Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoachModeChip(
                    label = "Auto-Frame",
                    icon = Icons.Default.AutoAwesome,
                    selected = state.framingMode == FramingMode.AUTO_FRAME,
                    onClick = {
                        val next = if (state.framingMode == FramingMode.AUTO_FRAME) {
                            FramingMode.OFF
                        } else {
                            FramingMode.AUTO_FRAME
                        }
                        viewModel.setFramingMode(next)
                    }
                )
                CoachModeChip(
                    label = "Draw Frame",
                    icon = Icons.Default.CropFree,
                    selected = state.framingMode == FramingMode.DRAW_FRAME,
                    onClick = {
                        val next = if (state.framingMode == FramingMode.DRAW_FRAME) {
                            FramingMode.OFF
                        } else {
                            FramingMode.DRAW_FRAME
                        }
                        viewModel.setFramingMode(next)
                    }
                )
                CoachModeChip(
                    label = "Auto-Zoom",
                    icon = Icons.Default.AutoAwesome,
                    selected = state.autoZoomEnabled,
                    onClick = viewModel::toggleAutoZoom
                )
                CoachModeChip(
                    label = state.selectedPoseGuide.label,
                    icon = Icons.Default.AccessibilityNew,
                    selected = state.selectedPoseGuide != com.framed.camera.vision.PoseGuide.NONE,
                    onClick = viewModel::cyclePoseGuide
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Shutter Row with Last-Captured Thumbnail Preview
            val shutterRingColor = if (state.isShutterReady) ReadyEmerald else Color.White
            val shutterCoreColor = if (state.isShutterReady) ReadyEmerald else Color.White
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                state.lastCapturedPath?.let { path ->
                    val thumb by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = path) {
                        value = withContext(Dispatchers.IO) {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                            BitmapFactory.decodeFile(path, opts)
                        }
                    }
                    val thumbnailBitmap = thumb
                    if (thumbnailBitmap != null) {
                        Image(
                            bitmap = thumbnailBitmap.asImageBitmap(),
                            contentDescription = "Last Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 24.dp)
                                .size(52.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                .clickable { onOpenFilmLab(File(path)) }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .border(4.dp, shutterRingColor, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(shutterCoreColor)
                        .clickable(enabled = !state.isCapturing) {
                            viewModel.capturePhoto { err ->
                                onError(err.message ?: "Capture failed")
                            }
                        }
                )
            }
        }
    }
}

@Composable
private fun CoachModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) FilmAmber else Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.Black else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (selected) Color.Black else Color.White,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

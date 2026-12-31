package com.framed.camera.camera

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.extensions.ExtensionMode
import com.framed.camera.vision.CoachingCue
import com.framed.camera.vision.FramingMode
import com.framed.camera.vision.NormalizedRect
import com.framed.camera.vision.CompositionGrid
import com.framed.camera.vision.PoseGuide
import com.framed.camera.vision.ai.CompositionAiResult
import com.framed.camera.vision.SceneInsight

enum class CaptureFormat {
    JPEG,
    RAW_DNG_AND_JPEG
}

data class ManualExposureState(
    val isManual: Boolean = false,
    val iso: Int = 400,
    val shutterSpeedNs: Long = 8_000_000L, // 1/125s
    val exposureCompensationIndex: Int = 0,
    val exposureCompensationRange: IntRange = -6..6
)

data class CameraUiState(
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_3_4,
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val flashMode: Int = ImageCapture.FLASH_MODE_AUTO,
    val rawSensorTuning: Boolean = false,
    val extensionMode: Int = ExtensionMode.HDR,
    val captureFormat: CaptureFormat = CaptureFormat.JPEG,
    val rawCaptureSupported: Boolean = false,
    val showGrid: Boolean = false,
    val lastCapturedPath: String? = null,
    val manualExposure: ManualExposureState = ManualExposureState(),
    val showManualSheet: Boolean = false,
    val spiritLevel: SpiritLevelReading = SpiritLevelReading(),
    val framingMode: FramingMode = FramingMode.OFF,
    val autoZoomEnabled: Boolean = false,
    val sceneInsight: SceneInsight? = null,
    val compositionAi: CompositionAiResult? = null,
    val activeGrid: CompositionGrid = CompositionGrid.NONE,
    val detectedSubjectBox: NormalizedRect? = null,
    val targetFrameBox: NormalizedRect? = null,
    val customDrawBox: NormalizedRect? = null,
    val coachingCue: CoachingCue = CoachingCue.Idle,
    val isShutterReady: Boolean = false,
    val selectedPoseGuide: PoseGuide = PoseGuide.NONE,
    val focusPointNormalized: Pair<Float, Float>? = null,
    val isCapturing: Boolean = false
)

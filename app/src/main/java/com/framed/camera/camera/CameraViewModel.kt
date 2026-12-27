package com.framed.camera.camera

import android.app.Application
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.extensions.ExtensionMode
import androidx.camera.view.PreviewView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import java.lang.ref.WeakReference
import com.framed.camera.vision.FramingCoachEngine
import com.framed.camera.vision.FramingMode
import com.framed.camera.vision.NormalizedRect
import com.framed.camera.vision.PoseGuide
import com.framed.camera.vision.SubjectAnalyzer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class CameraViewModel(application: Application) : AndroidViewModel(application) {
    private val spiritLevelSensor = SpiritLevelSensor(application)
    private val subjectAnalyzer = SubjectAnalyzer()
    private val cameraController = CameraController(application, subjectAnalyzer)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()
    private var lifecycleOwnerRef: WeakReference<LifecycleOwner>? = null
    private var previewViewRef: WeakReference<PreviewView>? = null
    private var cameraErrorHandler: (Throwable) -> Unit = {}
    private var cameraScreenActive = false

    init {
        viewModelScope.launch {
            spiritLevelSensor.reading.collect { level ->
                _uiState.update { state ->
                    val eval = FramingCoachEngine.evaluate(
                        mode = state.framingMode,
                        detectedSubject = state.detectedSubjectBox,
                        customTarget = state.customDrawBox,
                        isHorizonLevel = level.isLevel,
                        rollDegrees = level.rollDegrees
                    )
                    state.copy(
                        spiritLevel = level,
                        targetFrameBox = eval.targetBox,
                        coachingCue = eval.cue,
                        isShutterReady = eval.isAligned
                    )
                }
            }
        }

        viewModelScope.launch {
            subjectAnalyzer.primarySubject.collect { subject ->
                _uiState.update { state ->
                    val eval = FramingCoachEngine.evaluate(
                        mode = state.framingMode,
                        detectedSubject = subject,
                        customTarget = state.customDrawBox,
                        isHorizonLevel = state.spiritLevel.isLevel,
                        rollDegrees = state.spiritLevel.rollDegrees
                    )
                    // Lock-then-zoom: only adjust zoom/lens AFTER the frame is aligned/fixed
                    val nextZoom = if (state.autoZoomEnabled && eval.isAligned && subject != null && eval.targetBox != null && subject.area > 0.01f) {
                        val aiLensZoom = state.compositionAi?.recommendedLens?.zoomRatio
                        val desired = if (aiLensZoom != null) {
                            aiLensZoom.coerceIn(state.minZoomRatio, state.maxZoomRatio)
                        } else {
                            val scaleFactor = kotlin.math.sqrt(eval.targetBox.area / subject.area)
                            (state.zoomRatio * scaleFactor).coerceIn(state.minZoomRatio, state.maxZoomRatio)
                        }
                        val smoothed = state.zoomRatio + 0.18f * (desired - state.zoomRatio)
                        cameraController.setZoomRatio(smoothed)
                        smoothed
                    } else {
                        state.zoomRatio
                    }
                    state.copy(
                        detectedSubjectBox = subject,
                        targetFrameBox = eval.targetBox,
                        coachingCue = eval.cue,
                        isShutterReady = eval.isAligned,
                        zoomRatio = nextZoom
                    )
                }
            }
        }

        viewModelScope.launch {
            subjectAnalyzer.compositionAi.collect { result ->
                _uiState.update { it.copy(compositionAi = result) }
            }
        }

        viewModelScope.launch {
            subjectAnalyzer.sceneInsight.collect { insight ->
                val nextMode = if (insight?.category == "Low Light") {
                    ExtensionMode.NIGHT
                } else {
                    ExtensionMode.HDR
                }
                val changed = _uiState.value.extensionMode != nextMode
                _uiState.update { it.copy(sceneInsight = insight, extensionMode = nextMode) }
                if (changed) {
                    val owner = lifecycleOwnerRef?.get()
                    val preview = previewViewRef?.get()
                    if (cameraScreenActive && owner != null && preview != null) bindCamera(owner, preview)
                }
            }
        }
    }

    fun startSensors() = spiritLevelSensor.start()
    fun stopSensors() = spiritLevelSensor.stop()

    fun unbindCamera() {
        cameraScreenActive = false
        cameraErrorHandler = {}
        cameraController.unbindCamera()
    }

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onCameraError: ((Throwable) -> Unit)? = null
    ) {
        cameraScreenActive = true
        onCameraError?.let { cameraErrorHandler = it }
        lifecycleOwnerRef = WeakReference(lifecycleOwner)
        previewViewRef = WeakReference(previewView)
        val state = _uiState.value
        cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            lensFacing = state.lensFacing,
            flashMode = state.flashMode,
            rawSensorTuning = state.rawSensorTuning,
            extensionMode = state.extensionMode,
            captureFormat = state.captureFormat,
            manualExposure = state.manualExposure,
            onExposureRangeReady = { range ->
                _uiState.update {
                    it.copy(manualExposure = it.manualExposure.copy(exposureCompensationRange = range))
                }
            },
            onZoomRangeReady = { minZ, maxZ, curZ ->
                _uiState.update {
                    it.copy(minZoomRatio = minZ, maxZoomRatio = maxZ, zoomRatio = curZ)
                }
            },
            onRawCaptureSupportReady = { supported ->
                val shouldRestoreJpeg = !supported &&
                    _uiState.value.captureFormat == CaptureFormat.RAW_DNG_AND_JPEG
                _uiState.update { state ->
                    state.copy(
                        rawCaptureSupported = supported,
                        captureFormat = if (supported) state.captureFormat else CaptureFormat.JPEG
                    )
                }
                if (shouldRestoreJpeg) {
                    val owner = lifecycleOwnerRef?.get()
                    val preview = previewViewRef?.get()
                    if (cameraScreenActive && owner != null && preview != null) bindCamera(owner, preview)
                }
            },
            onCameraError = cameraErrorHandler
        )
    }

    fun cycleExtensionMode(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val next = when (_uiState.value.extensionMode) {
            ExtensionMode.NONE -> ExtensionMode.HDR
            ExtensionMode.HDR -> ExtensionMode.NIGHT
            else -> ExtensionMode.NONE
        }
        _uiState.update { it.copy(extensionMode = next) }
        bindCamera(lifecycleOwner, previewView)
    }

    fun applyAiRecommendation() {
        val ai = _uiState.value.compositionAi ?: return
        _uiState.update { it.copy(activeGrid = ai.recommendedGrid) }
        setZoomRatio(ai.recommendedLens.zoomRatio)
        if (!_uiState.value.manualExposure.isManual) {
            updateManualExposure { ev ->
                val clamped = ai.recommendedEvBias.coerceIn(ev.exposureCompensationRange.first, ev.exposureCompensationRange.last)
                ev.copy(exposureCompensationIndex = clamped)
            }
        }
    }

    fun cycleGridMode() {
        val modes = com.framed.camera.vision.CompositionGrid.entries
        val next = modes[(_uiState.value.activeGrid.ordinal + 1) % modes.size]
        _uiState.update { it.copy(activeGrid = next, showGrid = next != com.framed.camera.vision.CompositionGrid.NONE) }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleCaptureFormat(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val state = _uiState.value
        if (!state.rawCaptureSupported) return
        val next = if (state.captureFormat == CaptureFormat.JPEG) {
            CaptureFormat.RAW_DNG_AND_JPEG
        } else {
            CaptureFormat.JPEG
        }
        _uiState.update { it.copy(captureFormat = next) }
        bindCamera(lifecycleOwner, previewView)
    }

    fun toggleRawSensorTuning(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        _uiState.update { it.copy(rawSensorTuning = !it.rawSensorTuning) }
        bindCamera(lifecycleOwner, previewView)
    }

    fun toggleAutoZoom() {
        _uiState.update { it.copy(autoZoomEnabled = !it.autoZoomEnabled) }
    }

    fun setZoomRatio(ratio: Float) {
        val state = _uiState.value
        val clamped = ratio.coerceIn(state.minZoomRatio, state.maxZoomRatio)
        cameraController.setZoomRatio(clamped)
        _uiState.update { it.copy(zoomRatio = clamped) }
    }

    fun zoomBy(scaleFactor: Float) {
        if (scaleFactor.isFinite() && scaleFactor > 0f) {
            setZoomRatio(_uiState.value.zoomRatio * scaleFactor)
        }
    }

    fun cycleFlashMode() {
        val next = when (_uiState.value.flashMode) {
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
            else -> ImageCapture.FLASH_MODE_AUTO
        }
        cameraController.setFlashMode(next)
        _uiState.update { it.copy(flashMode = next) }
    }

    fun toggleLens(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val next = if (_uiState.value.lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        _uiState.update { it.copy(lensFacing = next) }
        bindCamera(lifecycleOwner, previewView)
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _uiState.update { it.copy(aspectRatio = mode) }
    }

    fun setFramingMode(mode: FramingMode) {
        _uiState.update { state ->
            val clearedCustom = if (mode == FramingMode.DRAW_FRAME) state.customDrawBox else null
            state.copy(framingMode = mode, customDrawBox = clearedCustom)
        }
    }

    fun setCustomDrawBox(box: NormalizedRect?) {
        _uiState.update { it.copy(customDrawBox = box, framingMode = FramingMode.DRAW_FRAME) }
    }

    fun cyclePoseGuide() {
        val guides = PoseGuide.entries.filter { it != PoseGuide.RULE_OF_THIRDS }
        val currentIndex = guides.indexOf(_uiState.value.selectedPoseGuide).coerceAtLeast(0)
        val next = guides[(currentIndex + 1) % guides.size]
        _uiState.update { it.copy(selectedPoseGuide = next) }
    }

    fun toggleManualSheet() {
        _uiState.update { it.copy(showManualSheet = !it.showManualSheet) }
    }

    fun updateManualExposure(transform: (ManualExposureState) -> ManualExposureState) {
        _uiState.update { state ->
            val updated = transform(state.manualExposure)
            cameraController.applyLiveExposure(updated)
            state.copy(manualExposure = updated)
        }
    }

    fun onTapToFocus(xPx: Float, yPx: Float, widthPx: Float, heightPx: Float) {
        cameraController.tapToFocus(xPx, yPx)
        val norm = (xPx / widthPx.coerceAtLeast(1f)) to (yPx / heightPx.coerceAtLeast(1f))
        _uiState.update { it.copy(focusPointNormalized = norm) }
        viewModelScope.launch {
            delay(1400)
            _uiState.update { it.copy(focusPointNormalized = null) }
        }
    }

    fun capturePhoto(onError: (Throwable) -> Unit) {
        if (_uiState.value.isCapturing) return
        _uiState.update { it.copy(isCapturing = true) }
        val state = _uiState.value
        cameraController.capturePhoto(
            aspectRatio = state.aspectRatio,
            lensFacing = state.lensFacing,
            captureFormat = state.captureFormat,
            onCaptured = { file ->
                _uiState.update { it.copy(isCapturing = false, lastCapturedPath = file.absolutePath) }
            },
            onError = { err ->
                _uiState.update { it.copy(isCapturing = false) }
                onError(err)
            }
        )
    }

    override fun onCleared() {
        super.onCleared()
        spiritLevelSensor.stop()
        cameraScreenActive = false
        subjectAnalyzer.close()
        cameraController.release()
    }
}

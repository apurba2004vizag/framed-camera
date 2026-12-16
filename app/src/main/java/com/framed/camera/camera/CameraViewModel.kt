package com.framed.camera.camera

import android.app.Application
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.view.PreviewView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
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
                    val nextZoom = if (state.autoZoomEnabled && subject != null && eval.targetBox != null && subject.area > 0.01f) {
                        val scaleFactor = kotlin.math.sqrt(eval.targetBox.area / subject.area)
                        val desired = (state.zoomRatio * scaleFactor).coerceIn(state.minZoomRatio, state.maxZoomRatio)
                        val smoothed = state.zoomRatio + 0.15f * (desired - state.zoomRatio)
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
            subjectAnalyzer.sceneInsight.collect { insight ->
                _uiState.update { it.copy(sceneInsight = insight) }
            }
        }
    }

    fun startSensors() = spiritLevelSensor.start()
    fun stopSensors() = spiritLevelSensor.stop()

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val state = _uiState.value
        cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            lensFacing = state.lensFacing,
            flashMode = state.flashMode,
            rawSensorTuning = state.rawSensorTuning,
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
            }
        )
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
        val guides = PoseGuide.entries
        val next = guides[(_uiState.value.selectedPoseGuide.ordinal + 1) % guides.size]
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

    fun capturePhoto(onCaptured: (File) -> Unit, onError: (Throwable) -> Unit) {
        if (_uiState.value.isCapturing) return
        _uiState.update { it.copy(isCapturing = true) }
        val state = _uiState.value
        cameraController.capturePhoto(
            aspectRatio = state.aspectRatio,
            lensFacing = state.lensFacing,
            onCaptured = { file ->
                _uiState.update { it.copy(isCapturing = false) }
                onCaptured(file)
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
        subjectAnalyzer.close()
        cameraController.release()
    }
}

package com.framed.camera.editor

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

class FilmLabViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(FilmLabUiState())
    val uiState: StateFlow<FilmLabUiState> = _uiState.asStateFlow()

    private var previewSourceBitmap: Bitmap? = null
    private var renderJob: Job? = null

    fun loadImage(filePath: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(sourcePath = filePath, isProcessing = true, exportMessage = null) }
            val file = File(filePath)
            val exif = withContext(Dispatchers.IO) { ExifMetadataReader.read(file) }
            val downscaled = withContext(Dispatchers.IO) { decodeSampledBitmap(filePath, 1080) }
            previewSourceBitmap?.recycle()
            previewSourceBitmap = downscaled
            _uiState.update { it.copy(exif = exif) }
            schedulePreviewRender()
        }
    }

    fun updateAdjustments(transform: (FilmAdjustments) -> FilmAdjustments) {
        _uiState.update { state ->
            state.copy(adjustments = transform(state.adjustments).clamped(), exportMessage = null)
        }
        schedulePreviewRender()
    }

    private fun schedulePreviewRender() {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            delay(40)
            val src = previewSourceBitmap ?: return@launch
            val state = _uiState.value
            _uiState.update { it.copy(isProcessing = true) }
            val rendered = withContext(Dispatchers.Default) {
                val graded = FilmProcessor.process(src, state.adjustments)
                val bordered = FrameBorderRenderer.render(
                    photo = graded,
                    style = state.adjustments.borderStyle,
                    exif = state.exif,
                    showDateStamp = state.adjustments.showDateStamp
                )
                graded.recycle()
                bordered
            }
            _uiState.update { it.copy(previewBitmap = rendered, isProcessing = false) }
        }
    }

    fun exportFullResolution() {
        val state = _uiState.value
        if (state.isExporting || state.sourcePath.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportMessage = null) }
            val message = withContext(Dispatchers.Default) {
                try {
                    val full = BitmapFactory.decodeFile(state.sourcePath)
                        ?: return@withContext "Failed to decode original image"
                    val graded = FilmProcessor.process(full, state.adjustments)
                    full.recycle()
                    val bordered = FrameBorderRenderer.render(
                        photo = graded,
                        style = state.adjustments.borderStyle,
                        exif = state.exif,
                        showDateStamp = state.adjustments.showDateStamp
                    )
                    graded.recycle()
                    MediaStoreExporter.saveJpegToGallery(getApplication(), bordered)
                    bordered.recycle()
                    "Saved to Pictures/Framed"
                } catch (t: Throwable) {
                    "Export failed: ${t.message ?: "Unknown error"}"
                }
            }
            _uiState.update { it.copy(isExporting = false, exportMessage = message) }
        }
    }

    private fun decodeSampledBitmap(path: String, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        val largest = maxOf(opts.outWidth, opts.outHeight)
        val sample = if (largest > maxDim) (largest.toFloat() / maxDim).roundToInt().coerceAtLeast(1) else 1
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    override fun onCleared() {
        super.onCleared()
        previewSourceBitmap?.recycle()
    }
}

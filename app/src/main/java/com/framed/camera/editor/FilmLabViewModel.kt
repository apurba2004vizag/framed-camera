package com.framed.camera.editor

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

class FilmLabViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(FilmLabUiState())
    val uiState: StateFlow<FilmLabUiState> = _uiState.asStateFlow()

    private val sourceMutex = Mutex()
    private var previewSourceBitmap: Bitmap? = null
    private var loadGeneration = 0
    private var renderGeneration = 0
    @Volatile
    private var cleared = false

    fun loadImage(filePath: String) {
        val generation = ++loadGeneration
        ++renderGeneration
        _uiState.update {
            it.copy(sourcePath = filePath, isProcessing = true, exportMessage = null)
        }
        viewModelScope.launch {
            try {
                val (exif, decoded) = withContext(Dispatchers.IO) {
                    val file = File(filePath)
                    ExifMetadataReader.read(file) to decodeSampledBitmap(filePath, 1080)
                }
                if (decoded == null) {
                    throw IllegalStateException("Failed to decode the selected photo")
                }
                if (cleared || generation != loadGeneration) {
                    decoded.recycle()
                    return@launch
                }
                sourceMutex.withLock {
                    if (cleared || generation != loadGeneration) {
                        decoded.recycle()
                        return@withLock
                    }
                    previewSourceBitmap?.recycle()
                    previewSourceBitmap = decoded
                }
                if (generation == loadGeneration && !cleared) {
                    _uiState.update { it.copy(exif = exif, isProcessing = false) }
                    schedulePreviewRender()
                }
            } catch (exception: Exception) {
                if (generation == loadGeneration && !cleared) {
                    _uiState.update {
                        it.copy(isProcessing = false, exportMessage = "Unable to load photo: ${exception.message ?: "Unknown error"}")
                    }
                }
            }
        }
    }

    fun updateAdjustments(transform: (FilmAdjustments) -> FilmAdjustments) {
        _uiState.update { state ->
            state.copy(adjustments = transform(state.adjustments).clamped(), exportMessage = null)
        }
        schedulePreviewRender()
    }

    private fun schedulePreviewRender() {
        val generation = ++renderGeneration
        viewModelScope.launch {
            delay(40)
            if (generation != renderGeneration || cleared) return@launch
            _uiState.update { it.copy(isProcessing = true) }
            try {
                val rendered = sourceMutex.withLock {
                    if (generation != renderGeneration || cleared) return@withLock null
                    val source = previewSourceBitmap ?: return@withLock null
                    val state = _uiState.value
                    withContext(Dispatchers.Default) {
                        var graded: Bitmap? = null
                        try {
                            graded = FilmProcessor.process(source, state.adjustments)
                            FrameBorderRenderer.render(
                                photo = graded,
                                style = state.adjustments.borderStyle,
                                exif = state.exif,
                                showDateStamp = state.adjustments.showDateStamp,
                                showExifText = state.adjustments.showExifText
                            )
                        } finally {
                            graded?.recycle()
                        }
                    }
                }
                if (rendered == null) return@launch
                if (generation != renderGeneration || cleared) {
                    rendered.recycle()
                    return@launch
                }
                var previous: Bitmap? = null
                _uiState.update {
                    previous = it.previewBitmap
                    it.copy(previewBitmap = rendered, isProcessing = false, exportMessage = null)
                }
                previous?.let { oldBitmap ->
                    viewModelScope.launch {
                        delay(PREVIEW_RELEASE_DELAY_MS)
                        if (_uiState.value.previewBitmap !== oldBitmap) oldBitmap.recycle()
                    }
                }
            } catch (exception: Exception) {
                if (generation == renderGeneration && !cleared) {
                    _uiState.update {
                        it.copy(isProcessing = false, exportMessage = "Preview failed: ${exception.message ?: "Unknown error"}")
                    }
                }
            } finally {
                if (cleared) {
                    sourceMutex.withLock {
                        previewSourceBitmap?.recycle()
                        previewSourceBitmap = null
                    }
                }
            }
        }
    }

    fun exportFullResolution() {
        val state = _uiState.value
        if (state.isExporting || state.sourcePath.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportMessage = null) }
            val message = withContext(Dispatchers.Default) {
                var full: Bitmap? = null
                var graded: Bitmap? = null
                var bordered: Bitmap? = null
                try {
                    full = BitmapFactory.decodeFile(state.sourcePath)
                        ?: throw IllegalStateException("Failed to decode original image")
                    graded = FilmProcessor.process(full, state.adjustments)
                    bordered = FrameBorderRenderer.render(
                        photo = graded,
                        style = state.adjustments.borderStyle,
                        exif = state.exif,
                        showDateStamp = state.adjustments.showDateStamp,
                        showExifText = state.adjustments.showExifText
                    )
                    MediaStoreExporter.saveJpegToGallery(getApplication(), bordered)
                    "Saved to Pictures/Framed"
                } catch (exception: Exception) {
                    "Export failed: ${exception.message ?: "Unknown error"}"
                } finally {
                    if (bordered !== graded) bordered?.recycle()
                    graded?.recycle()
                    full?.recycle()
                }
            }
            _uiState.update { it.copy(isExporting = false, exportMessage = message) }
        }
    }

    private fun decodeSampledBitmap(path: String, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        val largest = maxOf(opts.outWidth, opts.outHeight)
        val sample = if (largest > maxDim) {
            (largest.toFloat() / maxDim).roundToInt().coerceAtLeast(1)
        } else {
            1
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, decodeOpts)
    }

    override fun onCleared() {
        cleared = true
        if (sourceMutex.tryLock()) {
            previewSourceBitmap?.recycle()
            previewSourceBitmap = null
            sourceMutex.unlock()
        }
        _uiState.value.previewBitmap?.recycle()
        super.onCleared()
    }

    private companion object {
        const val PREVIEW_RELEASE_DELAY_MS = 500L
    }
}

package com.framed.camera.editor

import android.graphics.Bitmap

enum class BorderStyle(val label: String) {
    NONE("None"),
    GALLERY_WHITE("Gallery White"),
    PAPER("Warm Paper"),
    BLACK("Matte Black"),
    NEGATIVE("Negative"),
    SPECS("Specs Frame")
}

data class FilmAdjustments(
    val preset: FilmPreset = FilmPreset.PORTRA_400,
    val exposureEv: Float = 0f,       // -2.0f..2.0f
    val contrast: Float = 1.0f,       // 0.6f..1.5f
    val grain: Float = 0.2f,          // 0f..1f
    val halation: Float = 0.15f,      // 0f..1f
    val vignette: Float = 0.2f,       // 0f..1f
    val borderStyle: BorderStyle = BorderStyle.SPECS,
    val showDateStamp: Boolean = true,
    val showExifText: Boolean = true
) {
    fun clamped(): FilmAdjustments = copy(
        exposureEv = exposureEv.coerceIn(-2f, 2f),
        contrast = contrast.coerceIn(0.6f, 1.5f),
        grain = grain.coerceIn(0f, 1f),
        halation = halation.coerceIn(0f, 1f),
        vignette = vignette.coerceIn(0f, 1f)
    )
}

data class FilmLabUiState(
    val sourcePath: String = "",
    val exif: ExifMetadata = ExifMetadata(),
    val adjustments: FilmAdjustments = FilmAdjustments(),
    val previewBitmap: Bitmap? = null,
    val isProcessing: Boolean = false,
    val isExporting: Boolean = false,
    val exportMessage: String? = null
)

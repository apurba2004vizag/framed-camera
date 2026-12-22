package com.framed.camera.camera

import android.os.Build

enum class OnePlus13Lens(
    val label: String,
    val focalMm: Int,
    val zoomRatio: Float,
    val aperture: String,
    val sensorName: String
) {
    ULTRAWIDE("0.6x", 15, 0.6f, "f/2.0", "Samsung JN5 50MP"),
    MAIN("1x", 23, 1.0f, "f/1.6", "Sony LYT-808 50MP"),
    TELEPHOTO_3X("3x", 73, 3.0f, "f/2.6", "Sony LYT-600 50MP")
}

/**
 * Hardware profile tuned for OnePlus 13 (Snapdragon 8 Elite, Oryon CPU,
 * Adreno 830 GPU, Hexagon NPU, triple 50MP Hasselblad-tuned lenses).
 */
object OnePlus13Profile {
    const val PROFILE_NAME = "OP13 • SD8 Elite"
    val ZOOM_STOPS: List<Float> = listOf(0.6f, 1.0f, 2.0f, 3.0f, 6.0f)

    // Fast analysis cadence leveraging Snapdragon 8 Elite Oryon cores
    const val AI_LABEL_INTERVAL_FRAMES = 2
    const val CV_GRID_SAMPLE_STEP = 16

    fun isOnePlus13Device(model: String = Build.MODEL): Boolean {
        val m = model.uppercase()
        return m.contains("CPH2653") ||
            m.contains("CPH2649") ||
            m.contains("PJZ110") ||
            m.contains("ONEPLUS 13")
    }
}
package com.framed.camera.camera

/**
 * Supported viewfinder and export aspect ratios (width : height in portrait).
 */
enum class AspectRatioMode(val label: String, val ratio: Float) {
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_4_5("4:5", 4f / 5f),
    RATIO_1_1("1:1", 1f),
    RATIO_9_16("9:16", 9f / 16f)
}

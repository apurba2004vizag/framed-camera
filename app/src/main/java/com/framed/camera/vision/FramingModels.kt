package com.framed.camera.vision

/**
 * Normalized rectangle in [0f..1f] viewfinder space.
 */
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val area: Float get() = width * height

    fun clamped(): NormalizedRect {
        val l = left.coerceIn(0f, 1f)
        val t = top.coerceIn(0f, 1f)
        val r = right.coerceIn(l, 1f)
        val b = bottom.coerceIn(t, 1f)
        return NormalizedRect(l, t, r, b)
    }
}

enum class FramingMode {
    OFF,
    AUTO_FRAME,
    DRAW_FRAME
}

enum class CompositionGrid(val label: String) {
    NONE("No Grid"),
    RULE_OF_THIRDS("Thirds"),
    GOLDEN_RATIO("Golden Φ"),
    CENTER_SYMMETRY("Symmetry"),
    DIAGONAL("Diagonal"),
    LEADING_LINES("Leading")
}

sealed class CoachingCue(val message: String, val isReady: Boolean = false) {
    data object Idle : CoachingCue("")
    data object Searching : CoachingCue("Scanning for subject...")
    data object DrawPrompt : CoachingCue("Drag on screen to set target frame")
    data class Guidance(val text: String, val ready: Boolean = false) : CoachingCue(text, ready)
}

enum class PoseGuide(val label: String) {
    NONE("No Pose"),
    PORTRAIT("Portrait"),
    WAIST_UP("Waist-Up"),
    FULL_BODY("Full Body"),
    STREET("Street"),
    COUPLE("Couple"),
    RULE_OF_THIRDS("Thirds Grid")
}
package com.framed.camera.vision.ai

import com.framed.camera.camera.OnePlus13Lens
import com.framed.camera.editor.FilmPreset
import com.framed.camera.vision.CompositionGrid
import com.framed.camera.vision.NormalizedRect
import com.framed.camera.vision.SceneInsight
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Low-level image signals extracted directly from the live camera Y-plane (YUV_420_888).
 */
data class FrameSignals(
    val meanLuminance: Float = 0.5f,      // 0..1
    val highlightClipRatio: Float = 0f,   // 0..1
    val edgeEnergy: Float = 0.25f,        // 0..1 normalized gradient density
    val horizontalSymmetry: Float = 0.5f, // 0..1 (1 = mirror symmetric)
    val verticalSymmetry: Float = 0.5f    // 0..1
)

/**
 * Output of the custom on-device OnePlus 13 Composition AI engine.
 */
data class CompositionAiResult(
    val sceneName: String,
    val compositionScore: Int, // 0..100
    val recommendedGrid: CompositionGrid,
    val recommendedLens: OnePlus13Lens,
    val recommendedPreset: FilmPreset,
    val suggestedTargetBox: NormalizedRect?,
    val tip: String
)

/**
 * Custom multi-signal computer vision & composition engine tuned for
 * OnePlus 13 (15mm JN5 ultrawide, 23mm LYT-808 main, 73mm LYT-600 3x periscope).
 */
object CompositionAiEngine {
    const val PHI = 0.618f
    const val INV_PHI = 0.382f

    fun extractYPlaneSignals(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int,
        step: Int = 16
    ): FrameSignals {
        if (width <= step * 2 || height <= step * 2 || yBytes.isEmpty()) {
            return FrameSignals()
        }
        var sumLuma = 0L
        var clipped = 0
        var total = 0
        var edgeSum = 0.0
        var symDiffSum = 0.0
        var symCount = 0

        val maxRow = height - step
        val maxCol = width - step
        var y = step
        while (y < maxRow) {
            val rowOff = y * rowStride
            var x = step
            while (x < maxCol) {
                val idx = rowOff + x
                val idxR = rowOff + x + step
                val idxD = (y + step) * rowStride + x
                if (idxR < yBytes.size && idxD < yBytes.size) {
                    val luma = yBytes[idx].toInt() and 0xFF
                    val lumaR = yBytes[idxR].toInt() and 0xFF
                    val lumaD = yBytes[idxD].toInt() and 0xFF
                    sumLuma += luma
                    if (luma >= 248) clipped++
                    edgeSum += abs(luma - lumaR) + abs(luma - lumaD)
                    total++

                    if (x < width / 2) {
                        val mirrorX = width - 1 - x
                        val mirrorIdx = rowOff + mirrorX
                        if (mirrorIdx in yBytes.indices) {
                            val mirrorLuma = yBytes[mirrorIdx].toInt() and 0xFF
                            symDiffSum += abs(luma - mirrorLuma)
                            symCount++
                        }
                    }
                }
                x += step
            }
            y += step
        }

        if (total == 0) return FrameSignals()
        val meanLuma = (sumLuma.toFloat() / total) / 255f
        val clipRatio = clipped.toFloat() / total
        val edgeEnergy = ((edgeSum / total) / 120.0).toFloat().coerceIn(0f, 1f)
        val hSym = if (symCount > 0) {
            (1.0 - (symDiffSum / symCount) / 180.0).toFloat().coerceIn(0f, 1f)
        } else {
            0.5f
        }
        return FrameSignals(
            meanLuminance = meanLuma,
            highlightClipRatio = clipRatio,
            edgeEnergy = edgeEnergy,
            horizontalSymmetry = hSym,
            verticalSymmetry = 0.5f
        )
    }

    fun evaluate(
        signals: FrameSignals,
        sceneInsight: SceneInsight?,
        subjectBox: NormalizedRect?
    ): CompositionAiResult {
        val cat = sceneInsight?.category?.lowercase().orEmpty()
        val isLowLight = signals.meanLuminance < 0.28f || cat.contains("low light")
        val isPortrait = cat.contains("portrait") || cat.contains("person")
        val isArchitecture = cat.contains("architecture") || cat.contains("building")
        val isNature = cat.contains("nature") || cat.contains("sky")
        val isFood = cat.contains("food") || cat.contains("macro")
        val isHighSymmetry = signals.horizontalSymmetry >= 0.78f

        val sceneName = when {
            isLowLight -> "Low Light"
            isPortrait -> "Portrait"
            isArchitecture && isHighSymmetry -> "Symmetry Arch"
            isArchitecture -> "Architecture"
            isFood -> "Food / Macro"
            isNature -> "Landscape"
            isHighSymmetry -> "Symmetric"
            else -> sceneInsight?.category ?: "Balanced"
        }

        val grid = when {
            isHighSymmetry && (isArchitecture || subjectBox == null || abs(subjectBox.centerX - 0.5f) < 0.1f) ->
                CompositionGrid.CENTER_SYMMETRY
            isPortrait -> CompositionGrid.GOLDEN_RATIO
            isArchitecture -> CompositionGrid.LEADING_LINES
            signals.edgeEnergy > 0.45f && !isPortrait -> CompositionGrid.DIAGONAL
            else -> CompositionGrid.RULE_OF_THIRDS
        }

        val lens = when {
            isPortrait && subjectBox != null && subjectBox.area < 0.35f -> OnePlus13Lens.TELEPHOTO_3X
            isPortrait -> OnePlus13Lens.MAIN
            isArchitecture && signals.edgeEnergy > 0.38f -> OnePlus13Lens.ULTRAWIDE
            isNature && subjectBox == null -> OnePlus13Lens.ULTRAWIDE
            isFood -> OnePlus13Lens.TELEPHOTO_3X
            else -> OnePlus13Lens.MAIN
        }

        val preset = when {
            isLowLight -> FilmPreset.CINESTILL_800T
            isPortrait -> FilmPreset.PORTRA_400
            isArchitecture -> FilmPreset.KODACHROME_64
            isNature -> FilmPreset.FUJI_PRO_400H
            else -> sceneInsight?.recommendedPreset ?: FilmPreset.PORTRA_400
        }

        val targetBox = subjectBox?.let { computeTargetForGrid(it, grid) }
        val score = computeScore(signals, subjectBox, grid)

        val tip = when {
            signals.highlightClipRatio > 0.08f -> "Highlights hot — pull EV down"
            isLowLight -> "23mm LYT-808 f/1.6 ideal for night"
            lens == OnePlus13Lens.TELEPHOTO_3X -> "Try 73mm 3x for compression"
            lens == OnePlus13Lens.ULTRAWIDE -> "Try 15mm 0.6x for dramatic scale"
            grid == CompositionGrid.CENTER_SYMMETRY -> "Align center axis for symmetry"
            grid == CompositionGrid.GOLDEN_RATIO -> "Place eyes on Φ (${(INV_PHI * 100).toInt()}%) line"
            else -> "Align subject with ${grid.label} guide"
        }

        return CompositionAiResult(
            sceneName = sceneName,
            compositionScore = score,
            recommendedGrid = grid,
            recommendedLens = lens,
            recommendedPreset = preset,
            suggestedTargetBox = targetBox,
            tip = tip
        )
    }

    fun computeTargetForGrid(subject: NormalizedRect, grid: CompositionGrid): NormalizedRect {
        val w = subject.width.coerceIn(0.26f, 0.58f)
        val h = subject.height.coerceIn(0.30f, 0.66f)
        val (ax, ay) = when (grid) {
            CompositionGrid.GOLDEN_RATIO -> {
                val x = if (subject.centerX < 0.5f) INV_PHI else PHI
                x to (INV_PHI + h * 0.14f)
            }
            CompositionGrid.CENTER_SYMMETRY -> 0.5f to 0.5f
            else -> {
                val x = when {
                    subject.centerX < 0.42f -> 1f / 3f
                    subject.centerX > 0.58f -> 2f / 3f
                    else -> 0.5f
                }
                x to ((1f / 3f) + h * 0.16f)
            }
        }
        return NormalizedRect(ax - w / 2f, ay - h / 2f, ax + w / 2f, ay + h / 2f).clamped()
    }

    private fun computeScore(
        signals: FrameSignals,
        subject: NormalizedRect?,
        grid: CompositionGrid
    ): Int {
        var score = 62f
        // Exposure balance bonus
        val lumaDist = abs(signals.meanLuminance - 0.5f)
        score += ((0.45f - lumaDist).coerceAtLeast(0f) * 35f)
        // Highlight protection penalty
        score -= (signals.highlightClipRatio * 40f).coerceAtMost(20f)
        // Symmetry bonus when in symmetry mode
        if (grid == CompositionGrid.CENTER_SYMMETRY) {
            score += signals.horizontalSymmetry * 16f
        }
        // Subject placement alignment bonus
        if (subject != null) {
            val target = computeTargetForGrid(subject, grid)
            val dist = abs(subject.centerX - target.centerX) + abs(subject.centerY - target.centerY)
            score += ((0.30f - dist).coerceAtLeast(0f) * 55f)
        }
        return score.roundToInt().coerceIn(0, 100)
    }
}
package com.framed.camera.vision.ai

import com.framed.camera.camera.OnePlus13Lens
import com.framed.camera.editor.FilmPreset
import com.framed.camera.vision.CompositionGrid
import com.framed.camera.vision.NormalizedRect
import com.framed.camera.vision.SceneInsight
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Rich multi-metric CV signals extracted from the live camera Y-plane (YUV_420_888).
 */
data class FrameSignals(
    val meanLuminance: Float = 0.5f,      // 0..1
    val lumaStdDev: Float = 0.2f,         // 0..0.5 dynamic range spread
    val highlightClipRatio: Float = 0f,   // 0..1 pixels >= 248
    val shadowCrushRatio: Float = 0f,     // 0..1 pixels <= 12
    val edgeEnergy: Float = 0.25f,        // 0..1 normalized gradient density
    val horizontalSymmetry: Float = 0.5f, // 0..1 (1 = mirror symmetric)
    val verticalSymmetry: Float = 0.5f,   // 0..1
    val saliencyX: Float = 0.5f,          // 0..1 edge-weighted center of mass X
    val saliencyY: Float = 0.5f,          // 0..1 edge-weighted center of mass Y
    val quadrantBalance: Float = 0.5f     // 0..1 left-right visual weight balance
)

/**
 * Output of the OnePlus 13 Composition AI v2 engine.
 */
data class CompositionAiResult(
    val sceneName: String,
    val lightingTag: String,
    val compositionScore: Int, // 0..100
    val recommendedGrid: CompositionGrid,
    val recommendedLens: OnePlus13Lens,
    val recommendedPreset: FilmPreset,
    val recommendedEvBias: Int,
    val suggestedTargetBox: NormalizedRect?,
    val tip: String
)

/**
 * Temporal smoother so live AI HUD scores and grid/lens recommendations never flicker.
 */
class CompositionAiSmoother(private val alpha: Float = 0.30f) {
    private var smoothedScore: Float? = null
    private var lastResult: CompositionAiResult? = null
    private var candidateGrid: CompositionGrid? = null
    private var candidateGridCount = 0

    fun smooth(raw: CompositionAiResult): CompositionAiResult {
        val prevScore = smoothedScore
        val nextScore = if (prevScore == null) {
            raw.compositionScore.toFloat()
        } else {
            prevScore + alpha * (raw.compositionScore - prevScore)
        }
        smoothedScore = nextScore

        val prev = lastResult
        val stableGrid = if (prev == null || prev.recommendedGrid == raw.recommendedGrid) {
            candidateGrid = null
            candidateGridCount = 0
            raw.recommendedGrid
        } else {
            if (candidateGrid == raw.recommendedGrid) {
                candidateGridCount++
            } else {
                candidateGrid = raw.recommendedGrid
                candidateGridCount = 1
            }
            if (candidateGridCount >= 3) {
                candidateGrid = null
                candidateGridCount = 0
                raw.recommendedGrid
            } else {
                prev.recommendedGrid
            }
        }

        val stabilized = raw.copy(
            compositionScore = nextScore.roundToInt().coerceIn(0, 100),
            recommendedGrid = stableGrid
        )
        lastResult = stabilized
        return stabilized
    }

    fun reset() {
        smoothedScore = null
        lastResult = null
        candidateGrid = null
        candidateGridCount = 0
    }
}

/**
 * Custom on-device multi-signal CV & composition engine (v2) tuned for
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
        var sumLuma = 0.0
        var sumLumaSq = 0.0
        var clipped = 0
        var crushed = 0
        var total = 0
        var edgeSum = 0.0
        var symDiffSum = 0.0
        var symCount = 0
        var weightedX = 0.0
        var weightedY = 0.0
        var leftEdge = 0.0
        var rightEdge = 0.0

        val maxRow = height - step
        val maxCol = width - step
        var y = step
        while (y < maxRow) {
            val rowOff = y * rowStride
            val normY = y.toDouble() / height
            var x = step
            while (x < maxCol) {
                val idx = rowOff + x
                val idxR = rowOff + x + step
                val idxD = (y + step) * rowStride + x
                if (idxR < yBytes.size && idxD < yBytes.size) {
                    val luma = (yBytes[idx].toInt() and 0xFF)
                    val lumaN = luma / 255.0
                    val lumaR = (yBytes[idxR].toInt() and 0xFF)
                    val lumaD = (yBytes[idxD].toInt() and 0xFF)
                    val grad = (abs(luma - lumaR) + abs(luma - lumaD)).toDouble()

                    sumLuma += lumaN
                    sumLumaSq += lumaN * lumaN
                    if (luma >= 248) clipped++
                    if (luma <= 12) crushed++
                    edgeSum += grad
                    weightedX += grad * (x.toDouble() / width)
                    weightedY += grad * normY
                    if (x < width / 2) {
                        leftEdge += grad
                        val mirrorIdx = rowOff + (width - 1 - x)
                        if (mirrorIdx in yBytes.indices) {
                            symDiffSum += abs(luma - (yBytes[mirrorIdx].toInt() and 0xFF))
                            symCount++
                        }
                    } else {
                        rightEdge += grad
                    }
                    total++
                }
                x += step
            }
            y += step
        }

        if (total == 0) return FrameSignals()
        val mean = (sumLuma / total).toFloat()
        val variance = ((sumLumaSq / total) - (mean * mean)).coerceAtLeast(0.0)
        val stdDev = sqrt(variance).toFloat().coerceIn(0f, 0.5f)
        val clipRatio = clipped.toFloat() / total
        val crushRatio = crushed.toFloat() / total
        val edgeEnergy = ((edgeSum / total) / 120.0).toFloat().coerceIn(0f, 1f)
        val hSym = if (symCount > 0) {
            (1.0 - (symDiffSum / symCount) / 180.0).toFloat().coerceIn(0f, 1f)
        } else 0.5f
        val salX = if (edgeSum > 1.0) (weightedX / edgeSum).toFloat().coerceIn(0f, 1f) else 0.5f
        val salY = if (edgeSum > 1.0) (weightedY / edgeSum).toFloat().coerceIn(0f, 1f) else 0.5f
        val totalLR = leftEdge + rightEdge
        val balance = if (totalLR > 1.0) {
            (1.0 - abs(leftEdge - rightEdge) / totalLR).toFloat().coerceIn(0f, 1f)
        } else 0.5f

        return FrameSignals(
            meanLuminance = mean,
            lumaStdDev = stdDev,
            highlightClipRatio = clipRatio,
            shadowCrushRatio = crushRatio,
            edgeEnergy = edgeEnergy,
            horizontalSymmetry = hSym,
            verticalSymmetry = 0.5f,
            saliencyX = salX,
            saliencyY = salY,
            quadrantBalance = balance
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

        val lightingTag = when {
            signals.highlightClipRatio > 0.08f -> "Highlights Hot"
            signals.shadowCrushRatio > 0.22f && isLowLight -> "Deep Shadows"
            signals.lumaStdDev > 0.26f -> "High Contrast"
            isLowLight -> "Low Key"
            else -> "Balanced DR"
        }

        val recommendedEvBias = when {
            signals.highlightClipRatio > 0.14f -> -2
            signals.highlightClipRatio > 0.06f -> -1
            signals.shadowCrushRatio > 0.28f && signals.meanLuminance < 0.30f -> 1
            else -> 0
        }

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
            isArchitecture && signals.lumaStdDev > 0.26f -> FilmPreset.ILFORD_HP5
            isArchitecture -> FilmPreset.KODACHROME_64
            isNature -> FilmPreset.FUJI_PRO_400H
            else -> sceneInsight?.recommendedPreset ?: FilmPreset.PORTRA_400
        }

        val targetBox = subjectBox?.let { computeTargetForGrid(it, grid) }
        val score = computeScore(signals, subjectBox, grid)

        val tip = when {
            recommendedEvBias < 0 -> "Highlights hot — pull EV ${recommendedEvBias}"
            recommendedEvBias > 0 -> "Shadows crushed — lift EV +${recommendedEvBias}"
            isLowLight -> "23mm LYT-808 f/1.6 ideal for night"
            lens == OnePlus13Lens.TELEPHOTO_3X -> "Try 73mm 3x for compression"
            lens == OnePlus13Lens.ULTRAWIDE -> "Try 15mm 0.6x for dramatic scale"
            grid == CompositionGrid.CENTER_SYMMETRY -> "Align center axis for symmetry"
            grid == CompositionGrid.GOLDEN_RATIO -> "Place eyes on Φ (${(INV_PHI * 100).toInt()}%) line"
            else -> "Align subject with ${grid.label} guide"
        }

        return CompositionAiResult(
            sceneName = sceneName,
            lightingTag = lightingTag,
            compositionScore = score,
            recommendedGrid = grid,
            recommendedLens = lens,
            recommendedPreset = preset,
            recommendedEvBias = recommendedEvBias,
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

    fun nearestPowerPointDistance(x: Float, y: Float, grid: CompositionGrid): Float {
        val points = when (grid) {
            CompositionGrid.GOLDEN_RATIO -> listOf(
                INV_PHI to INV_PHI, PHI to INV_PHI,
                INV_PHI to PHI, PHI to PHI
            )
            CompositionGrid.CENTER_SYMMETRY -> listOf(0.5f to 0.5f)
            else -> listOf(
                1f / 3f to 1f / 3f, 2f / 3f to 1f / 3f,
                1f / 3f to 2f / 3f, 2f / 3f to 2f / 3f
            )
        }
        return points.minOf { (px, py) -> hypot(x - px, y - py) }
    }

    private fun computeScore(
        signals: FrameSignals,
        subject: NormalizedRect?,
        grid: CompositionGrid
    ): Int {
        var score = 58f
        // Exposure balance bonus
        val lumaDist = abs(signals.meanLuminance - 0.5f)
        score += ((0.45f - lumaDist).coerceAtLeast(0f) * 28f)
        // Dynamic range clipping/crush penalties
        score -= (signals.highlightClipRatio * 45f).coerceAtMost(22f)
        score -= (signals.shadowCrushRatio * 20f).coerceAtMost(12f)
        // Visual balance bonus
        score += signals.quadrantBalance * 8f
        // Symmetry bonus when in symmetry mode
        if (grid == CompositionGrid.CENTER_SYMMETRY) {
            score += signals.horizontalSymmetry * 14f
        }
        // Subject (or saliency center-of-mass) alignment to nearest power point
        val fx = subject?.centerX ?: signals.saliencyX
        val fy = subject?.centerY ?: signals.saliencyY
        val ppDist = nearestPowerPointDistance(fx, fy, grid)
        score += ((0.28f - ppDist).coerceAtLeast(0f) * 60f)

        return score.roundToInt().coerceIn(0, 100)
    }
}
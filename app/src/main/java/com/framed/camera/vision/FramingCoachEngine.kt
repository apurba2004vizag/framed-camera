package com.framed.camera.vision

import kotlin.math.abs

data class FramingEvaluation(
    val targetBox: NormalizedRect?,
    val cue: CoachingCue,
    val isAligned: Boolean
)

/**
 * Computes Rule-of-Thirds target frames and live directional guidance cues
 * for both Auto-Frame and Draw-Frame modes.
 */
object FramingCoachEngine {
    private const val CENTER_TOLERANCE = 0.065f
    private const val SCALE_MIN_RATIO = 0.72f
    private const val SCALE_MAX_RATIO = 1.38f

    fun evaluate(
        mode: FramingMode,
        detectedSubject: NormalizedRect?,
        customTarget: NormalizedRect?,
        isHorizonLevel: Boolean,
        rollDegrees: Float
    ): FramingEvaluation {
        return when (mode) {
            FramingMode.OFF -> FramingEvaluation(
                targetBox = null,
                cue = CoachingCue.Idle,
                isAligned = false
            )

            FramingMode.AUTO_FRAME -> {
                val subject = detectedSubject ?: return FramingEvaluation(
                    targetBox = null,
                    cue = CoachingCue.Searching,
                    isAligned = false
                )
                val target = computeRuleOfThirdsTarget(subject)
                evaluateAlignment(
                    current = subject,
                    target = target,
                    isHorizonLevel = isHorizonLevel,
                    rollDegrees = rollDegrees
                )
            }

            FramingMode.DRAW_FRAME -> {
                val target = customTarget ?: return FramingEvaluation(
                    targetBox = null,
                    cue = CoachingCue.DrawPrompt,
                    isAligned = false
                )
                val subject = detectedSubject ?: return FramingEvaluation(
                    targetBox = target,
                    cue = CoachingCue.Searching,
                    isAligned = false
                )
                evaluateAlignment(
                    current = subject,
                    target = target,
                    isHorizonLevel = isHorizonLevel,
                    rollDegrees = rollDegrees
                )
            }
        }
    }

    /**
     * Places the ideal target box so the subject's upper-third rests near a Rule-of-Thirds
     * power point (x = 0.5 or 1/3 / 2/3, y = 1/3) with balanced headroom.
     */
    fun computeRuleOfThirdsTarget(subject: NormalizedRect): NormalizedRect {
        val idealW = subject.width.coerceIn(0.28f, 0.58f)
        val idealH = subject.height.coerceIn(0.32f, 0.65f)

        val anchorX = when {
            subject.centerX < 0.42f -> 1f / 3f
            subject.centerX > 0.58f -> 2f / 3f
            else -> 0.5f
        }
        // Keep subject's upper third near y = 1/3 line for natural portrait/editorial headroom
        val anchorCenterY = (1f / 3f) + (idealH * 0.16f)

        return NormalizedRect(
            left = anchorX - idealW / 2f,
            top = anchorCenterY - idealH / 2f,
            right = anchorX + idealW / 2f,
            bottom = anchorCenterY + idealH / 2f
        ).clamped()
    }

    private fun evaluateAlignment(
        current: NormalizedRect,
        target: NormalizedRect,
        isHorizonLevel: Boolean,
        rollDegrees: Float
    ): FramingEvaluation {
        if (!isHorizonLevel) {
            val tiltDir = if (rollDegrees > 0) "Level Horizon (Tilt Left)" else "Level Horizon (Tilt Right)"
            return FramingEvaluation(
                targetBox = target,
                cue = CoachingCue.Guidance(tiltDir, ready = false),
                isAligned = false
            )
        }

        val dx = target.centerX - current.centerX
        val dy = target.centerY - current.centerY
        val areaRatio = if (target.area > 0f) current.area / target.area else 1f

        val cueText = when {
            abs(dx) > CENTER_TOLERANCE -> if (dx > 0f) "Move Left" else "Move Right"
            abs(dy) > CENTER_TOLERANCE -> if (dy > 0f) "Tilt Down" else "Tilt Up"
            areaRatio > SCALE_MAX_RATIO -> "Step Back"
            areaRatio < SCALE_MIN_RATIO -> "Move Closer"
            else -> null
        }

        return if (cueText == null) {
            FramingEvaluation(
                targetBox = target,
                cue = CoachingCue.Guidance("Aligned — Ready", ready = true),
                isAligned = true
            )
        } else {
            FramingEvaluation(
                targetBox = target,
                cue = CoachingCue.Guidance(cueText, ready = false),
                isAligned = false
            )
        }
    }
}

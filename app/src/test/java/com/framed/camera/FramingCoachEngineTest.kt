package com.framed.camera.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FramingCoachEngineTest {

    @Test
    fun `off mode returns idle cue and not aligned`() {
        val eval = FramingCoachEngine.evaluate(
            mode = FramingMode.OFF,
            detectedSubject = NormalizedRect(0.2f, 0.2f, 0.6f, 0.7f),
            customTarget = null,
            isHorizonLevel = true,
            rollDegrees = 0f
        )
        assertNull(eval.targetBox)
        assertEquals(CoachingCue.Idle, eval.cue)
        assertFalse(eval.isAligned)
    }

    @Test
    fun `auto frame returns searching when no subject detected`() {
        val eval = FramingCoachEngine.evaluate(
            mode = FramingMode.AUTO_FRAME,
            detectedSubject = null,
            customTarget = null,
            isHorizonLevel = true,
            rollDegrees = 0f
        )
        assertEquals(CoachingCue.Searching, eval.cue)
        assertFalse(eval.isAligned)
    }

    @Test
    fun `horizon tilt takes priority over directional cues`() {
        val subject = NormalizedRect(0.35f, 0.25f, 0.65f, 0.75f)
        val eval = FramingCoachEngine.evaluate(
            mode = FramingMode.AUTO_FRAME,
            detectedSubject = subject,
            customTarget = null,
            isHorizonLevel = false,
            rollDegrees = 5.2f
        )
        assertFalse(eval.isAligned)
        assertTrue(eval.cue.message.contains("Level Horizon"))
    }

    @Test
    fun `draw frame aligns when subject matches custom box and horizon is level`() {
        val box = NormalizedRect(0.30f, 0.20f, 0.70f, 0.70f)
        val eval = FramingCoachEngine.evaluate(
            mode = FramingMode.DRAW_FRAME,
            detectedSubject = box,
            customTarget = box,
            isHorizonLevel = true,
            rollDegrees = 0.4f
        )
        assertNotNull(eval.targetBox)
        assertTrue(eval.isAligned)
        assertTrue(eval.cue.isReady)
    }

    @Test
    fun `draw frame prompts move left when subject is left of target`() {
        val target = NormalizedRect(0.40f, 0.25f, 0.75f, 0.75f)
        val subject = NormalizedRect(0.10f, 0.25f, 0.45f, 0.75f)
        val eval = FramingCoachEngine.evaluate(
            mode = FramingMode.DRAW_FRAME,
            detectedSubject = subject,
            customTarget = target,
            isHorizonLevel = true,
            rollDegrees = 0f
        )
        assertFalse(eval.isAligned)
        assertEquals("Move Left", eval.cue.message)
    }
}

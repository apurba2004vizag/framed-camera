package com.framed.camera.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiritLevelMathTest {

    @Test
    fun `horizon is level within threshold`() {
        assertTrue(SpiritLevelMath.isHorizonLevel(0f))
        assertTrue(SpiritLevelMath.isHorizonLevel(1.4f))
        assertTrue(SpiritLevelMath.isHorizonLevel(-1.5f))
    }

    @Test
    fun `horizon is not level beyond threshold`() {
        assertFalse(SpiritLevelMath.isHorizonLevel(1.6f))
        assertFalse(SpiritLevelMath.isHorizonLevel(-3.0f))
    }

    @Test
    fun `lowPass smooths sudden spikes`() {
        val prev = floatArrayOf(0f, 0f, 9.8f)
        val curr = floatArrayOf(10f, 0f, 9.8f)
        val filtered = SpiritLevelMath.lowPass(prev, curr)
        assertEquals(1.5f, filtered[0], 0.01f)
    }
}

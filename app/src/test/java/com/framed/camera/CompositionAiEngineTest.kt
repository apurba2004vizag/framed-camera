package com.framed.camera.vision.ai

import com.framed.camera.camera.OnePlus13Lens
import com.framed.camera.camera.OnePlus13Profile
import com.framed.camera.editor.FilmPreset
import com.framed.camera.vision.CompositionGrid
import com.framed.camera.vision.NormalizedRect
import com.framed.camera.vision.PoseGuide
import com.framed.camera.vision.SceneInsight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompositionAiEngineTest {

    @Test
    fun `portrait selects golden ratio and 73mm telephoto when subject is smaller`() {
        val signals = FrameSignals(meanLuminance = 0.52f, edgeEnergy = 0.25f, horizontalSymmetry = 0.45f)
        val insight = SceneInsight("Portrait", 0.92f, FilmPreset.PORTRA_400, PoseGuide.PORTRAIT)
        val subject = NormalizedRect(0.32f, 0.22f, 0.68f, 0.62f)

        val result = CompositionAiEngine.evaluate(signals, insight, subject)
        assertEquals(CompositionGrid.GOLDEN_RATIO, result.recommendedGrid)
        assertEquals(OnePlus13Lens.TELEPHOTO_3X, result.recommendedLens)
        assertTrue(result.compositionScore in 0..100)
    }

    @Test
    fun `symmetric architecture selects center symmetry grid and ultrawide on high edge energy`() {
        val signals = FrameSignals(meanLuminance = 0.5f, edgeEnergy = 0.55f, horizontalSymmetry = 0.88f)
        val insight = SceneInsight("Architecture", 0.89f, FilmPreset.KODACHROME_64, PoseGuide.RULE_OF_THIRDS)

        val result = CompositionAiEngine.evaluate(signals, insight, null)
        assertEquals(CompositionGrid.CENTER_SYMMETRY, result.recommendedGrid)
        assertEquals(OnePlus13Lens.ULTRAWIDE, result.recommendedLens)
    }

    @Test
    fun `hot highlights recommend negative EV bias`() {
        val signals = FrameSignals(meanLuminance = 0.72f, highlightClipRatio = 0.16f)
        val result = CompositionAiEngine.evaluate(signals, null, null)
        assertEquals("Highlights Hot", result.lightingTag)
        assertEquals(-2, result.recommendedEvBias)
    }

    @Test
    fun `low light selects CineStill 800T and detects deep shadows`() {
        val signals = FrameSignals(meanLuminance = 0.16f, shadowCrushRatio = 0.35f)
        val result = CompositionAiEngine.evaluate(signals, null, null)
        assertEquals("Low Light", result.sceneName)
        assertEquals(FilmPreset.CINESTILL_800T, result.recommendedPreset)
        assertEquals(1, result.recommendedEvBias)
    }

    @Test
    fun `smoother prevents single-frame grid flicker`() {
        val smoother = CompositionAiSmoother()
        val r1 = CompositionAiResult("Balanced", "Balanced DR", 80, CompositionGrid.RULE_OF_THIRDS, OnePlus13Lens.MAIN, FilmPreset.PORTRA_400, 0, null, "")
        val r2 = r1.copy(recommendedGrid = CompositionGrid.DIAGONAL, compositionScore = 60)

        assertEquals(CompositionGrid.RULE_OF_THIRDS, smoother.smooth(r1).recommendedGrid)
        assertEquals(CompositionGrid.RULE_OF_THIRDS, smoother.smooth(r2).recommendedGrid)
        assertEquals(CompositionGrid.RULE_OF_THIRDS, smoother.smooth(r2).recommendedGrid)
        assertEquals(CompositionGrid.DIAGONAL, smoother.smooth(r2).recommendedGrid)
    }

    @Test
    fun `detects OnePlus 13 model identifiers`() {
        assertTrue(OnePlus13Profile.isOnePlus13Device("CPH2653"))
        assertTrue(OnePlus13Profile.isOnePlus13Device("PJZ110"))
    }
}
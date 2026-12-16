package com.framed.camera.vision

import com.framed.camera.editor.FilmPreset
import com.google.mlkit.vision.label.ImageLabel

data class SceneInsight(
    val category: String,
    val confidence: Float,
    val recommendedPreset: FilmPreset,
    val recommendedPose: PoseGuide
)

/**
 * Maps on-device ML Kit ImageLabeling results into photography scene insights
 * with recommended film stocks and pose guides.
 */
object SceneAdvisor {
    fun analyzeLabels(labels: List<ImageLabel>): SceneInsight? {
        val top = labels.maxByOrNull { it.confidence } ?: return null
        if (top.confidence < 0.55f) return null

        val text = top.text.lowercase()
        return when {
            text.contains("person") || text.contains("face") || text.contains("smile") || text.contains("portrait") ->
                SceneInsight("Portrait", top.confidence, FilmPreset.PORTRA_400, PoseGuide.PORTRAIT)

            text.contains("night") || text.contains("neon") || text.contains("dark") || text.contains("evening") ->
                SceneInsight("Low Light", top.confidence, FilmPreset.CINESTILL_800T, PoseGuide.NONE)

            text.contains("building") || text.contains("architecture") || text.contains("city") || text.contains("street") ->
                SceneInsight("Architecture", top.confidence, FilmPreset.KODACHROME_64, PoseGuide.RULE_OF_THIRDS)

            text.contains("plant") || text.contains("flower") || text.contains("tree") || text.contains("nature") || text.contains("sky") ->
                SceneInsight("Nature", top.confidence, FilmPreset.FUJI_PRO_400H, PoseGuide.RULE_OF_THIRDS)

            text.contains("food") || text.contains("dish") || text.contains("coffee") || text.contains("meal") ->
                SceneInsight("Food / Macro", top.confidence, FilmPreset.PORTRA_400, PoseGuide.RULE_OF_THIRDS)

            else ->
                SceneInsight(top.text, top.confidence, FilmPreset.NATURAL, PoseGuide.RULE_OF_THIRDS)
        }
    }
}

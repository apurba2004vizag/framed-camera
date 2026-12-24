package com.framed.camera.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.framed.camera.ui.theme.FilmAmber
import com.framed.camera.vision.CompositionGrid
import com.framed.camera.vision.PoseGuide
import com.framed.camera.vision.PoseOverlayCatalog

@Composable
fun PoseOverlayCanvas(
    poseGuide: PoseGuide,
    compositionGrid: CompositionGrid = CompositionGrid.NONE,
    modifier: Modifier = Modifier
) {
    if (poseGuide == PoseGuide.NONE && compositionGrid == CompositionGrid.NONE) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(
            width = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
        )
        val guideColor = Color.White.copy(alpha = 0.55f)

        when (poseGuide) {
            PoseGuide.NONE -> Unit
            PoseGuide.PORTRAIT -> drawPath(PoseOverlayCatalog.buildPortraitPath(w, h), guideColor, style = stroke)
            PoseGuide.WAIST_UP -> drawPath(PoseOverlayCatalog.buildWaistUpPath(w, h), guideColor, style = stroke)
            PoseGuide.FULL_BODY -> drawPath(PoseOverlayCatalog.buildFullBodyPath(w, h), guideColor, style = stroke)
            PoseGuide.STREET -> drawPath(PoseOverlayCatalog.buildStreetPath(w, h), guideColor, style = stroke)
            PoseGuide.COUPLE -> drawPath(PoseOverlayCatalog.buildCouplePath(w, h), guideColor, style = stroke)
            PoseGuide.RULE_OF_THIRDS -> {
                PoseOverlayCatalog.thirdLines(w, h).forEach { (start, end) ->
                    drawLine(Color.White.copy(alpha = 0.35f), start, end, strokeWidth = 1.5f)
                }
            }
        }

        val gridColor = if (compositionGrid == CompositionGrid.GOLDEN_RATIO || compositionGrid == CompositionGrid.LEADING_LINES) {
            FilmAmber.copy(alpha = 0.5f)
        } else {
            Color.White.copy(alpha = 0.4f)
        }

        val gridLines = when (compositionGrid) {
            CompositionGrid.NONE -> emptyList()
            CompositionGrid.RULE_OF_THIRDS -> PoseOverlayCatalog.thirdLines(w, h)
            CompositionGrid.GOLDEN_RATIO -> PoseOverlayCatalog.goldenRatioLines(w, h)
            CompositionGrid.CENTER_SYMMETRY -> PoseOverlayCatalog.symmetryLines(w, h)
            CompositionGrid.DIAGONAL -> PoseOverlayCatalog.diagonalLines(w, h)
            CompositionGrid.LEADING_LINES -> PoseOverlayCatalog.leadingLines(w, h)
        }
        gridLines.forEach { (start, end) ->
            drawLine(gridColor, start, end, strokeWidth = 1.8f)
        }
    }
}
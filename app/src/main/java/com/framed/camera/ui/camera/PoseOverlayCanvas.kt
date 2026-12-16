package com.framed.camera.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.framed.camera.vision.PoseGuide
import com.framed.camera.vision.PoseOverlayCatalog

@Composable
fun PoseOverlayCanvas(
    poseGuide: PoseGuide,
    modifier: Modifier = Modifier
) {
    if (poseGuide == PoseGuide.NONE) return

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
            PoseGuide.PORTRAIT -> drawPath(
                path = PoseOverlayCatalog.buildPortraitPath(w, h),
                color = guideColor,
                style = stroke
            )

            PoseGuide.WAIST_UP -> drawPath(
                path = PoseOverlayCatalog.buildWaistUpPath(w, h),
                color = guideColor,
                style = stroke
            )

            PoseGuide.FULL_BODY -> drawPath(
                path = PoseOverlayCatalog.buildFullBodyPath(w, h),
                color = guideColor,
                style = stroke
            )

            PoseGuide.STREET -> drawPath(
                path = PoseOverlayCatalog.buildStreetPath(w, h),
                color = guideColor,
                style = stroke
            )

            PoseGuide.COUPLE -> drawPath(
                path = PoseOverlayCatalog.buildCouplePath(w, h),
                color = guideColor,
                style = stroke
            )

            PoseGuide.RULE_OF_THIRDS -> {
                PoseOverlayCatalog.thirdLines(w, h).forEach { (start, end) ->
                    drawLine(
                        color = Color.White.copy(alpha = 0.35f),
                        start = start,
                        end = end,
                        strokeWidth = 1.5f
                    )
                }
            }
        }
    }
}

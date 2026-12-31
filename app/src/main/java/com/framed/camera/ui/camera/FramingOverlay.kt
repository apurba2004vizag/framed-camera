package com.framed.camera.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.framed.camera.ui.theme.FilmAmber
import com.framed.camera.ui.theme.ReadyEmerald
import com.framed.camera.vision.FramingMode
import com.framed.camera.vision.NormalizedRect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private val RainbowColors = listOf(
    Color(0xFFFF3B6B),
    Color(0xFFFF9F1C),
    Color(0xFFFFE600),
    Color(0xFF22E58B),
    Color(0xFF38BDF8),
    Color(0xFFA855F7)
)
private val GuideYellow = Color(0xFFFFE600)

@Composable
fun FramingOverlay(
    framingMode: FramingMode,
    detectedSubject: NormalizedRect?,
    targetBox: NormalizedRect?,
    isAligned: Boolean,
    focusPoint: Pair<Float, Float>?,
    onTapToFocus: (xPx: Float, yPx: Float, widthPx: Float, heightPx: Float) -> Unit,
    onCustomBoxDrawn: (NormalizedRect) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(framingMode) {
                if (framingMode == FramingMode.DRAW_FRAME) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragStart = offset
                            dragCurrent = offset
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragCurrent = change.position
                        },
                        onDragEnd = {
                            val s = dragStart
                            val e = dragCurrent
                            if (s != null && e != null && size.width > 0 && size.height > 0) {
                                val norm = NormalizedRect(
                                    left = min(s.x, e.x) / size.width,
                                    top = min(s.y, e.y) / size.height,
                                    right = max(s.x, e.x) / size.width,
                                    bottom = max(s.y, e.y) / size.height
                                ).clamped()
                                if (norm.width > 0.08f && norm.height > 0.08f) {
                                    onCustomBoxDrawn(norm)
                                }
                            }
                            dragStart = null
                            dragCurrent = null
                        },
                        onDragCancel = {
                            dragStart = null
                            dragCurrent = null
                        }
                    )
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    onTapToFocus(offset.x, offset.y, size.width.toFloat(), size.height.toFloat())
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val viewCenter = Offset(w / 2f, h / 2f)

        val activeBox = when (framingMode) { FramingMode.AUTO_FRAME -> detectedSubject; FramingMode.DRAW_FRAME -> targetBox; FramingMode.OFF -> null }
        if (activeBox != null) {
            val topLeft = Offset(activeBox.left * w, activeBox.top * h)
            val boxSize = Size(activeBox.width * w, activeBox.height * h)
            val boxCenter = Offset(activeBox.centerX * w, activeBox.centerY * h)
            val corner = CornerRadius(24f, 24f)

            if (isAligned) {
                // Solid glowing emerald locked frame
                drawRoundRect(
                    color = ReadyEmerald.copy(alpha = 0.28f),
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = corner,
                    style = Stroke(width = 16f)
                )
                drawRoundRect(
                    color = ReadyEmerald,
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = corner,
                    style = Stroke(width = 6f)
                )
                drawCircle(color = ReadyEmerald.copy(alpha = 0.25f), radius = 26f, center = viewCenter)
                drawCircle(color = ReadyEmerald, radius = 9f, center = viewCenter)
            } else {
                // Solid glowing rainbow gradient box
                val rainbowBrush = Brush.linearGradient(
                    colors = RainbowColors,
                    start = topLeft,
                    end = Offset(topLeft.x + boxSize.width, topLeft.y + boxSize.height)
                )
                drawRoundRect(
                    brush = rainbowBrush,
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = corner,
                    style = Stroke(width = 14f),
                    alpha = 0.30f
                )
                drawRoundRect(
                    brush = rainbowBrush,
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = corner,
                    style = Stroke(width = 5.5f)
                )

                // Dotted yellow guiding line from viewfinder center -> target box center
                drawLine(
                    color = GuideYellow,
                    start = viewCenter,
                    end = boxCenter,
                    strokeWidth = 5f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )

                // Target dot inside rainbow box
                drawCircle(color = GuideYellow.copy(alpha = 0.28f), radius = 14f, center = boxCenter)
                drawCircle(color = GuideYellow, radius = 6f, center = boxCenter)

                // Center viewfinder crosshair reticle
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 20f,
                    center = viewCenter,
                    style = Stroke(width = 2.5f)
                )
                drawLine(Color.White, Offset(viewCenter.x - 30f, viewCenter.y), Offset(viewCenter.x - 12f, viewCenter.y), strokeWidth = 2.5f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(viewCenter.x + 12f, viewCenter.y), Offset(viewCenter.x + 30f, viewCenter.y), strokeWidth = 2.5f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(viewCenter.x, viewCenter.y - 30f), Offset(viewCenter.x, viewCenter.y - 12f), strokeWidth = 2.5f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(viewCenter.x, viewCenter.y + 12f), Offset(viewCenter.x, viewCenter.y + 30f), strokeWidth = 2.5f, cap = StrokeCap.Round)
                drawCircle(color = GuideYellow, radius = 4f, center = viewCenter)
            }
        }

        // Active finger drag rectangle (Draw Frame mode)
        val s = dragStart
        val e = dragCurrent
        if (s != null && e != null) {
            drawRoundRect(
                brush = Brush.linearGradient(RainbowColors, s, e),
                topLeft = Offset(min(s.x, e.x), min(s.y, e.y)),
                size = Size(abs(e.x - s.x), abs(e.y - s.y)),
                cornerRadius = CornerRadius(18f, 18f),
                style = Stroke(width = 5f)
            )
        }

        // Tap-to-focus ring
        if (focusPoint != null) {
            val center = Offset(focusPoint.first * w, focusPoint.second * h)
            drawCircle(
                color = FilmAmber,
                radius = 44f,
                center = center,
                style = Stroke(width = 3f)
            )
        }
    }
}
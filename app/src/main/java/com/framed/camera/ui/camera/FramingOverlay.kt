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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.framed.camera.ui.theme.FilmAmber
import com.framed.camera.ui.theme.ReadyEmerald
import com.framed.camera.vision.FramingMode
import com.framed.camera.vision.NormalizedRect
import kotlin.math.max
import kotlin.math.min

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

        // Detected subject box stays visually distinct from the alignment target.
        if (framingMode != FramingMode.OFF && detectedSubject != null) {
            drawRect(
                color = if (isAligned) ReadyEmerald else FilmAmber.copy(alpha = 0.7f),
                topLeft = Offset(detectedSubject.left * w, detectedSubject.top * h),
                size = Size(detectedSubject.width * w, detectedSubject.height * h),
                style = Stroke(
                    width = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )
        }

        // Target frame box with corner brackets
        if (framingMode != FramingMode.OFF && targetBox != null) {
            val bracketColor = if (isAligned) ReadyEmerald else Color.White
            drawCornerBrackets(targetBox, w, h, bracketColor)
        }

        // Active finger drag rectangle
        val s = dragStart
        val e = dragCurrent
        if (s != null && e != null) {
            drawRect(
                color = FilmAmber,
                topLeft = Offset(min(s.x, e.x), min(s.y, e.y)),
                size = Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)),
                style = Stroke(width = 3.5f)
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

private fun DrawScope.drawCornerBrackets(
    box: NormalizedRect,
    w: Float,
    h: Float,
    color: Color
) {
    val l = box.left * w
    val t = box.top * h
    val r = box.right * w
    val b = box.bottom * h
    val arm = min(box.width * w, box.height * h) * 0.22f
    val stroke = 5f

    // Top-left
    drawLine(color, Offset(l, t), Offset(l + arm, t), strokeWidth = stroke)
    drawLine(color, Offset(l, t), Offset(l, t + arm), strokeWidth = stroke)
    // Top-right
    drawLine(color, Offset(r - arm, t), Offset(r, t), strokeWidth = stroke)
    drawLine(color, Offset(r, t), Offset(r, t + arm), strokeWidth = stroke)
    // Bottom-left
    drawLine(color, Offset(l, b - arm), Offset(l, b), strokeWidth = stroke)
    drawLine(color, Offset(l, b), Offset(l + arm, b), strokeWidth = stroke)
    // Bottom-right
    drawLine(color, Offset(r - arm, b), Offset(r, b), strokeWidth = stroke)
    drawLine(color, Offset(r, b - arm), Offset(r, b), strokeWidth = stroke)
}

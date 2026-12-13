package com.framed.camera.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.framed.camera.camera.SpiritLevelReading
import com.framed.camera.ui.theme.ReadyEmerald

@Composable
fun SpiritLevelHud(
    reading: SpiritLevelReading,
    modifier: Modifier = Modifier
) {
    val lineColor = if (reading.isLevel) ReadyEmerald else Color.White.copy(alpha = 0.78f)

    Canvas(
        modifier = modifier
            .width(120.dp)
            .height(24.dp)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Static center reference ticks
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(cx - 48f, cy),
            end = Offset(cx - 32f, cy),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(cx + 32f, cy),
            end = Offset(cx + 48f, cy),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )

        // Rotating horizon bar
        rotate(degrees = -reading.rollDegrees.coerceIn(-45f, 45f), pivot = Offset(cx, cy)) {
            drawLine(
                color = lineColor,
                start = Offset(cx - 26f, cy),
                end = Offset(cx + 26f, cy),
                strokeWidth = if (reading.isLevel) 4f else 2.5f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = lineColor,
                radius = 3.5f,
                center = Offset(cx, cy)
            )
        }
    }
}

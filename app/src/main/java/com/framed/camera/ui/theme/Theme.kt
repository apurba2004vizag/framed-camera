package com.framed.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DarkBackground = Color(0xFF0B0B0E)
val DarkSurface = Color(0xFF16161B)
val FilmAmber = Color(0xFFE8A838)
val ReadyEmerald = Color(0xFF22C55E)
val SubtleBorder = Color(0xFF2B2B33)

private val FramedColorScheme = darkColorScheme(
    primary = FilmAmber,
    onPrimary = Color.Black,
    secondary = ReadyEmerald,
    onSecondary = Color.Black,
    background = DarkBackground,
    onBackground = Color.White,
    surface = DarkSurface,
    onSurface = Color.White,
    outline = SubtleBorder
)

@Composable
fun FramedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FramedColorScheme,
        content = content
    )
}

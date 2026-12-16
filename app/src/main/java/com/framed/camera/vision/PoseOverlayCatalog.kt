package com.framed.camera.vision

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path

/**
 * Builds clean vector posing guides in normalized [0..1] space scaled to canvas dimensions.
 */
object PoseOverlayCatalog {

    fun buildPortraitPath(w: Float, h: Float): Path = Path().apply {
        // Head oval
        addOval(
            Rect(
                left = w * 0.36f,
                top = h * 0.18f,
                right = w * 0.64f,
                bottom = h * 0.44f
            )
        )
        // Neck & shoulders curve
        moveTo(w * 0.44f, h * 0.44f)
        lineTo(w * 0.43f, h * 0.51f)
        quadraticTo(w * 0.25f, h * 0.54f, w * 0.18f, h * 0.78f)

        moveTo(w * 0.56f, h * 0.44f)
        lineTo(w * 0.57f, h * 0.51f)
        quadraticTo(w * 0.75f, h * 0.54f, w * 0.82f, h * 0.78f)
    }

    fun buildWaistUpPath(w: Float, h: Float): Path = Path().apply {
        // Head oval
        addOval(
            Rect(
                left = w * 0.41f,
                top = h * 0.14f,
                right = w * 0.59f,
                bottom = h * 0.30f
            )
        )
        // Torso & relaxed arms
        moveTo(w * 0.45f, h * 0.30f)
        lineTo(w * 0.32f, h * 0.35f)
        lineTo(w * 0.26f, h * 0.62f)
        lineTo(w * 0.36f, h * 0.62f)
        lineTo(w * 0.38f, h * 0.45f)
        lineTo(w * 0.38f, h * 0.78f)

        moveTo(w * 0.55f, h * 0.30f)
        lineTo(w * 0.68f, h * 0.35f)
        lineTo(w * 0.74f, h * 0.62f)
        lineTo(w * 0.64f, h * 0.62f)
        lineTo(w * 0.62f, h * 0.45f)
        lineTo(w * 0.62f, h * 0.78f)
    }

    fun buildFullBodyPath(w: Float, h: Float): Path = Path().apply {
        // Head
        addOval(
            Rect(
                left = w * 0.44f,
                top = h * 0.10f,
                right = w * 0.56f,
                bottom = h * 0.20f
            )
        )
        // Shoulders & torso
        moveTo(w * 0.36f, h * 0.24f)
        lineTo(w * 0.64f, h * 0.24f)
        lineTo(w * 0.58f, h * 0.52f)
        lineTo(w * 0.42f, h * 0.52f)
        close()
        // Legs
        moveTo(w * 0.44f, h * 0.52f)
        lineTo(w * 0.40f, h * 0.88f)
        moveTo(w * 0.56f, h * 0.52f)
        lineTo(w * 0.60f, h * 0.88f)
    }

    fun buildStreetPath(w: Float, h: Float): Path = Path().apply {
        addOval(Rect(w * 0.25f, h * 0.22f, w * 0.39f, h * 0.36f))
        moveTo(w * 0.23f, h * 0.38f)
        lineTo(w * 0.41f, h * 0.38f)
        lineTo(w * 0.44f, h * 0.68f)
        lineTo(w * 0.20f, h * 0.68f)
        close()
        moveTo(w * 0.25f, h * 0.68f)
        lineTo(w * 0.23f, h * 0.90f)
        moveTo(w * 0.39f, h * 0.68f)
        lineTo(w * 0.43f, h * 0.90f)
        moveTo(w * 0.63f, h * 0.43f)
        lineTo(w * 0.86f, h * 0.43f)
        lineTo(w * 0.90f, h * 0.70f)
        lineTo(w * 0.60f, h * 0.70f)
        close()
    }

    fun buildCouplePath(w: Float, h: Float): Path = Path().apply {
        addOval(Rect(w * 0.27f, h * 0.20f, w * 0.43f, h * 0.36f))
        addOval(Rect(w * 0.57f, h * 0.20f, w * 0.73f, h * 0.36f))
        moveTo(w * 0.25f, h * 0.38f)
        quadraticTo(w * 0.18f, h * 0.43f, w * 0.17f, h * 0.78f)
        lineTo(w * 0.50f, h * 0.78f)
        quadraticTo(w * 0.49f, h * 0.43f, w * 0.45f, h * 0.38f)
        moveTo(w * 0.55f, h * 0.38f)
        quadraticTo(w * 0.51f, h * 0.43f, w * 0.50f, h * 0.78f)
        lineTo(w * 0.83f, h * 0.78f)
        quadraticTo(w * 0.82f, h * 0.43f, w * 0.75f, h * 0.38f)
    }

    fun thirdLines(w: Float, h: Float): List<Pair<Offset, Offset>> = listOf(
        Offset(w / 3f, 0f) to Offset(w / 3f, h),
        Offset(2f * w / 3f, 0f) to Offset(2f * w / 3f, h),
        Offset(0f, h / 3f) to Offset(w, h / 3f),
        Offset(0f, 2f * h / 3f) to Offset(w, 2f * h / 3f)
    )
}

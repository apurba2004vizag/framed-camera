package com.framed.camera.vision

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import com.framed.camera.vision.ai.CompositionAiEngine

/**
 * Builds clean vector posing guides and composition grids in normalized [0..1] space.
 */
object PoseOverlayCatalog {

    fun buildPortraitPath(w: Float, h: Float): Path = Path().apply {
        addOval(Rect(left = w * 0.36f, top = h * 0.18f, right = w * 0.64f, bottom = h * 0.44f))
        moveTo(w * 0.44f, h * 0.44f)
        lineTo(w * 0.43f, h * 0.51f)
        quadraticTo(w * 0.25f, h * 0.54f, w * 0.18f, h * 0.78f)
        moveTo(w * 0.56f, h * 0.44f)
        lineTo(w * 0.57f, h * 0.51f)
        quadraticTo(w * 0.75f, h * 0.54f, w * 0.82f, h * 0.78f)
    }

    fun buildWaistUpPath(w: Float, h: Float): Path = Path().apply {
        addOval(Rect(left = w * 0.41f, top = h * 0.14f, right = w * 0.59f, bottom = h * 0.30f))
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
        addOval(Rect(left = w * 0.44f, top = h * 0.10f, right = w * 0.56f, bottom = h * 0.20f))
        moveTo(w * 0.36f, h * 0.24f)
        lineTo(w * 0.64f, h * 0.24f)
        lineTo(w * 0.58f, h * 0.52f)
        lineTo(w * 0.42f, h * 0.52f)
        close()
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

    fun goldenRatioLines(w: Float, h: Float): List<Pair<Offset, Offset>> {
        val a = CompositionAiEngine.INV_PHI
        val b = CompositionAiEngine.PHI
        return listOf(
            Offset(w * a, 0f) to Offset(w * a, h),
            Offset(w * b, 0f) to Offset(w * b, h),
            Offset(0f, h * a) to Offset(w, h * a),
            Offset(0f, h * b) to Offset(w, h * b)
        )
    }

    fun symmetryLines(w: Float, h: Float): List<Pair<Offset, Offset>> = listOf(
        Offset(w * 0.5f, 0f) to Offset(w * 0.5f, h),
        Offset(0f, h * 0.5f) to Offset(w, h * 0.5f)
    )

    fun diagonalLines(w: Float, h: Float): List<Pair<Offset, Offset>> = listOf(
        Offset(0f, 0f) to Offset(w, h),
        Offset(w, 0f) to Offset(0f, h)
    )

    fun leadingLines(w: Float, h: Float): List<Pair<Offset, Offset>> {
        val vx = w * 0.5f
        val vy = h * 0.42f
        return listOf(
            Offset(0f, h) to Offset(vx, vy),
            Offset(w, h) to Offset(vx, vy),
            Offset(0f, h * 0.72f) to Offset(vx, vy),
            Offset(w, h * 0.72f) to Offset(vx, vy),
            Offset(0f, vy) to Offset(w, vy)
        )
    }
}
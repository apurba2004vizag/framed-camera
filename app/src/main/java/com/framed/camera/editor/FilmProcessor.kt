package com.framed.camera.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.pow
import kotlin.random.Random

/**
 * Non-destructive film rendering pipeline:
 * 1) Preset ColorMatrix + Exposure + Contrast
 * 2) Warm highlight halation bloom
 * 3) Monochromatic film grain
 * 4) Radial lens vignette
 */
object FilmProcessor {

    fun process(source: Bitmap, adjustments: FilmAdjustments): Bitmap {
        val adj = adjustments.clamped()
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(output)
            val baseMatrix = ColorMatrix(adj.preset.colorMatrix)
            val exposureScale = 2f.pow(adj.exposureEv)
            val contrastTranslate = (-0.5f * adj.contrast + 0.5f) * 255f
            val toneMatrix = ColorMatrix(
                floatArrayOf(
                    adj.contrast * exposureScale, 0f, 0f, 0f, contrastTranslate,
                    0f, adj.contrast * exposureScale, 0f, 0f, contrastTranslate,
                    0f, 0f, adj.contrast * exposureScale, 0f, contrastTranslate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            baseMatrix.postConcat(toneMatrix)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(baseMatrix)
            }
            canvas.drawBitmap(source, 0f, 0f, paint)

            if (adj.halation > 0.01f) applyHalation(canvas, output, adj.halation)
            if (adj.grain > 0.01f) applyGrain(output, adj.grain)
            if (adj.vignette > 0.01f) applyVignette(canvas, width, height, adj.vignette)
            return output
        } catch (exception: Exception) {
            output.recycle()
            throw exception
        }
    }

    private fun applyHalation(canvas: Canvas, base: Bitmap, strength: Float) {
        val scale = 0.125f
        val smallW = (base.width * scale).toInt().coerceAtLeast(16)
        val smallH = (base.height * scale).toInt().coerceAtLeast(16)
        var downsampled: Bitmap? = null
        var upscaled: Bitmap? = null
        try {
            val reduced = Bitmap.createScaledBitmap(base, smallW, smallH, true)
            downsampled = reduced
            val halationMatrix = ColorMatrix(
                floatArrayOf(
                    1.4f, 0f, 0f, 0f, -90f,
                    0.4f, 0.2f, 0f, 0f, -95f,
                    0f, 0f, 0f, 0f, -120f,
                    0f, 0f, 0f, strength * 0.45f, 0f
                )
            )
            val halationPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(halationMatrix)
            }
            val enlarged = Bitmap.createScaledBitmap(reduced, base.width, base.height, true)
            upscaled = enlarged
            canvas.drawBitmap(enlarged, 0f, 0f, halationPaint)
        } finally {
            if (upscaled !== downsampled) upscaled?.recycle()
            downsampled?.recycle()
        }
    }

    private fun applyGrain(bitmap: Bitmap, strength: Float) {
        val w = bitmap.width
        val h = bitmap.height
        val row = IntArray(w)
        val amplitude = (strength * 28f).toInt().coerceAtLeast(1)
        val rng = Random(42)

        for (y in 0 until h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            for (x in row.indices) {
                val color = row[x]
                val delta = rng.nextInt(-amplitude, amplitude + 1)
                val red = ((color shr 16 and 0xFF) + delta).coerceIn(0, 255)
                val green = ((color shr 8 and 0xFF) + delta).coerceIn(0, 255)
                val blue = ((color and 0xFF) + delta).coerceIn(0, 255)
                row[x] = (color and 0xFF000000.toInt()) or (red shl 16) or (green shl 8) or blue
            }
            bitmap.setPixels(row, 0, w, 0, y, w, 1)
        }
    }

    private fun applyVignette(canvas: Canvas, width: Int, height: Int, strength: Float) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = kotlin.math.hypot(cx, cy)
        val alpha = (strength * 180f).toInt().coerceIn(0, 220)
        val shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.shader = shader
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)
    }
}

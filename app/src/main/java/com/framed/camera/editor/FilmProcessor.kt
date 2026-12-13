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
        val canvas = Canvas(output)

        // 1. Color grading + Exposure + Contrast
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

        // 2. Halation (subtle warm red-orange glow over bright highlights)
        if (adj.halation > 0.01f) {
            applyHalation(canvas, output, adj.halation)
        }

        // 3. Monochromatic Film Grain
        if (adj.grain > 0.01f) {
            applyGrain(output, adj.grain)
        }

        // 4. Radial Vignette
        if (adj.vignette > 0.01f) {
            applyVignette(canvas, width, height, adj.vignette)
        }

        return output
    }

    private fun applyHalation(canvas: Canvas, base: Bitmap, strength: Float) {
        val scale = 0.125f
        val smallW = (base.width * scale).toInt().coerceAtLeast(16)
        val smallH = (base.height * scale).toInt().coerceAtLeast(16)
        val downsampled = Bitmap.createScaledBitmap(base, smallW, smallH, true)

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
        val upscaled = Bitmap.createScaledBitmap(downsampled, base.width, base.height, true)
        canvas.drawBitmap(upscaled, 0f, 0f, halationPaint)
        downsampled.recycle()
        upscaled.recycle()
    }

    private fun applyGrain(bitmap: Bitmap, strength: Float) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val amplitude = (strength * 28f).toInt().coerceAtLeast(1)
        val rng = Random(42)

        for (i in pixels.indices) {
            val c = pixels[i]
            val delta = rng.nextInt(-amplitude, amplitude + 1)
            val r = ((c shr 16 and 0xFF) + delta).coerceIn(0, 255)
            val g = ((c shr 8 and 0xFF) + delta).coerceIn(0, 255)
            val b = ((c and 0xFF) + delta).coerceIn(0, 255)
            pixels[i] = (c and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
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

package com.framed.camera.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.roundToInt

/**
 * Renders Gallery White, Paper, Black, Negative, and EXIF Specs borders around a processed image.
 */
object FrameBorderRenderer {

    fun render(
        photo: Bitmap,
        style: BorderStyle,
        exif: ExifMetadata,
        showDateStamp: Boolean,
        showExifText: Boolean = true
    ): Bitmap {
        if (style == BorderStyle.NONE) {
            return photo.copy(Bitmap.Config.ARGB_8888, false)
        }

        val sidePad = (photo.width * 0.065f).roundToInt().coerceAtLeast(24)
        val topPad = sidePad
        val bottomPad = when (style) {
            BorderStyle.SPECS, BorderStyle.NEGATIVE -> (sidePad * 2.2f).roundToInt()
            else -> (sidePad * 1.35f).roundToInt()
        }

        val outW = photo.width + sidePad * 2
        val outH = photo.height + topPad + bottomPad
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        val bgColor = when (style) {
            BorderStyle.GALLERY_WHITE, BorderStyle.SPECS -> Color.parseColor("#FAFAFA")
            BorderStyle.PAPER -> Color.parseColor("#F3EDE2")
            BorderStyle.BLACK, BorderStyle.NEGATIVE -> Color.parseColor("#111111")
            BorderStyle.NONE -> Color.BLACK
        }
        canvas.drawColor(bgColor)
        canvas.drawBitmap(photo, sidePad.toFloat(), topPad.toFloat(), null)

        if (style == BorderStyle.NEGATIVE) {
            drawFilmRebateSprockets(canvas, outW, outH, sidePad, topPad, bottomPad)
        }

        if (style == BorderStyle.SPECS) {
            drawSpecsFooter(
                canvas = canvas,
                outW = outW,
                photoBottom = topPad + photo.height,
                bottomPad = bottomPad,
                exif = exif,
                showDateStamp = showDateStamp,
                showExifText = showExifText
            )
        } else if (showDateStamp && style == BorderStyle.NEGATIVE &&
            ExifSpecsFormatter.formatDateStamp(exif.dateTaken).isNotEmpty()
        ) {
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E88D38")
                textSize = (bottomPad * 0.24f).coerceAtLeast(18f)
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(
                ExifSpecsFormatter.formatDateStamp(exif.dateTaken),
                (outW - sidePad).toFloat(),
                (topPad + photo.height + bottomPad * 0.62f),
                stampPaint
            )
        }

        return result
    }

    private fun drawFilmRebateSprockets(
        canvas: Canvas,
        outW: Int,
        outH: Int,
        sidePad: Int,
        topPad: Int,
        bottomPad: Int
    ) {
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A2A")
        }
        val holeW = (sidePad * 0.42f).coerceAtLeast(10f)
        val holeH = holeW * 1.4f
        val step = holeW * 2.1f
        var x = sidePad.toFloat()
        while (x + holeW < outW - sidePad) {
            canvas.drawRoundRect(x, topPad * 0.25f, x + holeW, topPad * 0.25f + holeH, 4f, 4f, holePaint)
            canvas.drawRoundRect(
                x,
                outH - bottomPad * 0.35f,
                x + holeW,
                outH - bottomPad * 0.35f + holeH,
                4f,
                4f,
                holePaint
            )
            x += step
        }

        val edgeLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D9822B")
            textSize = (bottomPad * 0.22f).coerceAtLeast(16f)
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("35MM  •  36A", sidePad.toFloat(), outH - bottomPad * 0.58f, edgeLabelPaint)
    }

    private fun drawSpecsFooter(
        canvas: Canvas,
        outW: Int,
        photoBottom: Int,
        bottomPad: Int,
        exif: ExifMetadata,
        showDateStamp: Boolean,
        showExifText: Boolean
    ) {
        val specsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#222222")
            textSize = (bottomPad * 0.24f).coerceAtLeast(18f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        if (showExifText) {
            val specsText = ExifSpecsFormatter.formatSpecsLine(exif)
            val specsY = photoBottom + bottomPad * 0.48f
            canvas.drawText(specsText, outW / 2f, specsY, specsPaint)
        }

        val dateStamp = ExifSpecsFormatter.formatDateStamp(exif.dateTaken)
        if (showDateStamp && dateStamp.isNotEmpty()) {
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#777777")
                textSize = (bottomPad * 0.18f).coerceAtLeast(14f)
                typeface = Typeface.MONOSPACE
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                dateStamp,
                outW / 2f,
                photoBottom + bottomPad * 0.76f,
                datePaint
            )
        }
    }
}

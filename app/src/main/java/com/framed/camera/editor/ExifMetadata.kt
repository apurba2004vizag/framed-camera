package com.framed.camera.editor

import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

data class ExifMetadata(
    val focalLengthMm: Double? = null,
    val iso: Int? = null,
    val exposureTimeSec: Double? = null,
    val aperture: Double? = null,
    val dateTaken: String? = null
)

object ExifSpecsFormatter {
    fun formatSpecsLine(meta: ExifMetadata): String {
        val parts = mutableListOf<String>()
        meta.focalLengthMm?.takeIf { it > 0.0 }?.let { parts.add("${it.roundToInt()}mm") }
        meta.aperture?.let { parts.add("f/${String.format(Locale.US, "%.1f", it)}") }
        meta.exposureTimeSec?.let { parts.add(formatShutter(it)) }
        meta.iso?.let { parts.add("ISO $it") }
        return if (parts.isEmpty()) "FRAMED OPEN CAMERA" else parts.joinToString("  •  ")
    }

    private val STANDARD_SHUTTER_DENOMS = listOf(
        4000, 2000, 1000, 500, 250, 125, 100, 60, 30, 15, 8, 4, 2
    )

    fun compute35mmEquivalent(
        focalLengthMm: Double,
        sensorWidthMm: Double,
        sensorHeightMm: Double
    ): Double {
        if (focalLengthMm <= 0.0 || sensorWidthMm <= 0.0 || sensorHeightMm <= 0.0) return focalLengthMm
        val sensorDiagonal = hypot(sensorWidthMm, sensorHeightMm)
        return focalLengthMm * (43.27 / sensorDiagonal)
    }

    fun formatShutter(seconds: Double): String {
        if (seconds <= 0.0) return "--"
        return if (seconds < 1.0) {
            val rawDenom = 1.0 / seconds
            val snapped = STANDARD_SHUTTER_DENOMS.minByOrNull { abs(it - rawDenom) } ?: rawDenom.roundToInt().coerceAtLeast(1)
            "1/${snapped}s"
        } else {
            "${String.format(Locale.US, "%.1f", seconds)}s"
        }
    }

    fun formatDateStamp(rawDate: String?): String {
        if (rawDate.isNullOrBlank()) return ""
        // EXIF format is typically "yyyy:MM:dd HH:mm:ss"
        if (!rawDate.matches(Regex("""\d{4}:\d{2}:\d{2}.*"""))) return ""
        return rawDate.take(10).replace(':', '.')
    }
}

object ExifMetadataReader {
    fun read(
        file: File,
        sensorPhysicalSizeMm: Pair<Double, Double>? = null
    ): ExifMetadata {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val focalLength = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                .takeIf { it > 0.0 }
            val focal35 = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, -1)
                .takeIf { it > 0 }?.toDouble()
            val equivalent = focal35 ?: focalLength?.let { focal ->
                sensorPhysicalSizeMm?.let { (width, height) ->
                    ExifSpecsFormatter.compute35mmEquivalent(focal, width, height)
                }
            }
            val iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, -1)
                .takeIf { it > 0 }
            val exp = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
                .takeIf { it > 0.0 }
            val fNum = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                .takeIf { it > 0.0 }
            val date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ExifMetadata(
                focalLengthMm = equivalent ?: focalLength,
                iso = iso,
                exposureTimeSec = exp,
                aperture = fNum,
                dateTaken = date
            )
        } catch (_: Exception) {
            ExifMetadata()
        }
    }
}

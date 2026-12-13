package com.framed.camera.editor

import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
        meta.focalLengthMm?.let { parts.add("${it.roundToInt()}mm") }
        meta.aperture?.let { parts.add("f/${String.format(Locale.US, "%.1f", it)}") }
        meta.exposureTimeSec?.let { parts.add(formatShutter(it)) }
        meta.iso?.let { parts.add("ISO $it") }
        return if (parts.isEmpty()) "FRAMED OPEN CAMERA" else parts.joinToString("  •  ")
    }

    fun formatShutter(seconds: Double): String {
        if (seconds <= 0.0) return "--"
        return if (seconds < 1.0) {
            val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            "1/${denom}s"
        } else {
            "${String.format(Locale.US, "%.1f", seconds)}s"
        }
    }

    fun formatDateStamp(rawDate: String?): String {
        if (rawDate.isNullOrBlank()) {
            return SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        }
        // EXIF format is typically "yyyy:MM:dd HH:mm:ss"
        return rawDate.take(10).replace(':', '.')
    }
}

object ExifMetadataReader {
    fun read(file: File): ExifMetadata {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                .takeIf { it > 0.0 }
            val iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, -1)
                .takeIf { it > 0 }
            val exp = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
                .takeIf { it > 0.0 }
            val fNum = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                .takeIf { it > 0.0 }
            val date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ExifMetadata(
                focalLengthMm = focal,
                iso = iso,
                exposureTimeSec = exp,
                aperture = fNum,
                dateTaken = date
            )
        } catch (_: Throwable) {
            ExifMetadata()
        }
    }
}

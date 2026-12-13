package com.framed.camera.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class ExifSpecsFormatterTest {

    @Test
    fun `formats full exif metadata line`() {
        val meta = ExifMetadata(
            focalLengthMm = 24.0,
            iso = 400,
            exposureTimeSec = 0.004,
            aperture = 1.8,
            dateTaken = "2026:12:09 18:30:00"
        )
        assertEquals("24mm  •  f/1.8  •  1/250s  •  ISO 400", ExifSpecsFormatter.formatSpecsLine(meta))
        assertEquals("2026.12.09", ExifSpecsFormatter.formatDateStamp(meta.dateTaken))
    }

    @Test
    fun `formats fallback when exif is empty`() {
        assertEquals("FRAMED OPEN CAMERA", ExifSpecsFormatter.formatSpecsLine(ExifMetadata()))
    }
}

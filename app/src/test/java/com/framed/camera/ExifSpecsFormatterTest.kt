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

    @Test
    fun `computes 35mm equivalent from sensor diagonal`() {
        assertEquals(
            37.1,
            ExifSpecsFormatter.compute35mmEquivalent(6.0, 5.6, 4.2),
            0.1
        )
    }

    @Test
    fun `snaps shutter speeds to standard fractions`() {
        assertEquals("1/100s", ExifSpecsFormatter.formatShutter(1.0 / 101.0))
        assertEquals("1/60s", ExifSpecsFormatter.formatShutter(1.0 / 58.0))
        assertEquals("1/30s", ExifSpecsFormatter.formatShutter(1.0 / 29.0))
        assertEquals("1/15s", ExifSpecsFormatter.formatShutter(1.0 / 14.0))
    }

    @Test
    fun `does not invent a date when exif date is absent`() {
        assertEquals("", ExifSpecsFormatter.formatDateStamp(null))
        assertEquals("", ExifSpecsFormatter.formatDateStamp("not-an-exif-date"))
    }

    @Test
    fun `computes 35mm equivalent focal length from sensor dimensions`() {
        val equiv = ExifSpecsFormatter.compute35mmEquivalent(
            focalLengthMm = 6.86,
            sensorWidthMm = 9.8,
            sensorHeightMm = 7.3
        )
        assertEquals(24.3, equiv, 0.5)
    }

    @Test
    fun `snaps shutter speed to standard photography fractions`() {
        assertEquals("1/100s", ExifSpecsFormatter.formatShutter(1.0 / 101.0))
        assertEquals("1/60s", ExifSpecsFormatter.formatShutter(1.0 / 59.0))
        assertEquals("1/250s", ExifSpecsFormatter.formatShutter(0.004))
    }
}

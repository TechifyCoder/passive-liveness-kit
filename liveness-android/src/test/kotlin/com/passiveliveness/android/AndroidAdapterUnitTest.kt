package com.passiveliveness.android

import android.hardware.camera2.CameraCharacteristics
import com.passiveliveness.core.model.CalibrationLevel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer

class AndroidAdapterUnitTest {

    @Test
    fun `fromYPlane extracts tightly packed buffer accurately`() {
        val width = 16
        val height = 12
        val expected = createSampleLuminance(width, height)
        val buffer = ByteBuffer.allocate(expected.size).apply {
            put(expected)
            rewind()
        }

        val frame = FrameConverters.fromYPlane(
            yBuffer = buffer,
            width = width,
            height = height,
            rowStride = width,
            pixelStride = 1,
            timestampMs = 1234L,
        )

        assertEquals(width, frame.width)
        assertEquals(height, frame.height)
        assertEquals(1234L, frame.timestampMs)
        assertArrayEquals(expected, frame.pixels)
    }

    @Test
    fun `fromYPlane skips row padding bytes when rowStride exceeds width`() {
        val width = 16
        val height = 12
        val rowStride = width + 4
        val expected = createSampleLuminance(width, height)
        val buffer = ByteBuffer.allocate(rowStride * height)

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                buffer.put(y * rowStride + x, expected[rowOffset + x])
            }
            for (pad in 0 until 4) {
                buffer.put(y * rowStride + width + pad, 0xFE.toByte())
            }
        }

        val frame = FrameConverters.fromYPlane(
            yBuffer = buffer,
            width = width,
            height = height,
            rowStride = rowStride,
            pixelStride = 1,
            timestampMs = 2345L,
        )

        assertArrayEquals(expected, frame.pixels)
    }

    @Test
    fun `fromYPlane extracts interleaved pixelStride greater than one`() {
        val width = 16
        val height = 12
        val pixelStride = 2
        val rowStride = width * pixelStride
        val expected = createSampleLuminance(width, height)
        val buffer = ByteBuffer.allocateDirect(rowStride * height)

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val base = y * rowStride + x * pixelStride
                buffer.put(base, expected[rowOffset + x])
                buffer.put(base + 1, 0xAA.toByte())
            }
        }

        val frame = FrameConverters.fromYPlane(
            yBuffer = buffer,
            width = width,
            height = height,
            rowStride = rowStride,
            pixelStride = pixelStride,
            timestampMs = 3456L,
        )

        assertArrayEquals(expected, frame.pixels)
    }

    @Test
    fun `fromYPlane preserves caller ByteBuffer position across all stride paths`() {
        val width = 16
        val height = 12
        val expected = createSampleLuminance(width, height)

        val tightBuffer = ByteBuffer.allocate(width * height).apply {
            put(expected)
            position(5)
        }
        val tightFrame = FrameConverters.fromYPlane(tightBuffer, width, height, width, 1, 100L)
        assertEquals(5, tightBuffer.position())
        assertArrayEquals(expected, tightFrame.pixels)

        val stridedBuffer = ByteBuffer.allocate(width * 2 * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                stridedBuffer.put(y * width * 2 + x * 2, expected[y * width + x])
            }
        }
        stridedBuffer.position(7)
        val stridedFrame = FrameConverters.fromYPlane(stridedBuffer, width, height, width * 2, 2, 200L)
        assertEquals(7, stridedBuffer.position())
        assertArrayEquals(expected, stridedFrame.pixels)
    }

    @Test
    fun `resolveSensorAxisMm maps sensor axis according to image rotation`() {
        val physicalWidthMm = 6.4f
        val physicalHeightMm = 4.8f

        assertEquals(4.8f, CameraOpticsExtractor.resolveSensorAxisMm(physicalWidthMm, physicalHeightMm, 0), 0.0001f)
        assertEquals(6.4f, CameraOpticsExtractor.resolveSensorAxisMm(physicalWidthMm, physicalHeightMm, 90), 0.0001f)
        assertEquals(4.8f, CameraOpticsExtractor.resolveSensorAxisMm(physicalWidthMm, physicalHeightMm, 180), 0.0001f)
        assertEquals(6.4f, CameraOpticsExtractor.resolveSensorAxisMm(physicalWidthMm, physicalHeightMm, 270), 0.0001f)
        assertEquals(6.4f, CameraOpticsExtractor.resolveSensorAxisMm(physicalWidthMm, physicalHeightMm, -90), 0.0001f)
    }

    @Test
    fun `mapCalibrationLevel maps all Android constants and null safely`() {
        assertEquals(
            CalibrationLevel.CALIBRATED,
            CameraOpticsExtractor.mapCalibrationLevel(
                CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_CALIBRATED,
            ),
        )
        assertEquals(
            CalibrationLevel.APPROXIMATE,
            CameraOpticsExtractor.mapCalibrationLevel(
                CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_APPROXIMATE,
            ),
        )
        assertEquals(
            CalibrationLevel.UNCALIBRATED,
            CameraOpticsExtractor.mapCalibrationLevel(
                CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED,
            ),
        )
        assertEquals(CalibrationLevel.UNKNOWN, CameraOpticsExtractor.mapCalibrationLevel(null))
        assertEquals(CalibrationLevel.UNKNOWN, CameraOpticsExtractor.mapCalibrationLevel(99))
    }

    private fun createSampleLuminance(width: Int, height: Int): ByteArray {
        return ByteArray(width * height) { i ->
            ((i * 3 + 17) and 0xFF).toByte()
        }
    }
}

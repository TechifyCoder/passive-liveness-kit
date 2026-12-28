package com.passiveliveness.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModelsTest {

    @Test
    fun `default LivenessConfig construction succeeds with expected defaults`() {
        val config = LivenessConfig()

        assertEquals(11.0f, config.minValidFaceHeightCm)
        assertEquals(35.0f, config.maxValidFaceHeightCm)
        assertEquals(1, config.staticHammingThreshold)
        assertEquals(4, config.maxConsecutiveStaticFrames)
        assertEquals(4, config.loopHammingThreshold)
        assertEquals(3, config.minLoopSequenceLength)
        assertEquals(4, config.crossDayHammingThreshold)
        assertEquals(3, config.minCrossDayMatchesToFlag)
        assertEquals(4, config.maxConsecutiveFaceMisses)
        assertEquals(0.70f, config.minFacePresenceRatio)
        assertEquals(65, config.minPassScore)
        assertEquals(2, config.minOpticsSpoofFramesToFlag)
    }

    @Test
    fun `LivenessConfig rejects invalid bounds`() {
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minValidFaceHeightCm = 0f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minValidFaceHeightCm = -5.0f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minValidFaceHeightCm = 35.0f, maxValidFaceHeightCm = 35.0f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minValidFaceHeightCm = 40.0f, maxValidFaceHeightCm = 35.0f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minPassScore = 150)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minPassScore = -1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(staticHammingThreshold = 65)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(maxConsecutiveStaticFrames = 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(loopHammingThreshold = -1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minLoopSequenceLength = 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(crossDayHammingThreshold = 100)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minCrossDayMatchesToFlag = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(maxConsecutiveFaceMisses = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minFacePresenceRatio = 1.1f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LivenessConfig(minOpticsSpoofFramesToFlag = 0)
        }
    }

    @Test
    fun `GrayscaleFrame rejects invalid dimensions and mismatched pixel buffer size`() {
        assertThrows(IllegalArgumentException::class.java) {
            GrayscaleFrame(pixels = ByteArray(8 * 8), width = 8, height = 8, timestampMs = 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GrayscaleFrame(pixels = ByteArray(9 * 7), width = 9, height = 7, timestampMs = 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GrayscaleFrame(pixels = ByteArray(71), width = 9, height = 8, timestampMs = 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GrayscaleFrame(pixels = ByteArray(73), width = 9, height = 8, timestampMs = 1000L)
        }
    }

    @Test
    fun `GrayscaleFrame implements value equality and omits raw pixel bytes in toString`() {
        val pixelsA = ByteArray(72) { it.toByte() }
        val pixelsB = ByteArray(72) { it.toByte() }
        val frameA = GrayscaleFrame(pixels = pixelsA, width = 9, height = 8, timestampMs = 1234L)
        val frameB = GrayscaleFrame(pixels = pixelsB, width = 9, height = 8, timestampMs = 1234L)

        assertEquals(frameA, frameB)
        assertEquals(frameA.hashCode(), frameB.hashCode())
        assertTrue(frameA.toString().contains("width=9"))
        assertTrue(frameA.toString().contains("height=8"))
        assertFalse(frameA.toString().contains("71"))
    }

    @Test
    fun `FaceBox validates heightRatio and confidence ranges`() {
        val validMin = FaceBox(heightRatio = 0.0f, confidence = 0.0f)
        val validMax = FaceBox(heightRatio = 1.0f, confidence = 1.0f)
        assertEquals(0.0f, validMin.heightRatio)
        assertEquals(1.0f, validMax.heightRatio)

        assertThrows(IllegalArgumentException::class.java) {
            FaceBox(heightRatio = -0.01f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FaceBox(heightRatio = 1.01f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FaceBox(heightRatio = Float.NaN)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FaceBox(heightRatio = 0.5f, confidence = -0.1f)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FaceBox(heightRatio = 0.5f, confidence = 1.2f)
        }
    }

    @Test
    fun `OpticsData permits non-positive hardware readings without throwing`() {
        val invalidReading = OpticsData(
            focusDistanceDiopters = 0.0f,
            focalLengthMm = -1.0f,
            sensorAxisMm = 0.0f,
            calibrationLevel = CalibrationLevel.UNCALIBRATED,
        )

        assertEquals(0.0f, invalidReading.focusDistanceDiopters)
        assertEquals(CalibrationLevel.UNCALIBRATED, invalidReading.calibrationLevel)
    }

    @Test
    fun `SessionSummary equality and hashCode compare LongArray content`() {
        val summaryA = SessionSummary(
            totalFrames = 10,
            framesWithFace = 9,
            facePresenceRatio = 0.9f,
            livenessScore = 92,
            isPassed = true,
            modeUsed = LivenessMode.FULL_OPTICS_AND_HASH,
            triggeredFlags = emptySet(),
            opticsSpoofFrameCount = 0,
            opticsValidFrameCount = 9,
            sessionHashes = longArrayOf(101L, 202L, 303L),
        )
        val summaryB = SessionSummary(
            totalFrames = 10,
            framesWithFace = 9,
            facePresenceRatio = 0.9f,
            livenessScore = 92,
            isPassed = true,
            modeUsed = LivenessMode.FULL_OPTICS_AND_HASH,
            triggeredFlags = emptySet(),
            opticsSpoofFrameCount = 0,
            opticsValidFrameCount = 9,
            sessionHashes = longArrayOf(101L, 202L, 303L),
        )
        val summaryDifferentHashes = summaryA.copy(
            sessionHashes = longArrayOf(101L, 202L, 999L),
        )

        assertEquals(summaryA, summaryB)
        assertEquals(summaryA.hashCode(), summaryB.hashCode())
        assertNotEquals(summaryA, summaryDifferentHashes)
    }
}

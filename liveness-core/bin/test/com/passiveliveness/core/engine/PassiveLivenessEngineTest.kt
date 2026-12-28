package com.passiveliveness.core.engine

import com.passiveliveness.core.algorithm.DHashCalculator
import com.passiveliveness.core.model.CalibrationLevel
import com.passiveliveness.core.model.FaceBox
import com.passiveliveness.core.model.GrayscaleFrame
import com.passiveliveness.core.model.LivenessMode
import com.passiveliveness.core.model.OpticsData
import com.passiveliveness.core.model.SpoofFlag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PassiveLivenessEngineTest {

    private val validHumanOptics = OpticsData(
        focusDistanceDiopters = 0.55f,
        focalLengthMm = 4.5f,
        sensorAxisMm = 6.4f,
        calibrationLevel = CalibrationLevel.CALIBRATED,
    )

    private val validHumanFace = FaceBox(heightRatio = 0.075f) // ~19.39 cm

    private val laptopSpoofOptics = OpticsData(
        focusDistanceDiopters = 3.333f,
        focalLengthMm = 4.5f,
        sensorAxisMm = 6.4f,
        calibrationLevel = CalibrationLevel.CALIBRATED,
    )

    private val laptopSpoofFace = FaceBox(heightRatio = 0.12f) // ~5.12 cm

    @Test
    fun `real 30 minute study session passes with high score in full optics and hash mode`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        for (i in 0 until 40) {
            val frame = createDistinctFrame(frameId = i, timestampMs = i * 45_000L)
            val faceBox = if (i == 10 || i == 25) null else validHumanFace
            engine.processFrame(frame, faceBox, validHumanOptics)
        }

        val summary = engine.finishSession()

        assertTrue(summary.isPassed)
        assertTrue(summary.livenessScore >= 90, "Expected score >= 90, got ${summary.livenessScore}")
        assertEquals(LivenessMode.FULL_OPTICS_AND_HASH, summary.modeUsed)
        assertEquals(40, summary.totalFrames)
        assertEquals(38, summary.framesWithFace)
        assertEquals(38, summary.opticsValidFrameCount)
        assertEquals(0, summary.opticsSpoofFrameCount)
        assertTrue(summary.triggeredFlags.isEmpty())
    }

    @Test
    fun `single autofocus glitch frame is tolerated without failing a real user`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        for (i in 0 until 10) {
            engine.processFrame(createDistinctFrame(i), validHumanFace, validHumanOptics)
        }
        val glitchResult = engine.processFrame(
            createDistinctFrame(10),
            laptopSpoofFace,
            laptopSpoofOptics,
        )

        val summary = engine.finishSession()

        assertTrue(SpoofFlag.SCREEN_SCALE_PARADOX in glitchResult.flags)
        assertEquals(1, summary.opticsSpoofFrameCount)
        assertEquals(10, summary.opticsValidFrameCount)
        assertFalse(SpoofFlag.SCREEN_SCALE_PARADOX in summary.triggeredFlags)
        assertTrue(summary.isPassed)
    }

    @Test
    fun `laptop screen spoof session flags screen scale paradox and fails`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        for (i in 0 until 5) {
            engine.processFrame(createDistinctFrame(i), laptopSpoofFace, laptopSpoofOptics)
        }

        val summary = engine.finishSession()

        assertTrue(SpoofFlag.SCREEN_SCALE_PARADOX in summary.triggeredFlags)
        assertFalse(summary.isPassed)
        assertEquals(5, summary.opticsSpoofFrameCount)
        assertEquals(LivenessMode.FULL_OPTICS_AND_HASH, summary.modeUsed)
    }

    @Test
    fun `looped video attack fails even in hash only fallback mode`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        val loopFrames = listOf(
            createDistinctFrame(0),
            createDistinctFrame(1),
            createDistinctFrame(2),
            createDistinctFrame(3),
            createDistinctFrame(0),
            createDistinctFrame(1),
            createDistinctFrame(2),
        )
        for (frame in loopFrames) {
            engine.processFrame(frame, validHumanFace, opticsData = null)
        }

        val summary = engine.finishSession()

        assertTrue(SpoofFlag.INTRA_SESSION_LOOP in summary.triggeredFlags)
        assertFalse(summary.isPassed)
        assertEquals(LivenessMode.HASH_ONLY_FALLBACK, summary.modeUsed)
    }

    @Test
    fun `cross day replay attack fails when replaying prior session frames`() {
        val engine = PassiveLivenessEngine()

        engine.startSession()
        for (i in 0 until 5) {
            engine.processFrame(createDistinctFrame(i), validHumanFace, validHumanOptics)
        }
        val session1Summary = engine.finishSession()

        engine.startSession(historicalHashes = session1Summary.sessionHashes)
        for (i in 0 until 4) {
            engine.processFrame(createDistinctFrame(i), validHumanFace, validHumanOptics)
        }
        val session2Summary = engine.finishSession()

        assertTrue(SpoofFlag.CROSS_DAY_REPLAY in session2Summary.triggeredFlags)
        assertFalse(session2Summary.isPassed)
    }

    @Test
    fun `uncalibrated or null optics phone falls back gracefully with full score`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        for (i in 0 until 15) {
            val optics = if (i % 2 == 0) {
                null
            } else {
                OpticsData(0.55f, 4.5f, 6.4f, CalibrationLevel.UNCALIBRATED)
            }
            engine.processFrame(createDistinctFrame(i), validHumanFace, optics)
        }

        val summary = engine.finishSession()

        assertTrue(summary.isPassed)
        assertEquals(100, summary.livenessScore)
        assertEquals(LivenessMode.HASH_ONLY_FALLBACK, summary.modeUsed)
        assertTrue(summary.triggeredFlags.isEmpty())
    }

    @Test
    fun `walking away for more than allowed consecutive misses flags miss limit exceeded`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        for (i in 0 until 15) {
            engine.processFrame(createDistinctFrame(i), validHumanFace, validHumanOptics)
        }
        var lastMissFlags = emptySet<SpoofFlag>()
        for (i in 15 until 20) {
            lastMissFlags = engine.processFrame(createDistinctFrame(i), faceBox = null, validHumanOptics).flags
        }

        val summary = engine.finishSession()

        assertTrue(SpoofFlag.NO_FACE_DETECTED in lastMissFlags)
        assertTrue(SpoofFlag.CONSECUTIVE_MISS_LIMIT_EXCEEDED in lastMissFlags)
        assertTrue(SpoofFlag.CONSECUTIVE_MISS_LIMIT_EXCEEDED in summary.triggeredFlags)
    }

    @Test
    fun `empty session returns zero score and failed verdict safely`() {
        val engine = PassiveLivenessEngine()
        engine.startSession()

        val summary = engine.finishSession()

        assertFalse(summary.isPassed)
        assertEquals(0, summary.livenessScore)
        assertEquals(0, summary.totalFrames)
        assertEquals(0, summary.framesWithFace)
        assertEquals(0f, summary.facePresenceRatio)
        assertEquals(LivenessMode.HASH_ONLY_FALLBACK, summary.modeUsed)
    }

    /**
     * Generates a synthetic 64x48 grayscale frame whose dHash matches a 6-byte pattern derived from [frameId],
     * guaranteeing at least 8 differing hash bits between any two distinct IDs in `0..63`.
     */
    private fun createDistinctFrame(frameId: Int, timestampMs: Long = frameId * 30_000L): GrayscaleFrame {
        val width = 64
        val height = 48
        val pixels = ByteArray(width * height)

        var targetHash = 0L
        for (bit in 0 until 6) {
            if (((frameId shr bit) and 1) != 0) {
                targetHash = targetHash or (0xFFL shl (bit * 8))
            }
        }

        for (gy in 0 until 8) {
            val yStart = (gy * height) / 8
            val yEnd = maxOf(yStart + 1, ((gy + 1) * height) / 8)
            var cellBrightness = 130

            for (gx in 0 until 9) {
                val xStart = (gx * width) / 9
                val xEnd = maxOf(xStart + 1, ((gx + 1) * width) / 9)
                for (y in yStart until yEnd) {
                    val rowOffset = y * width
                    for (x in xStart until xEnd) {
                        pixels[rowOffset + x] = cellBrightness.toByte()
                    }
                }
                if (gx < 8) {
                    val bitSet = ((targetHash ushr (gy * 8 + gx)) and 1L) == 1L
                    cellBrightness += if (bitSet) -15 else 15
                }
            }
        }

        val frame = GrayscaleFrame(pixels = pixels, width = width, height = height, timestampMs = timestampMs)
        assertEquals(targetHash, DHashCalculator.compute(frame))
        return frame
    }
}

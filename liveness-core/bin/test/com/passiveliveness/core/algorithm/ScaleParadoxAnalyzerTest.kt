package com.passiveliveness.core.algorithm

import com.passiveliveness.core.model.CalibrationLevel
import com.passiveliveness.core.model.FaceBox
import com.passiveliveness.core.model.OpticsData
import com.passiveliveness.core.model.OpticsStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ScaleParadoxAnalyzerTest {

    private val analyzer = ScaleParadoxAnalyzer()

    @Test
    fun `real human studying at about 1_82m classifies as valid human scale`() {
        val result = analyzer.analyze(
            faceBox = FaceBox(heightRatio = 0.075f),
            opticsData = OpticsData(
                focusDistanceDiopters = 0.55f,
                focalLengthMm = 4.5f,
                sensorAxisMm = 6.4f,
                calibrationLevel = CalibrationLevel.CALIBRATED,
            ),
        )

        assertEquals(OpticsStatus.VALID_HUMAN_SCALE, result.status)
        assertNotNull(result.estimatedFaceHeightCm)
        assertNotNull(result.focusDistanceMeters)
        assertEquals(19.39f, result.estimatedFaceHeightCm!!, 0.1f)
        assertEquals(1.82f, result.focusDistanceMeters!!, 0.1f)
    }

    @Test
    fun `laptop screen spoof at 30cm classifies as too small likely screen`() {
        val result = analyzer.analyze(
            faceBox = FaceBox(heightRatio = 0.12f),
            opticsData = OpticsData(
                focusDistanceDiopters = 3.333f,
                focalLengthMm = 4.5f,
                sensorAxisMm = 6.4f,
                calibrationLevel = CalibrationLevel.APPROXIMATE,
            ),
        )

        assertEquals(OpticsStatus.TOO_SMALL_LIKELY_SCREEN, result.status)
        assertNotNull(result.estimatedFaceHeightCm)
        assertEquals(5.12f, result.estimatedFaceHeightCm!!, 0.1f)
    }

    @Test
    fun `phone screen spoof at 20cm classifies as too small likely screen`() {
        val result = analyzer.analyze(
            faceBox = FaceBox(heightRatio = 0.10f),
            opticsData = OpticsData(
                focusDistanceDiopters = 5.0f,
                focalLengthMm = 4.5f,
                sensorAxisMm = 6.4f,
                calibrationLevel = CalibrationLevel.CALIBRATED,
            ),
        )

        assertEquals(OpticsStatus.TOO_SMALL_LIKELY_SCREEN, result.status)
        assertNotNull(result.estimatedFaceHeightCm)
        assertEquals(2.84f, result.estimatedFaceHeightCm!!, 0.1f)
    }

    @Test
    fun `broken autofocus reporting 10m distance on close face classifies as too large anomaly`() {
        val result = analyzer.analyze(
            faceBox = FaceBox(heightRatio = 0.20f),
            opticsData = OpticsData(
                focusDistanceDiopters = 0.1f,
                focalLengthMm = 4.5f,
                sensorAxisMm = 6.4f,
                calibrationLevel = CalibrationLevel.CALIBRATED,
            ),
        )

        assertEquals(OpticsStatus.TOO_LARGE_ANOMALY, result.status)
        assertNotNull(result.estimatedFaceHeightCm)
        assertEquals(10.0f, result.focusDistanceMeters!!, 0.1f)
    }

    @Test
    fun `null or uncalibrated optics gracefully return unsupported without penalty`() {
        val face = FaceBox(heightRatio = 0.08f)

        val nullOpticsResult = analyzer.analyze(faceBox = face, opticsData = null)
        assertEquals(OpticsStatus.UNSUPPORTED, nullOpticsResult.status)
        assertNull(nullOpticsResult.estimatedFaceHeightCm)
        assertNull(nullOpticsResult.focusDistanceMeters)

        val uncalibratedResult = analyzer.analyze(
            faceBox = face,
            opticsData = OpticsData(
                focusDistanceDiopters = 0.55f,
                focalLengthMm = 4.5f,
                sensorAxisMm = 6.4f,
                calibrationLevel = CalibrationLevel.UNCALIBRATED,
            ),
        )
        assertEquals(OpticsStatus.UNSUPPORTED, uncalibratedResult.status)
        assertNull(uncalibratedResult.estimatedFaceHeightCm)
        assertNull(uncalibratedResult.focusDistanceMeters)
    }

    @Test
    fun `zero negative or non-finite optics and null faceBox gracefully return invalid data`() {
        val face = FaceBox(heightRatio = 0.08f)

        val zeroDiopters = analyzer.analyze(
            faceBox = face,
            opticsData = OpticsData(0f, 4.5f, 6.4f, CalibrationLevel.CALIBRATED),
        )
        assertEquals(OpticsStatus.INVALID_DATA, zeroDiopters.status)
        assertNull(zeroDiopters.estimatedFaceHeightCm)
        assertNull(zeroDiopters.focusDistanceMeters)

        val nanDiopters = analyzer.analyze(
            faceBox = face,
            opticsData = OpticsData(Float.NaN, 4.5f, 6.4f, CalibrationLevel.CALIBRATED),
        )
        assertEquals(OpticsStatus.INVALID_DATA, nanDiopters.status)
        assertNull(nanDiopters.estimatedFaceHeightCm)
        assertNull(nanDiopters.focusDistanceMeters)

        val negativeDiopters = analyzer.analyze(
            faceBox = face,
            opticsData = OpticsData(-2.0f, 4.5f, 6.4f, CalibrationLevel.CALIBRATED),
        )
        assertEquals(OpticsStatus.INVALID_DATA, negativeDiopters.status)
        assertNull(negativeDiopters.estimatedFaceHeightCm)
        assertNull(negativeDiopters.focusDistanceMeters)

        val missingFace = analyzer.analyze(
            faceBox = null,
            opticsData = OpticsData(2.0f, 4.5f, 6.4f, CalibrationLevel.CALIBRATED),
        )
        assertEquals(OpticsStatus.INVALID_DATA, missingFace.status)
        assertNull(missingFace.estimatedFaceHeightCm)
        assertNotNull(missingFace.focusDistanceMeters)
        assertEquals(0.5f, missingFace.focusDistanceMeters!!, 0.01f)
    }
}

package com.passiveliveness.core.algorithm

import com.passiveliveness.core.model.CalibrationLevel
import com.passiveliveness.core.model.FaceBox
import com.passiveliveness.core.model.LivenessConfig
import com.passiveliveness.core.model.OpticsCheckResult
import com.passiveliveness.core.model.OpticsData
import com.passiveliveness.core.model.OpticsStatus

/**
 * Estimates physical face height in centimeters using the pinhole camera equation
 * to detect screen-replay attacks where a face is displayed on a small screen close to the lens.
 */
class ScaleParadoxAnalyzer @JvmOverloads constructor(
    private val config: LivenessConfig = LivenessConfig(),
) {

    /**
     * Evaluates physical face scale from [faceBox] and [opticsData].
     *
     * Gracefully returns [OpticsStatus.UNSUPPORTED] when optics metadata is absent or uncalibrated,
     * and [OpticsStatus.INVALID_DATA] when sensor/focus readings or face geometry are invalid.
     */
    fun analyze(faceBox: FaceBox?, opticsData: OpticsData?): OpticsCheckResult {
        if (opticsData == null || opticsData.calibrationLevel == CalibrationLevel.UNCALIBRATED) {
            return OpticsCheckResult(OpticsStatus.UNSUPPORTED, null, null)
        }

        if (!isValidPositive(opticsData.focusDistanceDiopters) ||
            !isValidPositive(opticsData.focalLengthMm) ||
            !isValidPositive(opticsData.sensorAxisMm)
        ) {
            return OpticsCheckResult(OpticsStatus.INVALID_DATA, null, null)
        }

        val focusDistanceMeters = 1.0f / opticsData.focusDistanceDiopters

        if (faceBox == null || faceBox.heightRatio <= 0f) {
            return OpticsCheckResult(OpticsStatus.INVALID_DATA, null, focusDistanceMeters)
        }

        val distanceMm = 1000.0 / opticsData.focusDistanceDiopters.toDouble()
        val imageHeightOnSensorMm = faceBox.heightRatio.toDouble() * opticsData.sensorAxisMm.toDouble()
        val realFaceHeightMm = (imageHeightOnSensorMm * distanceMm) / opticsData.focalLengthMm.toDouble()
        val realFaceHeightCm = (realFaceHeightMm / 10.0).toFloat()

        val status = when {
            realFaceHeightCm < config.minValidFaceHeightCm -> OpticsStatus.TOO_SMALL_LIKELY_SCREEN
            realFaceHeightCm > config.maxValidFaceHeightCm -> OpticsStatus.TOO_LARGE_ANOMALY
            else -> OpticsStatus.VALID_HUMAN_SCALE
        }

        return OpticsCheckResult(status, realFaceHeightCm, focusDistanceMeters)
    }

    private fun isValidPositive(value: Float): Boolean {
        return value.isFinite() && value > 0f
    }
}

package com.passiveliveness.android

import android.hardware.camera2.CameraCharacteristics
import com.passiveliveness.core.model.CalibrationLevel
import com.passiveliveness.core.model.OpticsData

/**
 * Extracts static lens characteristics and live focus distance metadata from Android Camera2
 * into pure [OpticsData] models for scale-paradox analysis.
 */
object CameraOpticsExtractor {

    /**
     * Resolves the physical sensor dimension in millimeters corresponding to the upright
     * frame's vertical height axis.
     *
     * Android [CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE] reports `(width, height)` in the
     * sensor's native landscape orientation. When [imageRotationDegrees] (typically from
     * `ImageProxy.imageInfo.rotationDegrees`, normalized modulo 360) is `90` or `270`, the upright
     * frame's height axis maps to [physicalWidthMm]; when `0` or `180`, it maps to
     * [physicalHeightMm].
     */
    @JvmStatic
    fun resolveSensorAxisMm(
        physicalWidthMm: Float,
        physicalHeightMm: Float,
        imageRotationDegrees: Int,
    ): Float {
        val normalizedRotation = ((imageRotationDegrees % 360) + 360) % 360
        return if (normalizedRotation == 90 || normalizedRotation == 270) {
            physicalWidthMm
        } else {
            physicalHeightMm
        }
    }

    /**
     * Maps Android's `LENS_INFO_FOCUS_DISTANCE_CALIBRATION` constant to core [CalibrationLevel].
     */
    @JvmStatic
    fun mapCalibrationLevel(androidCalibration: Int?): CalibrationLevel {
        return when (androidCalibration) {
            CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_CALIBRATED -> {
                CalibrationLevel.CALIBRATED
            }
            CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_APPROXIMATE -> {
                CalibrationLevel.APPROXIMATE
            }
            CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED -> {
                CalibrationLevel.UNCALIBRATED
            }
            else -> CalibrationLevel.UNKNOWN
        }
    }

    /**
     * Extracts [OpticsData] from [characteristics], a [focusDistanceDiopters] reading, and
     * [imageRotationDegrees].
     */
    @JvmStatic
    fun extractOpticsData(
        characteristics: CameraCharacteristics,
        focusDistanceDiopters: Float?,
        imageRotationDegrees: Int,
    ): OpticsData {
        val focalLengthMm = characteristics
            .get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.firstOrNull() ?: 0f

        val sensorSize = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val sensorAxisMm = if (sensorSize != null) {
            resolveSensorAxisMm(sensorSize.width, sensorSize.height, imageRotationDegrees)
        } else {
            0f
        }

        val calibrationLevel = mapCalibrationLevel(
            characteristics.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION),
        )

        return OpticsData(
            focusDistanceDiopters = focusDistanceDiopters ?: 0f,
            focalLengthMm = focalLengthMm,
            sensorAxisMm = sensorAxisMm,
            calibrationLevel = calibrationLevel,
        )
    }

    /**
     * Convenience overload that reads the latest non-stale focus distance from [tracker] and
     * combines it with static lens metadata from [characteristics].
     */
    @JvmStatic
    @JvmOverloads
    fun extractOpticsData(
        characteristics: CameraCharacteristics,
        tracker: FocusDistanceTracker,
        imageRotationDegrees: Int,
        maxAgeMs: Long = 5000L,
    ): OpticsData {
        return extractOpticsData(
            characteristics = characteristics,
            focusDistanceDiopters = tracker.getLatestFocusDistance(maxAgeMs),
            imageRotationDegrees = imageRotationDegrees,
        )
    }

    /**
     * Returns `true` if [characteristics] exposes calibrated/approximate focus distance,
     * positive focal length, positive sensor physical size, and non-fixed focus optics.
     */
    @JvmStatic
    fun isOpticsSupported(characteristics: CameraCharacteristics): Boolean {
        val calibrationLevel = mapCalibrationLevel(
            characteristics.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION),
        )
        if (calibrationLevel != CalibrationLevel.CALIBRATED &&
            calibrationLevel != CalibrationLevel.APPROXIMATE
        ) {
            return false
        }

        val minFocusDistance = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        if (minFocusDistance != null && minFocusDistance <= 0f) {
            return false
        }

        val focalLengthMm = characteristics
            .get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            ?.firstOrNull() ?: 0f
        val sensorSize = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)

        return focalLengthMm > 0f &&
            sensorSize != null &&
            sensorSize.width > 0f &&
            sensorSize.height > 0f
    }
}

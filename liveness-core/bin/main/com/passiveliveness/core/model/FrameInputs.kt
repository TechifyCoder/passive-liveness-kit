package com.passiveliveness.core.model

private const val MIN_FRAME_WIDTH = 9
private const val MIN_FRAME_HEIGHT = 8

/**
 * Hardware focus distance calibration reliability reported by the camera subsystem.
 */
enum class CalibrationLevel {
    CALIBRATED,
    APPROXIMATE,
    UNCALIBRATED,
    UNKNOWN,
}

/**
 * Raw 8-bit grayscale frame buffer ready for dHash computation.
 *
 * @property pixels Row-major unsigned 8-bit luminance pixels (`size == width * height`).
 * @property width Frame width in pixels (must be >= 9 for 9x8 dHash downscaling).
 * @property height Frame height in pixels (must be >= 8 for 9x8 dHash downscaling).
 * @property timestampMs Capture timestamp in epoch milliseconds.
 */
class GrayscaleFrame @JvmOverloads constructor(
    val pixels: ByteArray,
    val width: Int,
    val height: Int,
    val timestampMs: Long = System.currentTimeMillis(),
) {
    init {
        require(width >= MIN_FRAME_WIDTH) {
            "width must be >= $MIN_FRAME_WIDTH, got $width"
        }
        require(height >= MIN_FRAME_HEIGHT) {
            "height must be >= $MIN_FRAME_HEIGHT, got $height"
        }
        val expectedPixelCount = width.toLong() * height.toLong()
        require(pixels.size.toLong() == expectedPixelCount) {
            "pixels.size (${pixels.size}) must equal width * height ($width * $height = $expectedPixelCount)"
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GrayscaleFrame) return false
        if (width != other.width) return false
        if (height != other.height) return false
        if (timestampMs != other.timestampMs) return false
        if (!pixels.contentEquals(other.pixels)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = pixels.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + timestampMs.hashCode()
        return result
    }

    override fun toString(): String {
        return "GrayscaleFrame(width=$width, height=$height, pixelCount=${pixels.size}, timestampMs=$timestampMs)"
    }
}

/**
 * Normalized bounding-box height and detection confidence for a detected face in a frame.
 *
 * @property heightRatio Face height divided by frame height, normalized to `0.0..1.0`.
 * @property confidence Detector confidence score, normalized to `0.0..1.0`.
 */
data class FaceBox @JvmOverloads constructor(
    val heightRatio: Float,
    val confidence: Float = 1.0f,
) {
    init {
        require(heightRatio in 0.0f..1.0f) {
            "heightRatio must be in 0.0..1.0, got $heightRatio"
        }
        require(confidence in 0.0f..1.0f) {
            "confidence must be in 0.0..1.0, got $confidence"
        }
    }
}

/**
 * Camera optics metadata used by pinhole scale analysis.
 *
 * Non-positive or uncalibrated hardware values are permitted here and handled gracefully
 * as unsupported/invalid optics during scale analysis.
 *
 * @property focusDistanceDiopters Focus distance in diopters (`1000.0 / distanceMm`).
 * @property focalLengthMm Physical lens focal length in millimeters.
 * @property sensorAxisMm Physical sensor dimension in millimeters aligned with frame height.
 * @property calibrationLevel Hardware calibration level for lens focus distance.
 */
data class OpticsData @JvmOverloads constructor(
    val focusDistanceDiopters: Float,
    val focalLengthMm: Float,
    val sensorAxisMm: Float,
    val calibrationLevel: CalibrationLevel = CalibrationLevel.UNKNOWN,
)

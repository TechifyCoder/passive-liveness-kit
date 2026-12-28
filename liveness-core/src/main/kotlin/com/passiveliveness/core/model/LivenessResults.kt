package com.passiveliveness.core.model

/**
 * Outcome of pinhole-optics scale verification for a single frame.
 */
enum class OpticsStatus {
    VALID_HUMAN_SCALE,
    TOO_SMALL_LIKELY_SCREEN,
    TOO_LARGE_ANOMALY,
    UNSUPPORTED,
    INVALID_DATA,
}

/**
 * Active verification pipeline mode used during frame or session evaluation.
 */
enum class LivenessMode {
    FULL_OPTICS_AND_HASH,
    HASH_ONLY_FALLBACK,
}

/**
 * Spoof or session-integrity anomalies detected by passive liveness analysis.
 */
enum class SpoofFlag {
    SCREEN_SCALE_PARADOX,
    STATIC_IMAGE_FROZEN,
    INTRA_SESSION_LOOP,
    CROSS_DAY_REPLAY,
    NO_FACE_DETECTED,
    CONSECUTIVE_MISS_LIMIT_EXCEEDED,
    LOW_FACE_PRESENCE,
}

/**
 * Result of pinhole scale estimation for a single frame.
 *
 * @property status Classification of the estimated physical face height.
 * @property estimatedFaceHeightCm Computed physical face height in centimeters, or `null` when unavailable.
 * @property focusDistanceMeters Computed focus distance in meters (`1.0 / focusDistanceDiopters`), or `null` when unavailable.
 */
data class OpticsCheckResult(
    val status: OpticsStatus,
    val estimatedFaceHeightCm: Float?,
    val focusDistanceMeters: Float?,
)

/**
 * Result of 64-bit dHash temporal and historical replay analysis for a single frame.
 *
 * @property frameHash Computed 64-bit perceptual dHash for the frame.
 * @property minDistanceToPrevious Minimum Hamming distance to prior session hashes, or `null` on the first frame.
 * @property isStaticFlagged `true` when consecutive virtually frozen frames exceeded the static threshold.
 * @property isLoopDetected `true` when a repeating sequence of frames was detected within the session.
 * @property isCrossDayReplayDetected `true` when historical replay matches reached the configured threshold.
 */
data class DHashCheckResult(
    val frameHash: Long,
    val minDistanceToPrevious: Int?,
    val isStaticFlagged: Boolean,
    val isLoopDetected: Boolean,
    val isCrossDayReplayDetected: Boolean,
)

/**
 * Per-frame evaluation output produced by the passive liveness session engine.
 *
 * @property frameIndex Zero-based index of the evaluated frame in the session.
 * @property timestampMs Capture timestamp associated with the frame.
 * @property faceDetected Whether a face bounding box was supplied for this frame.
 * @property opticsResult Outcome of pinhole optics scale verification.
 * @property hashResult Outcome of dHash temporal and cross-day replay checks.
 * @property flags All spoof or presence flags triggered at or up to this frame.
 * @property modeUsed Operating mode active for this frame check.
 */
data class FrameCheckResult(
    val frameIndex: Int,
    val timestampMs: Long,
    val faceDetected: Boolean,
    val opticsResult: OpticsCheckResult,
    val hashResult: DHashCheckResult,
    val flags: Set<SpoofFlag>,
    val modeUsed: LivenessMode,
)

/**
 * Aggregate liveness verdict and telemetry summary for a completed session.
 *
 * @property totalFrames Total number of frames processed during the session.
 * @property framesWithFace Number of frames where a face was detected.
 * @property facePresenceRatio Ratio of frames with a face detected (`0.0..1.0`).
 * @property livenessScore Final liveness score in `0..100`.
 * @property isPassed Whether the session met passing score and anti-spoof requirements.
 * @property modeUsed Dominant verification mode used for the session.
 * @property triggeredFlags Distinct spoof or presence flags triggered during the session.
 * @property opticsSpoofFrameCount Count of frames classified as scale-paradox anomalies.
 * @property opticsValidFrameCount Count of frames classified as valid human physical scale.
 * @property sessionHashes Ordered array of 64-bit frame dHashes collected during the session.
 */
data class SessionSummary(
    val totalFrames: Int,
    val framesWithFace: Int,
    val facePresenceRatio: Float,
    val livenessScore: Int,
    val isPassed: Boolean,
    val modeUsed: LivenessMode,
    val triggeredFlags: Set<SpoofFlag>,
    val opticsSpoofFrameCount: Int,
    val opticsValidFrameCount: Int,
    val sessionHashes: LongArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SessionSummary) return false
        if (totalFrames != other.totalFrames) return false
        if (framesWithFace != other.framesWithFace) return false
        if (facePresenceRatio != other.facePresenceRatio) return false
        if (livenessScore != other.livenessScore) return false
        if (isPassed != other.isPassed) return false
        if (modeUsed != other.modeUsed) return false
        if (triggeredFlags != other.triggeredFlags) return false
        if (opticsSpoofFrameCount != other.opticsSpoofFrameCount) return false
        if (opticsValidFrameCount != other.opticsValidFrameCount) return false
        if (!sessionHashes.contentEquals(other.sessionHashes)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = totalFrames
        result = 31 * result + framesWithFace
        result = 31 * result + facePresenceRatio.hashCode()
        result = 31 * result + livenessScore
        result = 31 * result + isPassed.hashCode()
        result = 31 * result + modeUsed.hashCode()
        result = 31 * result + triggeredFlags.hashCode()
        result = 31 * result + opticsSpoofFrameCount
        result = 31 * result + opticsValidFrameCount
        result = 31 * result + sessionHashes.contentHashCode()
        return result
    }
}

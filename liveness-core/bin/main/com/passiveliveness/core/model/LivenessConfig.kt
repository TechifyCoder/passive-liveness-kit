package com.passiveliveness.core.model

/**
 * Configuration parameters controlling passive liveness verification thresholds and scoring rules.
 *
 * Designed for long-duration, low-frequency camera sessions (e.g., 1 frame every 30-50 seconds
 * over a 30-minute session) without falsely penalizing still, attentive users.
 */
data class LivenessConfig @JvmOverloads constructor(
    val minValidFaceHeightCm: Float = 11.0f,
    val maxValidFaceHeightCm: Float = 35.0f,
    val staticHammingThreshold: Int = 1,
    val maxConsecutiveStaticFrames: Int = 4,
    val loopHammingThreshold: Int = 4,
    val minLoopSequenceLength: Int = 3,
    val crossDayHammingThreshold: Int = 4,
    val minCrossDayMatchesToFlag: Int = 3,
    val maxConsecutiveFaceMisses: Int = 4,
    val minFacePresenceRatio: Float = 0.70f,
    val minPassScore: Int = 65,
    val minOpticsSpoofFramesToFlag: Int = 2,
) {
    init {
        require(minValidFaceHeightCm.isFinite() && minValidFaceHeightCm > 0f) {
            "minValidFaceHeightCm must be finite and > 0, got $minValidFaceHeightCm"
        }
        require(maxValidFaceHeightCm.isFinite() && maxValidFaceHeightCm > minValidFaceHeightCm) {
            "maxValidFaceHeightCm ($maxValidFaceHeightCm) must be finite and > minValidFaceHeightCm ($minValidFaceHeightCm)"
        }
        require(staticHammingThreshold in 0..64) {
            "staticHammingThreshold must be in 0..64, got $staticHammingThreshold"
        }
        require(maxConsecutiveStaticFrames >= 2) {
            "maxConsecutiveStaticFrames must be >= 2, got $maxConsecutiveStaticFrames"
        }
        require(loopHammingThreshold in 0..64) {
            "loopHammingThreshold must be in 0..64, got $loopHammingThreshold"
        }
        require(minLoopSequenceLength >= 2) {
            "minLoopSequenceLength must be >= 2, got $minLoopSequenceLength"
        }
        require(crossDayHammingThreshold in 0..64) {
            "crossDayHammingThreshold must be in 0..64, got $crossDayHammingThreshold"
        }
        require(minCrossDayMatchesToFlag >= 1) {
            "minCrossDayMatchesToFlag must be >= 1, got $minCrossDayMatchesToFlag"
        }
        require(maxConsecutiveFaceMisses >= 1) {
            "maxConsecutiveFaceMisses must be >= 1, got $maxConsecutiveFaceMisses"
        }
        require(minFacePresenceRatio in 0.0f..1.0f) {
            "minFacePresenceRatio must be in 0.0..1.0, got $minFacePresenceRatio"
        }
        require(minPassScore in 0..100) {
            "minPassScore must be in 0..100, got $minPassScore"
        }
        require(minOpticsSpoofFramesToFlag >= 1) {
            "minOpticsSpoofFramesToFlag must be >= 1, got $minOpticsSpoofFramesToFlag"
        }
    }
}

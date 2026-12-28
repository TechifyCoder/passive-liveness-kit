package com.passiveliveness.core.engine

import com.passiveliveness.core.algorithm.DHashCalculator
import com.passiveliveness.core.algorithm.ScaleParadoxAnalyzer
import com.passiveliveness.core.algorithm.TemporalHashAnalyzer
import com.passiveliveness.core.model.DHashCheckResult
import com.passiveliveness.core.model.FaceBox
import com.passiveliveness.core.model.FrameCheckResult
import com.passiveliveness.core.model.GrayscaleFrame
import com.passiveliveness.core.model.LivenessConfig
import com.passiveliveness.core.model.LivenessMode
import com.passiveliveness.core.model.OpticsCheckResult
import com.passiveliveness.core.model.OpticsData
import com.passiveliveness.core.model.OpticsStatus
import com.passiveliveness.core.model.SessionSummary
import com.passiveliveness.core.model.SpoofFlag

/**
 * Stateful session coordinator combining temporal dHash replay detection, pinhole optics
 * scale verification, and face-presence tracking for long-duration passive liveness checks.
 */
class PassiveLivenessEngine @JvmOverloads constructor(
    private val config: LivenessConfig = LivenessConfig(),
) {
    private val temporalHashAnalyzer = TemporalHashAnalyzer(config)
    private val scaleParadoxAnalyzer = ScaleParadoxAnalyzer(config)

    private var totalFrames = 0
    private var framesWithFace = 0
    private var currentConsecutiveMisses = 0
    private var maxConsecutiveMissesObserved = 0
    private var opticsValidFrameCount = 0
    private var opticsSpoofFrameCount = 0
    private var staticFlagTriggered = false
    private var loopFlagTriggered = false
    private var crossDayFlagTriggered = false

    /**
     * Resets all session state and starts a new liveness session, optionally seeded with
     * historical dHashes from previous days for cross-day replay detection.
     */
    @Synchronized
    @JvmOverloads
    fun startSession(historicalHashes: LongArray = LongArray(0)) {
        totalFrames = 0
        framesWithFace = 0
        currentConsecutiveMisses = 0
        maxConsecutiveMissesObserved = 0
        opticsValidFrameCount = 0
        opticsSpoofFrameCount = 0
        staticFlagTriggered = false
        loopFlagTriggered = false
        crossDayFlagTriggered = false
        temporalHashAnalyzer.reset(historicalHashes)
    }

    /**
     * Evaluates a single captured [frame] alongside optional [faceBox] and [opticsData].
     */
    @Synchronized
    @JvmOverloads
    fun processFrame(
        frame: GrayscaleFrame,
        faceBox: FaceBox?,
        opticsData: OpticsData? = null,
    ): FrameCheckResult {
        val frameIndex = totalFrames
        totalFrames++

        val faceDetected = faceBox != null
        updateFacePresence(faceDetected)

        val hash = DHashCalculator.compute(frame)
        val hashResult = temporalHashAnalyzer.analyze(hash)
        updateTemporalFlags(hashResult)

        val opticsResult = scaleParadoxAnalyzer.analyze(faceBox, opticsData)
        updateOpticsCounters(opticsResult.status)

        val modeUsed = resolveFrameMode(opticsResult.status)
        val frameFlags = collectFrameFlags(faceDetected, opticsResult, hashResult)

        return FrameCheckResult(
            frameIndex = frameIndex,
            timestampMs = frame.timestampMs,
            faceDetected = faceDetected,
            opticsResult = opticsResult,
            hashResult = hashResult,
            flags = frameFlags,
            modeUsed = modeUsed,
        )
    }

    /**
     * Aggregates all processed frames into a final `0..100` score and [SessionSummary].
     */
    @Synchronized
    fun finishSession(): SessionSummary {
        if (totalFrames == 0) {
            return SessionSummary(
                totalFrames = 0,
                framesWithFace = 0,
                facePresenceRatio = 0f,
                livenessScore = 0,
                isPassed = false,
                modeUsed = LivenessMode.HASH_ONLY_FALLBACK,
                triggeredFlags = emptySet(),
                opticsSpoofFrameCount = 0,
                opticsValidFrameCount = 0,
                sessionHashes = temporalHashAnalyzer.exportSessionHashes(),
            )
        }

        val facePresenceRatio = framesWithFace.toFloat() / totalFrames.toFloat()
        val modeUsed = if ((opticsValidFrameCount + opticsSpoofFrameCount) > 0) {
            LivenessMode.FULL_OPTICS_AND_HASH
        } else {
            LivenessMode.HASH_ONLY_FALLBACK
        }
        val triggeredFlags = aggregateSessionFlags(facePresenceRatio)
        val livenessScore = computeLivenessScore(triggeredFlags, facePresenceRatio)
        val isPassed = livenessScore >= config.minPassScore &&
            SpoofFlag.SCREEN_SCALE_PARADOX !in triggeredFlags &&
            SpoofFlag.INTRA_SESSION_LOOP !in triggeredFlags &&
            SpoofFlag.CROSS_DAY_REPLAY !in triggeredFlags

        return SessionSummary(
            totalFrames = totalFrames,
            framesWithFace = framesWithFace,
            facePresenceRatio = facePresenceRatio,
            livenessScore = livenessScore,
            isPassed = isPassed,
            modeUsed = modeUsed,
            triggeredFlags = triggeredFlags,
            opticsSpoofFrameCount = opticsSpoofFrameCount,
            opticsValidFrameCount = opticsValidFrameCount,
            sessionHashes = temporalHashAnalyzer.exportSessionHashes(),
        )
    }

    /**
     * Clears all session counters, flags, and hash history.
     */
    @Synchronized
    fun reset() {
        startSession()
    }

    private fun updateFacePresence(faceDetected: Boolean) {
        if (faceDetected) {
            framesWithFace++
            currentConsecutiveMisses = 0
        } else {
            currentConsecutiveMisses++
            if (currentConsecutiveMisses > maxConsecutiveMissesObserved) {
                maxConsecutiveMissesObserved = currentConsecutiveMisses
            }
        }
    }

    private fun updateTemporalFlags(hashResult: DHashCheckResult) {
        if (hashResult.isStaticFlagged) staticFlagTriggered = true
        if (hashResult.isLoopDetected) loopFlagTriggered = true
        if (hashResult.isCrossDayReplayDetected) crossDayFlagTriggered = true
    }

    private fun updateOpticsCounters(status: OpticsStatus) {
        when (status) {
            OpticsStatus.VALID_HUMAN_SCALE -> opticsValidFrameCount++
            OpticsStatus.TOO_SMALL_LIKELY_SCREEN -> opticsSpoofFrameCount++
            OpticsStatus.TOO_LARGE_ANOMALY,
            OpticsStatus.UNSUPPORTED,
            OpticsStatus.INVALID_DATA,
            -> Unit
        }
    }

    private fun resolveFrameMode(status: OpticsStatus): LivenessMode {
        return when (status) {
            OpticsStatus.VALID_HUMAN_SCALE,
            OpticsStatus.TOO_SMALL_LIKELY_SCREEN,
            OpticsStatus.TOO_LARGE_ANOMALY,
            -> LivenessMode.FULL_OPTICS_AND_HASH
            OpticsStatus.UNSUPPORTED,
            OpticsStatus.INVALID_DATA,
            -> LivenessMode.HASH_ONLY_FALLBACK
        }
    }

    private fun collectFrameFlags(
        faceDetected: Boolean,
        opticsResult: OpticsCheckResult,
        hashResult: DHashCheckResult,
    ): Set<SpoofFlag> {
        val flags = mutableSetOf<SpoofFlag>()
        if (!faceDetected) flags.add(SpoofFlag.NO_FACE_DETECTED)
        if (currentConsecutiveMisses > config.maxConsecutiveFaceMisses) {
            flags.add(SpoofFlag.CONSECUTIVE_MISS_LIMIT_EXCEEDED)
        }
        if (opticsResult.status == OpticsStatus.TOO_SMALL_LIKELY_SCREEN) {
            flags.add(SpoofFlag.SCREEN_SCALE_PARADOX)
        }
        if (hashResult.isStaticFlagged) flags.add(SpoofFlag.STATIC_IMAGE_FROZEN)
        if (hashResult.isLoopDetected) flags.add(SpoofFlag.INTRA_SESSION_LOOP)
        if (hashResult.isCrossDayReplayDetected) flags.add(SpoofFlag.CROSS_DAY_REPLAY)
        return flags
    }

    private fun aggregateSessionFlags(facePresenceRatio: Float): Set<SpoofFlag> {
        val triggered = mutableSetOf<SpoofFlag>()
        if (opticsSpoofFrameCount >= config.minOpticsSpoofFramesToFlag) {
            triggered.add(SpoofFlag.SCREEN_SCALE_PARADOX)
        }
        if (staticFlagTriggered) triggered.add(SpoofFlag.STATIC_IMAGE_FROZEN)
        if (loopFlagTriggered) triggered.add(SpoofFlag.INTRA_SESSION_LOOP)
        if (crossDayFlagTriggered) triggered.add(SpoofFlag.CROSS_DAY_REPLAY)
        if (maxConsecutiveMissesObserved > config.maxConsecutiveFaceMisses) {
            triggered.add(SpoofFlag.CONSECUTIVE_MISS_LIMIT_EXCEEDED)
        }
        if (facePresenceRatio < config.minFacePresenceRatio) {
            triggered.add(SpoofFlag.LOW_FACE_PRESENCE)
        }
        return triggered
    }

    private fun computeLivenessScore(triggeredFlags: Set<SpoofFlag>, facePresenceRatio: Float): Int {
        var score = 100
        if (SpoofFlag.SCREEN_SCALE_PARADOX in triggeredFlags) score -= 60
        if (SpoofFlag.INTRA_SESSION_LOOP in triggeredFlags) score -= 50
        if (SpoofFlag.CROSS_DAY_REPLAY in triggeredFlags) score -= 50
        if (SpoofFlag.STATIC_IMAGE_FROZEN in triggeredFlags) score -= 40
        if (SpoofFlag.CONSECUTIVE_MISS_LIMIT_EXCEEDED in triggeredFlags) score -= 25
        if (SpoofFlag.LOW_FACE_PRESENCE in triggeredFlags) {
            val penalty = ((config.minFacePresenceRatio - facePresenceRatio) * 100).toInt().coerceIn(10, 40)
            score -= penalty
        }
        return score.coerceIn(0, 100)
    }
}

package com.passiveliveness.core.algorithm

import com.passiveliveness.core.model.DHashCheckResult
import com.passiveliveness.core.model.LivenessConfig

/**
 * Stateful temporal analyzer for sequences of 64-bit dHashes across a camera session.
 *
 * Detects frozen/static images, intra-session video loops, and cross-day replay attacks
 * while avoiding false positives when a real user sits attentively still.
 */
class TemporalHashAnalyzer @JvmOverloads constructor(
    private val config: LivenessConfig = LivenessConfig(),
) {
    private val sessionHashes = ArrayList<Long>()
    private var historicalHashes: LongArray = LongArray(0)
    private var consecutiveStaticCount = 0
    private var crossDayMatchCount = 0

    /**
     * Clears current session state and optionally installs historical hashes from prior sessions
     * for cross-day replay detection.
     */
    @JvmOverloads
    fun reset(historicalHashes: LongArray = LongArray(0)) {
        sessionHashes.clear()
        this.historicalHashes = historicalHashes.copyOf()
        consecutiveStaticCount = 0
        crossDayMatchCount = 0
    }

    /**
     * Evaluates the next [frameHash] in chronological session order and updates analyzer state.
     */
    fun analyze(frameHash: Long): DHashCheckResult {
        val distToPrev = if (sessionHashes.isNotEmpty()) {
            DHashCalculator.hammingDistance(frameHash, sessionHashes.last())
        } else {
            null
        }

        if (distToPrev != null && distToPrev <= config.staticHammingThreshold) {
            consecutiveStaticCount++
        } else {
            consecutiveStaticCount = 0
        }
        val isStaticFlagged = consecutiveStaticCount >= config.maxConsecutiveStaticFrames

        sessionHashes.add(frameHash)

        val isLoopDetected = detectIntraSessionLoop()

        if (historicalHashes.isNotEmpty() && matchesAnyHistoricalHash(frameHash)) {
            crossDayMatchCount++
        }
        val isCrossDayReplayDetected = crossDayMatchCount >= config.minCrossDayMatchesToFlag

        return DHashCheckResult(
            frameHash = frameHash,
            minDistanceToPrevious = distToPrev,
            isStaticFlagged = isStaticFlagged,
            isLoopDetected = isLoopDetected,
            isCrossDayReplayDetected = isCrossDayReplayDetected,
        )
    }

    /**
     * Returns a snapshot copy of all 64-bit dHashes observed in the current session.
     */
    fun exportSessionHashes(): LongArray {
        return sessionHashes.toLongArray()
    }

    private fun detectIntraSessionLoop(): Boolean {
        val windowLength = config.minLoopSequenceLength
        if (sessionHashes.size < windowLength * 2) return false

        val latestStart = sessionHashes.size - windowLength
        if (!hasNonStaticMotion(latestStart, windowLength)) return false

        val maxStart = sessionHashes.size - 2 * windowLength
        for (candidateStart in 0..maxStart) {
            if (windowsMatch(candidateStart, latestStart, windowLength)) {
                return true
            }
        }
        return false
    }

    private fun hasNonStaticMotion(windowStart: Int, length: Int): Boolean {
        for (offset in 0 until (length - 1)) {
            val distance = DHashCalculator.hammingDistance(
                sessionHashes[windowStart + offset],
                sessionHashes[windowStart + offset + 1],
            )
            if (distance > config.staticHammingThreshold) {
                return true
            }
        }
        return false
    }

    private fun windowsMatch(firstStart: Int, secondStart: Int, length: Int): Boolean {
        for (offset in 0 until length) {
            val distance = DHashCalculator.hammingDistance(
                sessionHashes[firstStart + offset],
                sessionHashes[secondStart + offset],
            )
            if (distance > config.loopHammingThreshold) {
                return false
            }
        }
        return true
    }

    private fun matchesAnyHistoricalHash(frameHash: Long): Boolean {
        for (historicalHash in historicalHashes) {
            if (DHashCalculator.hammingDistance(frameHash, historicalHash) <= config.crossDayHammingThreshold) {
                return true
            }
        }
        return false
    }
}

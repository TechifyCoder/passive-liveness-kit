package com.passiveliveness.android

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import com.passiveliveness.core.engine.PassiveLivenessEngine
import com.passiveliveness.core.model.FaceBox
import com.passiveliveness.core.model.FrameCheckResult
import com.passiveliveness.core.model.LivenessConfig
import com.passiveliveness.core.model.OpticsData
import com.passiveliveness.core.model.SessionSummary

/**
 * Thin Android facade delegating Android [Bitmap] and CameraX [ImageProxy] frames
 * to the pure Kotlin [PassiveLivenessEngine].
 */
class AndroidLivenessAdapter @JvmOverloads constructor(
    config: LivenessConfig = LivenessConfig(),
) {
    private val engine = PassiveLivenessEngine(config)

    /**
     * Starts a new passive liveness session, optionally seeded with historical dHashes
     * from prior sessions for cross-day replay detection.
     */
    @JvmOverloads
    fun startSession(historicalHashes: LongArray = LongArray(0)) {
        engine.startSession(historicalHashes)
    }

    /**
     * Converts [bitmap] to a grayscale frame (without recycling it) and evaluates it
     * in the active session.
     */
    @JvmOverloads
    fun processBitmap(
        bitmap: Bitmap,
        faceBox: FaceBox?,
        opticsData: OpticsData? = null,
        timestampMs: Long = System.currentTimeMillis(),
    ): FrameCheckResult {
        val frame = FrameConverters.fromBitmap(bitmap, timestampMs)
        return engine.processFrame(frame, faceBox, opticsData)
    }

    /**
     * Converts [imageProxy]'s Y-plane to a grayscale frame (without closing it) and evaluates it
     * in the active session.
     */
    @JvmOverloads
    fun processImageProxy(
        imageProxy: ImageProxy,
        faceBox: FaceBox?,
        opticsData: OpticsData? = null,
        timestampMs: Long = System.currentTimeMillis(),
    ): FrameCheckResult {
        val frame = FrameConverters.fromImageProxy(imageProxy, timestampMs)
        return engine.processFrame(frame, faceBox, opticsData)
    }

    /**
     * Finalizes the current session and returns the aggregated [SessionSummary].
     */
    fun finishSession(): SessionSummary {
        return engine.finishSession()
    }

    /**
     * Resets all session counters, flags, and hash history.
     */
    fun reset() {
        engine.reset()
    }
}

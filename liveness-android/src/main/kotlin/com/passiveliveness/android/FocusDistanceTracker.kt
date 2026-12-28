package com.passiveliveness.android

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult

/**
 * Thread-safe [CameraCaptureSession.CaptureCallback] that captures the latest
 * [CaptureResult.LENS_FOCUS_DISTANCE] reading (in diopters) from Camera2 / CameraX sessions.
 *
 * Attach to a CameraX use case builder via:
 * `Camera2Interop.Extender(builder).setSessionCaptureCallback(tracker)`
 */
class FocusDistanceTracker : CameraCaptureSession.CaptureCallback() {

    @Volatile
    var latestFocusDistanceDiopters: Float? = null
        private set

    @Volatile
    var lastUpdatedTimestampMs: Long = 0L
        private set

    override fun onCaptureCompleted(
        session: CameraCaptureSession,
        request: CaptureRequest,
        result: TotalCaptureResult,
    ) {
        val focusDistance = result.get(CaptureResult.LENS_FOCUS_DISTANCE)
        if (focusDistance != null) {
            latestFocusDistanceDiopters = focusDistance
            lastUpdatedTimestampMs = System.currentTimeMillis()
        }
    }

    /**
     * Clears any cached focus distance and timestamp.
     */
    fun reset() {
        lastUpdatedTimestampMs = 0L
        latestFocusDistanceDiopters = null
    }

    /**
     * Returns the latest focus distance in diopters if captured within [maxAgeMs],
     * or `null` if missing or stale.
     */
    @JvmOverloads
    fun getLatestFocusDistance(maxAgeMs: Long = DEFAULT_MAX_AGE_MS): Float? {
        require(maxAgeMs >= 0L) { "maxAgeMs must be >= 0, got $maxAgeMs" }
        val distance = latestFocusDistanceDiopters ?: return null
        val updatedAt = lastUpdatedTimestampMs
        if (updatedAt <= 0L) return null

        val ageMs = System.currentTimeMillis() - updatedAt
        return if (ageMs <= maxAgeMs) distance else null
    }

    private companion object {
        private const val DEFAULT_MAX_AGE_MS = 5000L
    }
}

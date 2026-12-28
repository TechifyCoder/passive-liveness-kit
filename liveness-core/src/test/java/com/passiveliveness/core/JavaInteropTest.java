package com.passiveliveness.core;

import com.passiveliveness.core.algorithm.DHashCalculator;
import com.passiveliveness.core.model.FaceBox;
import com.passiveliveness.core.model.FrameCheckResult;
import com.passiveliveness.core.model.GrayscaleFrame;
import com.passiveliveness.core.model.LivenessConfig;
import com.passiveliveness.core.model.LivenessMode;
import com.passiveliveness.core.model.SessionSummary;
import com.passiveliveness.core.engine.PassiveLivenessEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaInteropTest {

    @Test
    void javaCallersCanUseDefaultOverloadsCleanly() {
        LivenessConfig config = new LivenessConfig();
        PassiveLivenessEngine engine = new PassiveLivenessEngine();
        PassiveLivenessEngine configuredEngine = new PassiveLivenessEngine(config);

        byte[] bytes = new byte[32 * 24];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) ((i * 7) & 0xFF);
        }

        GrayscaleFrame frame = new GrayscaleFrame(bytes, 32, 24);
        FaceBox box = new FaceBox(0.08f);

        long hash = DHashCalculator.compute(frame);
        assertEquals(0, DHashCalculator.hammingDistance(hash, hash));

        engine.startSession();
        FrameCheckResult result = engine.processFrame(frame, box);
        SessionSummary summary = engine.finishSession();

        assertEquals(0, result.getFrameIndex());
        assertTrue(result.getFaceDetected());
        assertEquals(LivenessMode.HASH_ONLY_FALLBACK, result.getModeUsed());
        assertEquals(1, summary.getTotalFrames());
        assertEquals(100, summary.getLivenessScore());
        assertTrue(summary.isPassed());

        configuredEngine.startSession();
        configuredEngine.reset();
    }
}

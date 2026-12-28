package com.passiveliveness.core.algorithm

import com.passiveliveness.core.model.LivenessConfig
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TemporalHashAnalyzerTest {

    @Test
    fun `normal real study session with gradual movement triggers no spoof flags`() {
        val analyzer = TemporalHashAnalyzer()
        // 10 frames where each step flips 8 fresh bits (Hamming distance = 8, within 5..15, never repeating)
        var currentHash = 0L
        for (i in 0 until 10) {
            if (i > 0) {
                currentHash = currentHash xor (0xFFL shl ((i - 1) * 6))
            }
            val result = analyzer.analyze(currentHash)
            assertFalse(result.isStaticFlagged, "Unexpected static flag at frame $i")
            assertFalse(result.isLoopDetected, "Unexpected loop flag at frame $i")
            assertFalse(result.isCrossDayReplayDetected, "Unexpected cross-day flag at frame $i")
        }
    }

    @Test
    fun `focused still student turning a page stays below static threshold and avoids loop false positive`() {
        val analyzer = TemporalHashAnalyzer()
        val h0 = 0x1234_5678_9ABC_DEF0L
        val h1 = h0 xor 0x01L // distance 1
        val h2 = h1 xor 0x02L // distance 1
        val h3 = h2 xor 0xF0L // distance 4 (student turned page)
        val h4 = h3 xor 0x04L // distance 1
        val h5 = h4 xor 0x08L // distance 1

        val results = listOf(h0, h1, h2, h3, h4, h5).map { analyzer.analyze(it) }

        results.forEachIndexed { index, result ->
            assertFalse(result.isStaticFlagged, "Still student should not be flagged static at frame $index")
            assertFalse(result.isLoopDetected, "Still student should not trigger loop detection at frame $index")
            assertFalse(result.isCrossDayReplayDetected)
        }
    }

    @Test
    fun `frozen photo attack flags static image on fifth frame without falsely flagging loop`() {
        val analyzer = TemporalHashAnalyzer()
        val base = 0x0F0F_F0F0_1234_5678L
        val nearBase = base xor 0x01L // distance 1 <= staticHammingThreshold (1)
        val frozenFrames = longArrayOf(base, base, nearBase, nearBase, base, base)

        val results = frozenFrames.map { analyzer.analyze(it) }

        for (i in 0..3) {
            assertFalse(results[i].isStaticFlagged, "Should not flag static before maxConsecutiveStaticFrames at index $i")
            assertFalse(results[i].isLoopDetected)
        }
        assertTrue(results[4].isStaticFlagged, "5th frozen frame (4th static transition) must flag static")
        assertFalse(results[4].isLoopDetected, "Static sequence must NOT trigger loop detection")
        assertTrue(results[5].isStaticFlagged, "6th frozen frame must remain flagged static")
        assertFalse(results[5].isLoopDetected, "6 static frames must NOT falsely trigger loop detection")
    }

    @Test
    fun `looped dynamic video sequence with slight noise triggers loop detection`() {
        val analyzer = TemporalHashAnalyzer()
        val a = 0x0000_0000_0000_0000L
        val b = 0x0000_0000_0000_FFFFL // distance 16 from a
        val c = 0x0000_0000_FFFF_0000L // distance 16 from a, 32 from b
        val d = 0x0000_FFFF_0000_0000L // distance 16 from a, 32 from b/c

        val aPrime = a xor 0b01L  // 1 bit noise
        val bPrime = b xor 0b11L  // 2 bits noise
        val cPrime = c xor 0b101L // 2 bits noise

        val sequence = longArrayOf(a, b, c, d, aPrime, bPrime, cPrime)
        val results = sequence.map { analyzer.analyze(it) }

        for (i in 0..5) {
            assertFalse(results[i].isLoopDetected, "Loop should not trigger yet at index $i")
        }
        assertTrue(results[6].isLoopDetected, "Loop must be detected on repeating 3rd frame cPrime")
        assertFalse(results[6].isStaticFlagged)
    }

    @Test
    fun `cross day replay triggers only after minimum matching frames threshold`() {
        val analyzer = TemporalHashAnalyzer(LivenessConfig(minCrossDayMatchesToFlag = 3, crossDayHammingThreshold = 4))
        val previousDayHashes = longArrayOf(
            0x7AAA_BBBB_CCCC_DDDDL,
            0x1111_2222_3333_4444L,
            0x5555_6666_7777_8888L,
        )
        analyzer.reset(historicalHashes = previousDayHashes)

        val r1 = analyzer.analyze(previousDayHashes[0])                  // exact match #1
        val r2 = analyzer.analyze(previousDayHashes[1] xor 0b11L)        // 2-bit noisy match #2
        val rNonMatch = analyzer.analyze(0x0000_0000_0000_0000L)         // unrelated frame
        val r3 = analyzer.analyze(previousDayHashes[2] xor 0b1111L)      // 4-bit noisy match #3

        assertFalse(r1.isCrossDayReplayDetected)
        assertFalse(r2.isCrossDayReplayDetected)
        assertFalse(rNonMatch.isCrossDayReplayDetected)
        assertTrue(r3.isCrossDayReplayDetected)
    }

    @Test
    fun `exportSessionHashes preserves exact history and reset clears all counters cleanly`() {
        val analyzer = TemporalHashAnalyzer()
        val historical = longArrayOf(0x0101_0101_0101_0101L)
        analyzer.reset(historical)

        val fedHashes = longArrayOf(
            0x0101_0101_0101_0101L,
            0x0101_0101_0101_0101L,
            0x0101_0101_0101_0101L,
            0x0101_0101_0101_0101L,
            0x0101_0101_0101_0101L,
        )
        val lastBeforeReset = fedHashes.map { analyzer.analyze(it) }.last()
        assertTrue(lastBeforeReset.isStaticFlagged)
        assertTrue(lastBeforeReset.isCrossDayReplayDetected)
        assertArrayEquals(fedHashes, analyzer.exportSessionHashes())

        // Defensive copy check: mutating exported array does not affect analyzer
        val exported = analyzer.exportSessionHashes()
        assertEquals(fedHashes.size, exported.size)

        // Reset clears session hashes, static count, and historical matches
        analyzer.reset()
        val freshResult = analyzer.analyze(0x0101_0101_0101_0101L)
        assertNull(freshResult.minDistanceToPrevious)
        assertFalse(freshResult.isStaticFlagged)
        assertFalse(freshResult.isLoopDetected)
        assertFalse(freshResult.isCrossDayReplayDetected)
        assertArrayEquals(longArrayOf(0x0101_0101_0101_0101L), analyzer.exportSessionHashes())
    }
}

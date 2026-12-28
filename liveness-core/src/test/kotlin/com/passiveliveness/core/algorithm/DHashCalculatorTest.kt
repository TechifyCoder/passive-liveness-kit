package com.passiveliveness.core.algorithm

import com.passiveliveness.core.model.GrayscaleFrame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class DHashCalculatorTest {

    @Test
    fun `identical gradient frames produce identical hash and zero hamming distance`() {
        val frameA = createTexturedFrame(width = 320, height = 240)
        val frameB = createTexturedFrame(width = 320, height = 240)

        val hashA = DHashCalculator.compute(frameA)
        val hashB = DHashCalculator.compute(frameB)

        assertEquals(hashA, hashB)
        assertEquals(0, DHashCalculator.hammingDistance(hashA, hashB))
    }

    @Test
    fun `horizontal gradient across signed byte boundary verifies unsigned brightness comparison`() {
        val width = 90
        val height = 80

        val decreasingPixels = ByteArray(width * height)
        val increasingPixels = ByteArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val idx = y * width + x
                val decValue = 220 - (x * 120) / (width - 1) // 220 -> 100 crossing 128/127
                val incValue = 100 + (x * 120) / (width - 1) // 100 -> 220 crossing 127/128
                decreasingPixels[idx] = decValue.toByte()
                increasingPixels[idx] = incValue.toByte()
            }
        }

        val decreasingHash = DHashCalculator.compute(GrayscaleFrame(decreasingPixels, width, height, 1000L))
        val increasingHash = DHashCalculator.compute(GrayscaleFrame(increasingPixels, width, height, 1000L))

        assertEquals(-1L, decreasingHash)
        assertEquals(0L, increasingHash)
    }

    @Test
    fun `uniform brightness shift of plus 25 preserves dHash within tolerance`() {
        val original = createTexturedFrame(width = 320, height = 240)
        val brightenedPixels = ByteArray(original.pixels.size) { i ->
            val shifted = ((original.pixels[i].toInt() and 0xFF) + 25).coerceIn(0, 255)
            shifted.toByte()
        }
        val brightened = GrayscaleFrame(brightenedPixels, original.width, original.height, 2000L)

        val distance = DHashCalculator.hammingDistance(
            DHashCalculator.compute(original),
            DHashCalculator.compute(brightened),
        )

        assertTrue(distance <= 2, "Expected brightness-shifted Hamming distance <= 2, got $distance")
    }

    @Test
    fun `slight plus or minus 3 sensor noise on 640x480 frame preserves dHash within tolerance`() {
        val clean = createTexturedFrame(width = 640, height = 480)
        val rng = Random(42)
        val noisyPixels = ByteArray(clean.pixels.size) { i ->
            val noisy = ((clean.pixels[i].toInt() and 0xFF) + rng.nextInt(-3, 4)).coerceIn(0, 255)
            noisy.toByte()
        }
        val noisy = GrayscaleFrame(noisyPixels, clean.width, clean.height, 3000L)

        val distance = DHashCalculator.hammingDistance(
            DHashCalculator.compute(clean),
            DHashCalculator.compute(noisy),
        )

        assertTrue(distance <= 3, "Expected noisy frame Hamming distance <= 3, got $distance")
    }

    @Test
    fun `inverted opposite scenes yield large hamming distance`() {
        val original = createTexturedFrame(width = 320, height = 240)
        val invertedPixels = ByteArray(original.pixels.size) { i ->
            (255 - (original.pixels[i].toInt() and 0xFF)).toByte()
        }
        val inverted = GrayscaleFrame(invertedPixels, original.width, original.height, 4000L)

        val distance = DHashCalculator.hammingDistance(
            DHashCalculator.compute(original),
            DHashCalculator.compute(inverted),
        )

        assertTrue(distance >= 30, "Expected inverted scenes Hamming distance >= 30, got $distance")
    }

    @Test
    fun `edge dimensions compute cleanly without out of bounds errors`() {
        val minFrame = createTexturedFrame(width = 9, height = 8)
        val oddFrame = createTexturedFrame(width = 137, height = 99)
        val hdFrame = createTexturedFrame(width = 1280, height = 720)

        val minHash = DHashCalculator.compute(minFrame)
        val oddHash = DHashCalculator.compute(oddFrame)
        val hdHash = DHashCalculator.compute(hdFrame)

        assertEquals(minHash, DHashCalculator.compute(minFrame))
        assertEquals(oddHash, DHashCalculator.compute(oddFrame))
        assertEquals(hdHash, DHashCalculator.compute(hdFrame))
    }

    @Test
    fun `hammingDistance computes exact bit differences`() {
        assertEquals(0, DHashCalculator.hammingDistance(0L, 0L))
        assertEquals(64, DHashCalculator.hammingDistance(0L, -1L))
        assertEquals(2, DHashCalculator.hammingDistance(0b1010L, 0b0011L))
    }

    private fun createTexturedFrame(width: Int, height: Int): GrayscaleFrame {
        val pixels = ByteArray(width * height)
        for (y in 0 until height) {
            val ny = y.toDouble() / height.toDouble()
            for (x in 0 until width) {
                val nx = x.toDouble() / width.toDouble()
                val wave = sin(nx * 9.5 + ny * 3.1) * 45.0 + cos(nx * 4.3 - ny * 7.2) * 35.0
                val luminance = (128.0 + wave).roundToInt().coerceIn(20, 220)
                pixels[y * width + x] = luminance.toByte()
            }
        }
        return GrayscaleFrame(pixels = pixels, width = width, height = height, timestampMs = 1000L)
    }
}

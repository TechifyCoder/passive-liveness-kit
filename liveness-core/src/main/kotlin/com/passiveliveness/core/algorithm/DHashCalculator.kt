package com.passiveliveness.core.algorithm

import com.passiveliveness.core.model.GrayscaleFrame
import kotlin.math.max

private const val DHASH_GRID_WIDTH = 9
private const val DHASH_GRID_HEIGHT = 8
private const val DHASH_GRID_SIZE = DHASH_GRID_WIDTH * DHASH_GRID_HEIGHT

/**
 * Computes 64-bit difference hashes (dHash) from grayscale frames and measures Hamming distances.
 *
 * Uses area/box averaging when downscaling to a 9x8 grid so minor camera sensor noise
 * and small hand micro-movements remain stable while frame freezes and replay loops are detectable.
 */
object DHashCalculator {

    /**
     * Computes a 64-bit horizontal gradient dHash for the given [frame].
     *
     * @param frame Grayscale frame with `width >= 9` and `height >= 8`.
     * @return 64-bit dHash value where bit `(y * 8 + x)` is set when cell `(x, y)` is brighter than `(x + 1, y)`.
     */
    @JvmStatic
    fun compute(frame: GrayscaleFrame): Long {
        val pixels = frame.pixels
        val width = frame.width
        val height = frame.height
        val grid = FloatArray(DHASH_GRID_SIZE)

        for (gy in 0 until DHASH_GRID_HEIGHT) {
            val yStart = (gy * height) / DHASH_GRID_HEIGHT
            val yEnd = max(yStart + 1, ((gy + 1) * height) / DHASH_GRID_HEIGHT)
            val gridRowOffset = gy * DHASH_GRID_WIDTH

            for (gx in 0 until DHASH_GRID_WIDTH) {
                val xStart = (gx * width) / DHASH_GRID_WIDTH
                val xEnd = max(xStart + 1, ((gx + 1) * width) / DHASH_GRID_WIDTH)
                grid[gridRowOffset + gx] = averageRegion(pixels, width, xStart, xEnd, yStart, yEnd)
            }
        }

        var hash = 0L
        for (y in 0 until DHASH_GRID_HEIGHT) {
            val gridRowOffset = y * DHASH_GRID_WIDTH
            val bitRowOffset = y * DHASH_GRID_HEIGHT
            for (x in 0 until DHASH_GRID_HEIGHT) {
                if (grid[gridRowOffset + x] > grid[gridRowOffset + x + 1]) {
                    hash = hash or (1L shl (bitRowOffset + x))
                }
            }
        }
        return hash
    }

    /**
     * Computes the Hamming distance (number of differing bits, in `0..64`) between two 64-bit dHashes.
     */
    @JvmStatic
    fun hammingDistance(hashA: Long, hashB: Long): Int {
        return java.lang.Long.bitCount(hashA xor hashB)
    }

    private fun averageRegion(
        pixels: ByteArray,
        stride: Int,
        xStart: Int,
        xEnd: Int,
        yStart: Int,
        yEnd: Int,
    ): Float {
        var sum = 0L
        for (y in yStart until yEnd) {
            val rowOffset = y * stride
            for (x in xStart until xEnd) {
                sum += pixels[rowOffset + x].toInt() and 0xFF
            }
        }
        val pixelCount = (xEnd - xStart) * (yEnd - yStart)
        return sum.toFloat() / pixelCount.toFloat()
    }
}

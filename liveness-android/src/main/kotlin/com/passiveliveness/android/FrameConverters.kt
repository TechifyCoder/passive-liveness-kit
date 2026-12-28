package com.passiveliveness.android

import android.graphics.Bitmap
import android.graphics.ImageFormat
import androidx.camera.core.ImageProxy
import com.passiveliveness.core.model.GrayscaleFrame
import java.nio.ByteBuffer

private const val MIN_FRAME_WIDTH = 9
private const val MIN_FRAME_HEIGHT = 8

/**
 * Converts Android [Bitmap] and CameraX [ImageProxy] image buffers into pure [GrayscaleFrame]s.
 *
 * Caller retains ownership of [Bitmap] and [ImageProxy] lifecycles; this converter never
 * recycles bitmaps or closes image proxies.
 */
object FrameConverters {

    /**
     * Converts an Android [bitmap] to a Rec.601 grayscale [GrayscaleFrame].
     *
     * Does not call `bitmap.recycle()`.
     */
    @JvmStatic
    @JvmOverloads
    fun fromBitmap(
        bitmap: Bitmap,
        timestampMs: Long = System.currentTimeMillis(),
    ): GrayscaleFrame {
        require(!bitmap.isRecycled) { "bitmap must not be recycled" }
        require(bitmap.config != Bitmap.Config.HARDWARE) {
            "Hardware-backed Bitmaps cannot be read directly; copy to ARGB_8888 first"
        }

        val width = bitmap.width
        val height = bitmap.height
        require(width >= MIN_FRAME_WIDTH) { "bitmap width must be >= $MIN_FRAME_WIDTH, got $width" }
        require(height >= MIN_FRAME_HEIGHT) { "bitmap height must be >= $MIN_FRAME_HEIGHT, got $height" }

        val pixelCount = width * height
        val argb = IntArray(pixelCount)
        bitmap.getPixels(argb, 0, width, 0, 0, width, height)

        val gray = ByteArray(pixelCount)
        for (i in 0 until pixelCount) {
            val pixel = argb[i]
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            gray[i] = ((77 * r + 150 * g + 29 * b) shr 8).toByte()
        }

        return GrayscaleFrame(
            pixels = gray,
            width = width,
            height = height,
            timestampMs = timestampMs,
        )
    }

    /**
     * Extracts tightly packed 8-bit grayscale pixels from a `YUV_420_888` Y-plane [yBuffer].
     *
     * Handles tightly packed buffers (`pixelStride == 1 && rowStride == width`), row-padded
     * buffers (`rowStride > width`), and interleaved pixel strides (`pixelStride > 1`) without
     * mutating [yBuffer]'s position or limit.
     */
    @JvmStatic
    @JvmOverloads
    fun fromYPlane(
        yBuffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
        timestampMs: Long = System.currentTimeMillis(),
    ): GrayscaleFrame {
        require(width >= MIN_FRAME_WIDTH) { "width must be >= $MIN_FRAME_WIDTH, got $width" }
        require(height >= MIN_FRAME_HEIGHT) { "height must be >= $MIN_FRAME_HEIGHT, got $height" }
        require(pixelStride >= 1) { "pixelStride must be >= 1, got $pixelStride" }

        val minRowBytes = (width - 1).toLong() * pixelStride.toLong() + 1L
        require(rowStride.toLong() >= minRowBytes) {
            "rowStride ($rowStride) must be >= (width - 1) * pixelStride + 1 ($minRowBytes)"
        }

        val buffer = yBuffer.duplicate()
        buffer.rewind()

        val requiredBytes = (height - 1).toLong() * rowStride.toLong() + minRowBytes
        require(buffer.remaining().toLong() >= requiredBytes) {
            "yBuffer has ${buffer.remaining()} bytes, but $requiredBytes bytes are required"
        }

        val out = ByteArray(width * height)
        when {
            pixelStride == 1 && rowStride == width -> {
                buffer.get(out, 0, out.size)
            }
            pixelStride == 1 -> {
                for (y in 0 until height) {
                    buffer.position(y * rowStride)
                    buffer.get(out, y * width, width)
                }
            }
            else -> {
                var outIndex = 0
                for (y in 0 until height) {
                    val rowBase = y * rowStride
                    for (x in 0 until width) {
                        out[outIndex++] = buffer.get(rowBase + x * pixelStride)
                    }
                }
            }
        }

        return GrayscaleFrame(
            pixels = out,
            width = width,
            height = height,
            timestampMs = timestampMs,
        )
    }

    /**
     * Converts a CameraX [imageProxy] in [ImageFormat.YUV_420_888] format into a [GrayscaleFrame].
     *
     * Does not call `imageProxy.close()`.
     */
    @JvmStatic
    @JvmOverloads
    fun fromImageProxy(
        imageProxy: ImageProxy,
        timestampMs: Long = System.currentTimeMillis(),
    ): GrayscaleFrame {
        require(imageProxy.format == ImageFormat.YUV_420_888) {
            "Expected ImageFormat.YUV_420_888 (${ImageFormat.YUV_420_888}), got ${imageProxy.format}"
        }
        val planes = imageProxy.planes
        require(planes.isNotEmpty()) { "ImageProxy planes must not be empty" }

        val yPlane = planes[0]
        return fromYPlane(
            yBuffer = yPlane.buffer,
            width = imageProxy.width,
            height = imageProxy.height,
            rowStride = yPlane.rowStride,
            pixelStride = yPlane.pixelStride,
            timestampMs = timestampMs,
        )
    }
}

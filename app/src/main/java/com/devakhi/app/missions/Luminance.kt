package com.devakhi.app.missions

import java.nio.Buffer
import java.nio.ByteBuffer

/** A grey picture without padding, one byte per pixel. */
class Luminance(val pixels: ByteArray, val width: Int, val height: Int) {
    /** Turned clockwise; one-dimensional codes can only be read along the rows. */
    fun rotated(degrees: Int): Luminance = when (degrees) {
        90 -> turned(height, width) { x, y -> x * height + (height - 1 - y) }
        180 -> turned(width, height) { x, y -> (height - 1 - y) * width + (width - 1 - x) }
        270 -> turned(height, width) { x, y -> (width - 1 - x) * height + y }
        else -> this
    }

    private inline fun turned(newWidth: Int, newHeight: Int, target: (Int, Int) -> Int): Luminance {
        val out = ByteArray(pixels.size)
        for (y in 0 until height) for (x in 0 until width) out[target(x, y)] = pixels[y * width + x]
        return Luminance(out, newWidth, newHeight)
    }

    companion object {
        /** Copies a camera plane, whose rows may be longer than the picture is wide. */
        fun of(plane: ByteBuffer, rowStride: Int, pixelStride: Int, width: Int, height: Int): Luminance {
            val out = ByteArray(width * height)
            // ByteBuffer.position has another signature on old Android versions than on new ones.
            val cursor: Buffer = plane
            for (y in 0 until height) {
                val row = y * rowStride
                if (pixelStride == 1) {
                    cursor.position(row)
                    plane.get(out, y * width, width)
                } else {
                    for (x in 0 until width) out[y * width + x] = plane.get(row + x * pixelStride)
                }
            }
            return Luminance(out, width, height)
        }
    }
}

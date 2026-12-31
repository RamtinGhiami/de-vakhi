package com.devakhi.app.missions

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Tells whether two pictures show the same place: both are cut to 3:4, shrunk, and compared as
 * brightness patterns without their mean and contrast, so that other lamps matter less. A few
 * pixels of shift are allowed, since nobody holds a phone the same way twice.
 */
object PhotoMatcher {
    private const val WIDTH = 36
    private const val HEIGHT = 48
    private const val SHIFT = 4

    /** Below this spread of brightness there is nothing to recognise: a wall, or a covered lens. */
    private const val FLAT = 10.0
    private const val EDGES = 2.5

    /** Whether a picture has enough in it to serve as a reference. */
    fun isDetailed(picture: Luminance): Boolean {
        val small = shrink(picture)
        val mean = small.average()
        val spread = sqrt(small.sumOf { (it - mean) * (it - mean) } / small.size)
        var edges = 0.0
        for (y in 0 until HEIGHT) for (x in 1 until WIDTH) edges += abs(small[y * WIDTH + x] - small[y * WIDTH + x - 1])
        return spread >= FLAT && edges / (HEIGHT * (WIDTH - 1)) >= EDGES
    }

    /** From -1 to 1, the best over all shifts; 0 if either picture is flat. */
    fun score(reference: Luminance, attempt: Luminance): Double {
        val a = shrink(reference)
        val b = shrink(attempt)
        var best = -1.0
        for (dy in -SHIFT..SHIFT) for (dx in -SHIFT..SHIFT) best = maxOf(best, correlation(a, b, dx, dy))
        return best
    }

    fun matches(reference: Luminance, attempt: Luminance, difficulty: Int): Boolean =
        score(reference, attempt) >= when {
            difficulty <= 1 -> 0.45
            difficulty == 2 -> 0.55
            else -> 0.65
        }

    private fun correlation(a: DoubleArray, b: DoubleArray, dx: Int, dy: Int): Double {
        var n = 0
        var sumA = 0.0
        var sumB = 0.0
        var squareA = 0.0
        var squareB = 0.0
        var product = 0.0
        for (y in maxOf(0, -dy) until minOf(HEIGHT, HEIGHT - dy)) {
            for (x in maxOf(0, -dx) until minOf(WIDTH, WIDTH - dx)) {
                val p = a[y * WIDTH + x]
                val q = b[(y + dy) * WIDTH + x + dx]
                n++
                sumA += p
                sumB += q
                squareA += p * p
                squareB += q * q
                product += p * q
            }
        }
        val varianceA = squareA / n - (sumA / n) * (sumA / n)
        val varianceB = squareB / n - (sumB / n) * (sumB / n)
        if (varianceA < FLAT * FLAT || varianceB < FLAT * FLAT) return 0.0
        return (product / n - (sumA / n) * (sumB / n)) / sqrt(varianceA * varianceB)
    }

    /** The middle 3:4 part, averaged down to [WIDTH]×[HEIGHT]. */
    private fun shrink(picture: Luminance): DoubleArray {
        val cropWidth = minOf(picture.width, picture.height * WIDTH / HEIGHT)
        val cropHeight = minOf(picture.height, picture.width * HEIGHT / WIDTH)
        val left = (picture.width - cropWidth) / 2
        val top = (picture.height - cropHeight) / 2
        return DoubleArray(WIDTH * HEIGHT) { i ->
            val x0 = left + i % WIDTH * cropWidth / WIDTH
            val x1 = maxOf(x0 + 1, left + (i % WIDTH + 1) * cropWidth / WIDTH)
            val y0 = top + i / WIDTH * cropHeight / HEIGHT
            val y1 = maxOf(y0 + 1, top + (i / WIDTH + 1) * cropHeight / HEIGHT)
            var sum = 0L
            for (y in y0 until y1) for (x in x0 until x1) sum += picture.pixels[y * picture.width + x].toInt() and 0xFF
            sum.toDouble() / ((x1 - x0) * (y1 - y0))
        }
    }
}

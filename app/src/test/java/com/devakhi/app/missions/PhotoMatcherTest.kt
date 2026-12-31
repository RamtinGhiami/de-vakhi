package com.devakhi.app.missions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PhotoMatcherTest {
    private val width = 240
    private val height = 320

    /** A room made of blocks; [dx] and [dy] move the camera. */
    private fun scene(
        seed: Int,
        dx: Int = 0,
        dy: Int = 0,
        gain: Double = 1.0,
        offset: Int = 0,
    ): Luminance {
        val random = Random(seed)
        val blocks = Array(12) { IntArray(10) { random.nextInt(20, 230) } }
        val pixels = ByteArray(width * height) { i ->
            val x = (i % width + dx).coerceIn(0, width - 1)
            val y = (i / width + dy).coerceIn(0, height - 1)
            (blocks[y * 12 / height][x * 10 / width] * gain + offset).toInt().coerceIn(0, 255).toByte()
        }
        return Luminance(pixels, width, height)
    }

    private fun flat(value: Int) = Luminance(ByteArray(width * height) { value.toByte() }, width, height)

    @Test
    fun `the same place matches, also shifted and in other light`() {
        for (seed in 1..20) {
            val reference = scene(seed)
            assertTrue(PhotoMatcher.matches(reference, scene(seed), 3))
            assertTrue("$seed shifted", PhotoMatcher.matches(reference, scene(seed, dx = 14, dy = -18), 3))
            assertTrue("$seed darker", PhotoMatcher.matches(reference, scene(seed, gain = 0.6, offset = 15), 3))
        }
    }

    @Test
    fun `another place does not match`() {
        for (seed in 1..50) {
            assertFalse("$seed", PhotoMatcher.matches(scene(seed), scene(seed + 100), 1))
        }
    }

    @Test
    fun `a covered lens never matches`() {
        for (value in listOf(0, 3, 128, 255)) {
            assertFalse(PhotoMatcher.matches(scene(1), flat(value), 1))
            assertFalse(PhotoMatcher.matches(flat(value), flat(value), 1))
            assertFalse(PhotoMatcher.isDetailed(flat(value)))
        }
        assertTrue(PhotoMatcher.isDetailed(scene(1)))
    }
}

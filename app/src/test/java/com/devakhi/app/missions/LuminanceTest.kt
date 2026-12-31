package com.devakhi.app.missions

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer

class LuminanceTest {
    private val picture = Luminance(byteArrayOf(1, 2, 3, 4, 5, 6), width = 3, height = 2)

    @Test
    fun `row and pixel padding is dropped`() {
        val rows = ByteBuffer.wrap(byteArrayOf(1, 2, 3, 0, 4, 5, 6))
        assertArrayEquals(picture.pixels, Luminance.of(rows, 4, 1, 3, 2).pixels)
        val pixels = ByteBuffer.wrap(byteArrayOf(1, 0, 2, 0, 3, 0, 4, 0, 5, 0, 6))
        assertArrayEquals(picture.pixels, Luminance.of(pixels, 6, 2, 3, 2).pixels)
    }

    @Test
    fun `pictures turn clockwise`() {
        val quarter = picture.rotated(90)
        assertEquals(2 to 3, quarter.width to quarter.height)
        assertArrayEquals(byteArrayOf(4, 1, 5, 2, 6, 3), quarter.pixels)
        assertArrayEquals(byteArrayOf(6, 5, 4, 3, 2, 1), picture.rotated(180).pixels)
        assertArrayEquals(byteArrayOf(3, 6, 2, 5, 1, 4), picture.rotated(270).pixels)
    }
}

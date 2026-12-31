package com.devakhi.app.ring

import com.devakhi.app.core.HistoryEntry
import com.devakhi.app.core.Outcome
import com.devakhi.app.core.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class RingLogicTest {
    @Test
    fun `the sun climbs with the missions`() {
        assertEquals(0f, sunProgress(Phase.RINGING, 0, 2), 0f)
        assertEquals(0.5f, sunProgress(Phase.SNOOZED, 1, 2), 0f)
        assertEquals(0f, sunProgress(Phase.RINGING, 0, 0), 0f)
        assertEquals(1f, sunProgress(Phase.CHECK_ASK, 0, 2), 0f)
    }

    @Test
    fun `brightness rises from where it was to full`() {
        assertEquals(0.2f, brightnessAt(-5, 0.2f), 0.001f)
        assertEquals(0.6f, brightnessAt(BRIGHTEN_MILLIS / 2, 0.2f), 0.001f)
        assertEquals(1f, brightnessAt(BRIGHTEN_MILLIS * 3, 0.2f), 0.001f)
    }

    @Test
    fun `the greeting follows the hour`() {
        assertEquals("صبح بخیر!", greeting(7))
        assertEquals("عصر بخیر!", greeting(16))
        assertEquals("بیدار شدی!", greeting(2))
    }

    @Test
    fun `snoozes are summed for one day only`() {
        val day = 86_400_000L
        val history = listOf(entry(0, 1), entry(1_000, 2), entry(day, 5))
        assertEquals(3, snoozesOn(history, LocalDate.of(1970, 1, 1), ZoneOffset.UTC))
        assertEquals(0, snoozesOn(history, LocalDate.of(1970, 1, 5), ZoneOffset.UTC))
    }

    @Test
    fun `there is a different line for every day`() {
        assertTrue(QUOTES.size >= 30)
        assertEquals(QUOTES.size, QUOTES.toSet().size)
        val first = LocalDate.of(2026, 1, 1)
        assertEquals(QUOTES.size, List(QUOTES.size) { quoteFor(first.plusDays(it.toLong())) }.toSet().size)
    }

    private fun entry(at: Long, snoozes: Int) = HistoryEntry("", at, at, Outcome.AWAKE, snoozes)
}

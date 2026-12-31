package com.devakhi.app.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class XpTest {
    private fun wake(at: Long, snoozes: Int = 0, levels: List<Int> = listOf(3, 1)) =
        HistoryEntry("", at, at, Outcome.AWAKE, snoozes, levels = levels)

    @Test
    fun `scores like the server`() {
        assertEquals(110, Xp.points(wake(0)))
        assertEquals(50, Xp.points(wake(0, snoozes = 2, levels = emptyList())))
        assertEquals(0, Xp.points(wake(0).copy(outcome = Outcome.EMERGENCY)))
    }

    @Test
    fun `week starts on Saturday in Tehran`() {
        val saturday = Instant.parse("2026-12-25T20:30:00Z").toEpochMilli()
        assertEquals(Xp.day(saturday), Xp.week(Xp.day(saturday)))
        assertEquals(Xp.day(saturday) - 7, Xp.week(Xp.day(saturday - 1)))
    }

    @Test
    fun `third wake of a day earns nothing`() {
        val at = Instant.parse("2026-12-26T03:00:00Z").toEpochMilli()
        assertEquals(110, Xp.earned(listOf(wake(at)), wake(at + 1)))
        assertEquals(0, Xp.earned(listOf(wake(at), wake(at + 1)), wake(at + 2)))
    }

    @Test
    fun levels() {
        assertEquals(1, Xp.level(99))
        assertEquals(2, Xp.level(100))
        assertEquals(5, Xp.level(Xp.levelStart(5)))
    }
}

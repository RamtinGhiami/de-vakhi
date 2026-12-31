package com.devakhi.app.core

import org.junit.Assert.*
import org.junit.Test

class ChallengeTest {
    @Test fun onlySuccessfulDistinctDaysInThisWeekCount() {
        val saturday = java.time.Instant.parse("2026-12-25T20:30:00Z").toEpochMilli()
        val wake = HistoryEntry("", saturday, saturday + 100, Outcome.AWAKE, missions = listOf(MissionType.STEPS))
        val now = saturday + 90000000
        val history = listOf(wake, wake, wake.copy(startedAt = saturday - 1), wake.copy(startedAt = now + 1),
            wake.copy(startedAt = now, outcome = Outcome.MISSED),
            wake.copy(startedAt = now, snoozes = 1, missions = emptyList()))
        assertEquals(2, Challenge.ROUTINE.days(history, now))
        assertEquals(1, Challenge.PROMPT.days(history, now))
        assertEquals(1, Challenge.MOVE.days(history, now))
    }

    @Test fun daylightCrossesMidnightAndSwitchesOnTheHour() {
        assertTrue(isDayHour(7, 7, 19))
        assertFalse(isDayHour(19, 7, 19))
        assertTrue(isDayHour(0, 20, 6))
        assertFalse(isDayHour(6, 20, 6))
    }

    @Test fun dailyMissionResetsAndRejectsFutureWakes() {
        val now = 3L * 86400000
        val wake = HistoryEntry("", now, now, Outcome.AWAKE)
        assertTrue(dailyGoal(listOf(wake), now).second)
        assertFalse(dailyGoal(listOf(wake.copy(snoozes = 1)), now).second)
        assertFalse(dailyGoal(listOf(wake.copy(startedAt = now + 1)), now).second)
        assertFalse(dailyGoal(listOf(wake), now + 86400000).second)
    }

    @Test fun backupRoundTripAndValidation() {
        val state = Presets.firstState()
        val text = Backup.export(state)
        assertNotNull(Backup.restore(text, state))
        assertNull(Backup.restore("""{"alarms":[]}""", state))
        assertNull(Backup.restore("""{"app":"de-vakhi","alarms":[],"xp":-1}""", state))
        val invalid = state.alarms.first().copy(customSoundFile = "../file")
        assertNull(Backup.restore(Backup.export(state.copy(alarms = listOf(invalid))), state))
    }
}

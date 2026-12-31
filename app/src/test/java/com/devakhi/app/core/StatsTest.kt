package com.devakhi.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StatsTest {
    private val zone = ZoneId.of("Asia/Tehran")

    private fun entry(
        day: Int,
        hour: Int = 7,
        minute: Int = 0,
        outcome: Outcome = Outcome.AWAKE,
        snoozes: Int = 0,
        missions: List<MissionType> = emptyList(),
    ): HistoryEntry {
        val at = LocalDateTime.of(2026, 3, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
        return HistoryEntry("", at, at + 60_000, outcome, snoozes, missions)
    }

    private fun get(history: List<HistoryEntry>, achievement: Achievement) =
        Stats.achievements(history, zone).first { it.achievement == achievement }

    @Test fun newMilestonesOnlyCountQualifyingWakes() {
        val history = (1..20).map { entry(it, hour = if (it <= 10) 5 else 7) }
        assertTrue(get(history, Achievement.SUNRISES).unlocked)
        assertTrue(get(history, Achievement.CLEAN_WAKES).unlocked)
        val mixed = history.drop(1) + entry(1, 5, outcome = Outcome.MISSED) + entry(21, snoozes = 1)
        assertEquals(9, get(mixed, Achievement.SUNRISES).value)
        assertEquals(19, get(mixed, Achievement.CLEAN_WAKES).value)
    }

    @Test fun emptyHistoryUnlocksNothing() {
        val all = Stats.achievements(emptyList(), zone)
        assertEquals(Achievement.entries.size, all.size)
        assertTrue(all.none { it.unlocked })
        assertEquals(0, Stats.bestStreak(emptyList(), zone))
    }

    @Test fun firstWakeNeedsAwake() {
        assertFalse(get(listOf(entry(1, outcome = Outcome.MISSED)), Achievement.FIRST_WAKE).unlocked)
        assertTrue(get(listOf(entry(1)), Achievement.FIRST_WAKE).unlocked)
    }

    @Test fun badgeSurvivesABrokenStreak() {
        val history = listOf(entry(1), entry(2), entry(3), entry(4, outcome = Outcome.EMERGENCY), entry(5))
        assertEquals(1, Stats.streak(history, zone))
        assertEquals(3, Stats.bestStreak(history, zone))
        assertTrue(get(history, Achievement.STREAK_3).unlocked)
        assertEquals(3, get(history, Achievement.STREAK_7).value)
    }

    @Test fun daysWithoutAlarmDoNotBreakARun() {
        assertEquals(3, Stats.bestStreak(listOf(entry(9), entry(1), entry(5)), zone))
    }

    @Test fun oneSnoozeBreaksTheCleanWeek() {
        val clean = (1..7).map { entry(it) }
        assertTrue(get(clean, Achievement.NO_SNOOZE_WEEK).unlocked)
        val snoozed = clean.map { if (it == clean[3]) it.copy(snoozes = 1) else it }
        assertEquals(3, get(snoozed, Achievement.NO_SNOOZE_WEEK).value)
    }

    @Test fun earlyBirdIsBeforeSix() {
        assertTrue(get(listOf(entry(1, 5, 59)), Achievement.EARLY_BIRD).unlocked)
        assertFalse(get(listOf(entry(1, 6, 0)), Achievement.EARLY_BIRD).unlocked)
        assertFalse(get(listOf(entry(1, 0, 30)), Achievement.EARLY_BIRD).unlocked)
        assertFalse(get(listOf(entry(1, 5, outcome = Outcome.MISSED)), Achievement.EARLY_BIRD).unlocked)
    }

    @Test fun allRounderCountsDifferentMissions() {
        val history = listOf(
            entry(1, missions = listOf(MissionType.MATH, MissionType.SHAKE)),
            entry(2, missions = listOf(MissionType.MATH, MissionType.STEPS)),
        )
        assertEquals(3, get(history, Achievement.ALL_ROUNDER).value)
    }
}

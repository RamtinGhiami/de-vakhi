package com.devakhi.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class Achievement(val target: Int) {
    FIRST_WAKE(1),
    STREAK_3(3),
    STREAK_7(7),
    STREAK_30(30),
    NO_SNOOZE_WEEK(7),
    EARLY_BIRD(1),
    FIFTY_WAKES(50),
    ALL_ROUNDER(5),
    SUNRISES(10),
    CLEAN_WAKES(20),
}

/** [value] never goes past the target. */
data class Progress(val achievement: Achievement, val value: Int) {
    val unlocked: Boolean get() = value >= achievement.target
}

object Stats {
    /**
     * Days in a row on which every alarm ended with [Outcome.AWAKE]. Days without an alarm neither
     * count nor break the streak.
     */
    fun streak(history: List<HistoryEntry>, zone: ZoneId): Int =
        byDay(history, zone).toSortedMap(reverseOrder()).values
            .takeWhile { day -> day.all { it.outcome == Outcome.AWAKE } }.size

    fun bestStreak(history: List<HistoryEntry>, zone: ZoneId): Int =
        longestRun(history, zone) { it.outcome == Outcome.AWAKE }

    fun byDay(history: List<HistoryEntry>, zone: ZoneId): Map<LocalDate, List<HistoryEntry>> =
        history.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }

    /** Streaks count the best run ever, so that one bad morning does not take a badge away. */
    fun achievements(history: List<HistoryEntry>, zone: ZoneId): List<Progress> {
        val awake = history.filter { it.outcome == Outcome.AWAKE }
        val best = bestStreak(history, zone)
        // An alarm just after midnight is a late night, not an early morning.
        val early = awake.count { Instant.ofEpochMilli(it.startedAt).atZone(zone).hour in 3..5 }
        val clean = longestRun(history, zone) { it.outcome == Outcome.AWAKE && it.snoozes == 0 }
        return Achievement.entries.map {
            val value = when (it) {
                Achievement.FIRST_WAKE, Achievement.FIFTY_WAKES -> awake.size
                Achievement.STREAK_3, Achievement.STREAK_7, Achievement.STREAK_30 -> best
                Achievement.NO_SNOOZE_WEEK -> clean
                Achievement.EARLY_BIRD, Achievement.SUNRISES -> early
                Achievement.CLEAN_WAKES -> awake.count { wake -> wake.snoozes == 0 }
                Achievement.ALL_ROUNDER -> awake.flatMap { entry -> entry.missions }.toSet().size
            }
            Progress(it, value.coerceAtMost(it.target))
        }
    }

    /** The most alarm days in a row on which every entry is [good]. */
    private fun longestRun(history: List<HistoryEntry>, zone: ZoneId, good: (HistoryEntry) -> Boolean): Int {
        var best = 0
        var run = 0
        for (day in byDay(history, zone).toSortedMap().values) {
            run = if (day.all(good)) run + 1 else 0
            best = maxOf(best, run)
        }
        return best
    }
}

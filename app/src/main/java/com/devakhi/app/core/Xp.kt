package com.devakhi.app.core

import kotlin.math.sqrt

/** Points for getting up. The same rules as server/src/score.js; change both together. */
object Xp {
    const val WAKES_PER_DAY = 2
    private const val DAY = 86_400_000L
    /** Tehran, which has had no daylight saving since 2022: one week for every player. */
    private const val TEHRAN = 3 * 3_600_000L + 30 * 60_000L

    fun day(millis: Long): Long = Math.floorDiv(millis + TEHRAN, DAY)

    /** The day number of the Saturday that starts the week. Day 0 was a Thursday. */
    fun week(day: Long): Long = day - Math.floorMod(day + 5, 7L)

    fun points(entry: HistoryEntry): Int {
        if (entry.outcome != Outcome.AWAKE) return 0
        val missions = entry.levels.take(5).sumOf { 10 * it }
        return 50 + missions + if (entry.snoozes == 0) 20 else 0
    }

    /** What [entry] adds after [history]: nothing once the day already has its counted wakes. */
    fun earned(history: List<HistoryEntry>, entry: HistoryEntry): Int {
        val counted = history.count { it.outcome == Outcome.AWAKE && day(it.startedAt) == day(entry.startedAt) }
        return if (counted < WAKES_PER_DAY) points(entry) else 0
    }

    /** Level n starts at 50 * n * (n - 1) points: 0, 100, 300, 600, 1000. */
    fun level(xp: Int): Int = ((1 + sqrt(1 + 0.08 * xp)) / 2).toInt()

    fun levelStart(level: Int): Int = 50 * level * (level - 1)
}

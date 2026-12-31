package com.devakhi.app.ring

import com.devakhi.app.core.HistoryEntry
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Stats
import java.time.LocalDate
import java.time.ZoneId

internal const val BRIGHTEN_MILLIS = 60_000L

/** How high the sun stands: 0 on the horizon, 1 fully risen. */
internal fun sunProgress(phase: Phase, missionIndex: Int, missions: Int): Float = when {
    phase == Phase.CHECK_WAIT || phase == Phase.CHECK_ASK -> 1f
    missions <= 0 -> 0f
    else -> (missionIndex.toFloat() / missions).coerceIn(0f, 1f)
}

/** Window brightness after [elapsed] millis of ringing; never below where it started. */
internal fun brightnessAt(elapsed: Long, from: Float): Float =
    from + (1f - from) * (elapsed.toFloat() / BRIGHTEN_MILLIS).coerceIn(0f, 1f)

// Alarms ring at any hour, so the greeting cannot always say "morning".
internal fun greeting(hour: Int): String = when (hour) {
    in 4..10 -> "صبح بخیر!"
    in 11..14 -> "ظهر بخیر!"
    in 15..18 -> "عصر بخیر!"
    else -> "بیدار شدی!"
}

internal fun snoozesOn(history: List<HistoryEntry>, day: LocalDate, zone: ZoneId): Int =
    Stats.byDay(history, zone)[day].orEmpty().sumOf { it.snoozes }

/** By the day and not by the time, which is the same every morning. */
internal fun quoteFor(day: LocalDate): String = QUOTES[Math.floorMod(day.toEpochDay(), QUOTES.size.toLong()).toInt()]

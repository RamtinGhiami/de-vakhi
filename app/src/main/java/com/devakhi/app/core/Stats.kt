package com.devakhi.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object Stats {
    /**
     * Days in a row on which every alarm ended with [Outcome.AWAKE]. Days without an alarm neither
     * count nor break the streak.
     */
    fun streak(history: List<HistoryEntry>, zone: ZoneId): Int =
        byDay(history, zone).toSortedMap(reverseOrder()).values
            .takeWhile { day -> day.all { it.outcome == Outcome.AWAKE } }.size

    fun byDay(history: List<HistoryEntry>, zone: ZoneId): Map<LocalDate, List<HistoryEntry>> =
        history.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
}

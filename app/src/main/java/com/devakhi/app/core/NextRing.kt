package com.devakhi.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object NextRing {
    /** First occurrence strictly after [now] that is not skipped, or null if the alarm is off. */
    fun of(alarm: Alarm, now: Long, zone: ZoneId, pauseUntil: Long = 0): Long? {
        if (!alarm.enabled) return null
        val after = maxOf(now, alarm.skipUntil, pauseUntil)
        val date = alarm.date?.takeIf { alarm.days.isEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (date != null) {
            val at = date.atTime(alarm.hour, alarm.minute).atZone(zone).toInstant().toEpochMilli()
            return at.takeIf { it > after }
        }
        val start = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()
        // Eight days cover a weekly alarm whose time today has already passed.
        for (offset in 0L..8L) {
            val date = start.plusDays(offset)
            if (alarm.days.isNotEmpty() && date.dayOfWeek.value !in alarm.days) continue
            // atZone moves a time inside a daylight-saving gap forward, so it still rings.
            val at = date.atTime(alarm.hour, alarm.minute).atZone(zone).toInstant().toEpochMilli()
            if (at > after) return at
        }
        return null
    }
}

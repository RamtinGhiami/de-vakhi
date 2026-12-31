package com.devakhi.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class NextRingTest {
    private val tehran = ZoneId.of("Asia/Tehran")
    private fun at(text: String, zone: ZoneId = tehran) =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private val seven = Alarm(id = 1, hour = 7, minute = 0)

    // 2026-12-31 is a Thursday (ISO 4), 2027-01-02 a Saturday (ISO 6).

    @Test fun onceLaterToday() =
        assertEquals(at("2026-12-31T07:00"), NextRing.of(seven, at("2026-12-31T06:59"), tehran))

    @Test fun onceTomorrowWhenTheTimeIsNow() =
        assertEquals(at("2027-01-01T07:00"), NextRing.of(seven, at("2026-12-31T07:00"), tehran))

    @Test fun workWeekStartsOnSaturday() = assertEquals(
        at("2027-01-02T07:00"),
        NextRing.of(seven.copy(days = setOf(6, 7, 1, 2, 3)), at("2026-12-31T08:00"), tehran),
    )

    @Test fun sameWeekdayNextWeek() = assertEquals(
        at("2027-01-07T07:00"), NextRing.of(seven.copy(days = setOf(4)), at("2026-12-31T07:00"), tehran),
    )

    @Test fun skipsOneOccurrenceOnly() {
        val daily = seven.copy(days = (1..7).toSet(), skipUntil = at("2027-01-01T07:00"))
        assertEquals(at("2027-01-02T07:00"), NextRing.of(daily, at("2026-12-31T08:00"), tehran))
    }

    @Test fun skippedWeeklyAlarmRingsAWeekLater() {
        val weekly = seven.copy(days = setOf(6), skipUntil = at("2027-01-02T07:00"))
        assertEquals(at("2027-01-09T07:00"), NextRing.of(weekly, at("2026-12-31T08:00"), tehran))
    }

    @Test fun offMeansNothing() = assertNull(NextRing.of(seven.copy(enabled = false), 0, tehran))

    @Test fun ringsEvenInADaylightSavingGap() {
        val berlin = ZoneId.of("Europe/Berlin")
        val alarm = Alarm(id = 1, hour = 2, minute = 30)
        // 02:30 does not exist on 2027-03-28.
        assertEquals(at("2027-03-28T03:30", berlin), NextRing.of(alarm, at("2027-03-27T12:00", berlin), berlin))
    }

    @Test fun followsTheTimeZone() {
        val now = at("2026-12-31T00:00")
        val istanbul = ZoneId.of("Europe/Istanbul")
        assertEquals(at("2026-12-31T07:00", istanbul), NextRing.of(seven, now, istanbul))
    }
}

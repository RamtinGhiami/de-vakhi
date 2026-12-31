package com.devakhi.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SessionLogicTest {
    private val zone = ZoneId.of("Asia/Tehran")
    private val min = SessionLogic.MINUTE
    private val t0 = LocalDateTime.parse("2026-12-31T07:00").atZone(zone).toInstant().toEpochMilli()

    private val math = MissionConfig(MissionType.MATH)
    private val steps = MissionConfig(MissionType.STEPS)
    private val alarm = Alarm(id = 1, hour = 7, minute = 0, missions = listOf(math, steps))

    private fun ringing(a: Alarm = alarm) = SessionLogic.startSession(AppState(), a, t0)
    private fun hourly() = ringing().let { it.copy(settings = it.settings.copy(autoStopMinutes = 60)) }
    private fun reconcile(s: AppState, now: Long) = SessionLogic.reconcile(s, now, zone)
    private val AppState.s get() = session!!

    @Test fun missionsRunInOrderAndEndTheSession() {
        val first = SessionLogic.missionDone(ringing(), t0 + min)
        assertEquals(steps, first.s.currentMission)
        val done = SessionLogic.missionDone(first, t0 + 2 * min)
        assertNull(done.session)
        assertEquals(Outcome.AWAKE, done.history.single().outcome)
    }

    @Test fun randomMissionPicksOneOfThem() {
        val seen = (0..50).map {
            SessionLogic.startSession(AppState(), alarm.copy(randomMission = true), t0 + it).s.missions.single()
        }.toSet()
        assertEquals(setOf(math, steps), seen)
    }

    @Test fun snoozeIsLimitedAndShrinks() {
        val a = alarm.copy(snooze = SnoozeConfig(minutes = 3, maxCount = 2, shrinking = true))
        var state = SessionLogic.snooze(ringing(a), t0)
        assertEquals(t0 + 3 * min, state.s.nextAt)
        assertSame(state, SessionLogic.tick(state, t0 + 3 * min - 1))
        state = SessionLogic.tick(state, t0 + 3 * min)
        assertEquals(Phase.RINGING, state.s.phase)
        state = SessionLogic.snooze(state, t0 + 4 * min)
        assertEquals(t0 + 6 * min, state.s.nextAt)
        state = SessionLogic.tick(state, t0 + 6 * min)
        assertFalse(state.s.canSnooze)
        assertSame(state, SessionLogic.snooze(state, t0 + 6 * min))
    }

    @Test fun evilHasNoSnooze() = assertFalse(ringing(alarm.copy(evil = true)).s.canSnooze)

    @Test fun snoozeKeepsFinishedMissions() {
        val state = SessionLogic.snooze(SessionLogic.missionDone(ringing(), t0), t0)
        assertEquals(steps, SessionLogic.endSnooze(state, t0 + min).s.currentMission)
    }

    @Test fun wakeCheckRingsAgainWithoutAnAnswer() {
        val a = alarm.copy(missions = listOf(math), wakeCheckMinutes = 5)
        val waiting = SessionLogic.missionDone(ringing(a), t0)
        assertEquals(Phase.CHECK_WAIT, waiting.s.phase)
        assertSame("cannot be confirmed before it asks", waiting, SessionLogic.confirmAwake(waiting, t0 + min))
        val asking = SessionLogic.tick(waiting, t0 + 5 * min)
        assertEquals(Phase.CHECK_ASK, asking.s.phase)
        assertNull(SessionLogic.confirmAwake(asking, t0 + 6 * min).session)
        val again = SessionLogic.tick(asking, asking.s.nextAt)
        assertEquals(Phase.RINGING, again.s.phase)
        assertEquals(math, again.s.currentMission)
    }

    @Test fun ringingStopsByItselfInTheEnd() {
        assertNotNull(SessionLogic.tick(hourly(), t0 + 59 * min).session)
        assertEquals(Outcome.MISSED, SessionLogic.tick(hourly(), t0 + 60 * min).history.single().outcome)
    }

    @Test fun secondAlarmWaitsForTheFirst() {
        val other = alarm.copy(id = 2, label = "دوم")
        var state = SessionLogic.startSession(ringing(), other, t0 + min)
        assertEquals(1, state.s.alarm.id)
        repeat(2) { state = SessionLogic.missionDone(state, t0 + 2 * min) }
        assertEquals(2, state.s.alarm.id)
        assertTrue(state.queue.isEmpty())
    }

    @Test fun alarmDuringASnoozeInheritsTheUnfinishedMissions() {
        val snoozed = SessionLogic.snooze(SessionLogic.missionDone(ringing(), t0), t0)
        val other = alarm.copy(id = 2, missions = listOf(math))
        val state = SessionLogic.startSession(snoozed, other, t0 + min)
        assertEquals(listOf(steps, math), state.s.missions)
        assertEquals(1, state.s.snoozesUsed)
    }

    @Test fun snoozeWithAnAlarmWaitingKeepsTheMissions() {
        val other = alarm.copy(id = 2, missions = listOf(math))
        val queued = SessionLogic.startSession(ringing(alarm.copy(missions = listOf(steps))), other, t0 + min)
        val state = SessionLogic.snooze(queued, t0 + 2 * min)
        assertEquals(Phase.RINGING, state.s.phase)
        assertEquals(2, state.s.alarm.id)
        assertEquals(listOf(steps, math), state.s.missions)
        assertTrue(state.queue.isEmpty())
        assertTrue(state.history.isEmpty())
    }

    @Test fun mergedMissionsKeepTheStricterSettings() {
        val easy = MissionConfig(MissionType.MATH, difficulty = 1, count = 1)
        val hard = MissionConfig(MissionType.MATH, difficulty = 3, count = 10)
        val nap = SessionLogic.snooze(ringing(alarm.copy(missions = listOf(easy))), t0)
        val state = SessionLogic.startSession(nap, alarm.copy(id = 2, missions = listOf(hard)), t0 + min)
        assertEquals(listOf(hard), state.s.missions)
        assertEquals(t0 + min, state.s.ringingSince)
    }

    @Test fun alarmDuringAWakeCheckKeepsTheHistory() {
        val a = alarm.copy(missions = listOf(math), wakeCheckMinutes = 10)
        val waiting = SessionLogic.missionDone(ringing(a), t0)
        val state = SessionLogic.startSession(waiting, alarm.copy(id = 2), t0 + 5 * min)
        assertEquals(Outcome.AWAKE, state.history.single().outcome)
        assertEquals(2, state.s.alarm.id)
    }

    @Test fun staleQueuedAlarmDoesNotRingHoursLater() {
        val queued = SessionLogic.startSession(hourly(), alarm.copy(id = 2, armedAt = t0 + min), t0 + min)
        val state = SessionLogic.tick(queued, t0 + 8 * 60 * min)
        assertNull(state.session)
        assertEquals(listOf(Outcome.MISSED, Outcome.MISSED), state.history.map { it.outcome })
    }

    @Test fun queuedAlarmStillRingsAfterTheAutomaticStop() {
        val queued = SessionLogic.startSession(hourly(), alarm.copy(id = 2, armedAt = t0 + min), t0 + min)
        assertEquals(2, SessionLogic.tick(queued, t0 + 60 * min).s.alarm.id)
    }

    @Test fun realAlarmReplacesATest() {
        val test = SessionLogic.startSession(AppState(), alarm.copy(id = 0), t0, test = true)
        assertEquals(1, SessionLogic.startSession(test, alarm, t0 + 1).s.alarm.id)
        assertTrue(SessionLogic.emergencyExit(test, t0).history.isEmpty())
    }

    @Test fun oneShotFiresOnceAndTurnsOff() {
        val armed = reconcile(AppState(alarms = listOf(alarm)), t0 - min).state
        assertEquals(t0, armed.alarms.single().armedAt)
        val fired = reconcile(armed, t0 + 5).state
        assertEquals(Phase.RINGING, fired.s.phase)
        assertFalse(fired.alarms.single().enabled)
        assertEquals("a second broadcast changes nothing", fired, reconcile(fired, t0 + 10).state)
    }

    @Test fun repeatingAlarmIsArmedForTheNextDay() {
        val daily = alarm.copy(days = (1..7).toSet())
        val fired = reconcile(reconcile(AppState(alarms = listOf(daily)), t0 - min).state, t0).state
        assertEquals(t0 + 24 * 60 * min, fired.alarms.single().armedAt)
    }

    @Test fun rebootShortlyAfterTheTimeStillRings() {
        val armed = AppState(alarms = listOf(alarm.copy(armedAt = t0)))
        assertNotNull(reconcile(armed, t0 + 29 * min).state.session)
    }

    @Test fun rebootLongAfterTheTimeCountsAsMissed() {
        val result = reconcile(AppState(alarms = listOf(alarm.copy(armedAt = t0))), t0 + 31 * min)
        assertNull(result.state.session)
        assertEquals(1, result.missed.size)
        assertEquals(Outcome.MISSED, result.state.history.single().outcome)
        assertFalse(result.state.alarms.single().enabled)
    }

    @Test fun snoozeThatEndedWhileThePhoneWasOff() {
        val snoozed = SessionLogic.snooze(ringing(), t0)
        assertEquals(Phase.RINGING, reconcile(snoozed, t0 + 10 * min).state.s.phase)
        assertNull(reconcile(snoozed, t0 + 5 * 60 * min).state.session)
    }

    @Test fun streakBreaksAtTheLastBadDay() {
        val day = 24 * 60 * min
        fun entry(d: Int, o: Outcome) = HistoryEntry("", t0 - d * day, t0 - d * day + min, o)
        val h = listOf(
            entry(4, Outcome.AWAKE), entry(3, Outcome.EMERGENCY), entry(1, Outcome.AWAKE), entry(0, Outcome.AWAKE),
        )
        assertEquals(2, Stats.streak(h, zone))
        assertEquals(0, Stats.streak(emptyList(), zone))
    }
}

package com.devakhi.app.core

import java.time.ZoneId
import kotlin.random.Random

/** Pure transitions of [AppState]. The engine persists the result and applies the side effects. */
object SessionLogic {
    const val MINUTE = 60_000L
    /** An alarm that was due this recently still rings after a reboot; older ones count as missed. */
    const val LATE_WINDOW = 30 * MINUTE
    const val CHECK_ANSWER_WINDOW = 100_000L
    /** "Until the missions are done" still ends some time, so a forgotten phone does not ring for days. */
    const val NEVER_LIMIT = 12 * 60
    private const val HISTORY_LIMIT = 400

    fun startSession(state: AppState, alarm: Alarm, now: Long, test: Boolean = false): AppState {
        val current = state.session
        if (current != null && !current.test) {
            if (test) return state
            if (current.phase == Phase.RINGING) {
                if (current.alarm.id == alarm.id || state.queue.any { it.id == alarm.id }) return state
                return state.copy(queue = state.queue + alarm)
            }
        }
        val chosen = if (alarm.randomMission && alarm.missions.size > 1) {
            listOf(alarm.missions[Random(now).nextInt(alarm.missions.size)])
        } else {
            alarm.missions
        }
        // A session that only waits for the wake-up check is over; its missions were done.
        val checking = current?.takeIf { !it.test && (it.phase == Phase.CHECK_WAIT || it.phase == Phase.CHECK_ASK) }
        val recorded = checking?.let { record(state, it, Outcome.AWAKE, now) } ?: state
        // A new alarm during a snooze takes over, but the unfinished missions stay due.
        val unfinished = current?.takeIf { !it.test && it.phase == Phase.SNOOZED }
        val owed = unfinished?.missions?.drop(unfinished.missionIndex).orEmpty()
        val session = RingSession(
            alarm = alarm,
            missions = merge(owed + chosen),
            // The snoozed alarm lives on in this session, so it is one entry in the history.
            startedAt = unfinished?.startedAt ?: now,
            ringingSince = now,
            seed = now,
            snoozesUsed = unfinished?.snoozesUsed ?: 0,
            test = test,
        )
        return recorded.copy(session = session)
    }

    /** One mission of each type, as strict as the strictest of them; a later barcode wins. */
    private fun merge(missions: List<MissionConfig>): List<MissionConfig> = missions.groupBy { it.type }.values.map {
        it.reduce { old, new ->
            new.copy(
                difficulty = maxOf(old.difficulty, new.difficulty),
                count = maxOf(old.count, new.count),
                barcode = new.barcode ?: old.barcode,
            )
        }
    }

    private fun record(state: AppState, s: RingSession, outcome: Outcome, now: Long): AppState {
        val entry = HistoryEntry(
            s.alarm.label, s.startedAt, now, outcome, s.snoozesUsed,
            s.missions.map { it.type }, s.missions.map { it.difficulty.coerceIn(1, 3) },
        )
        return state.copy(
            history = (state.history + entry).takeLast(HISTORY_LIMIT),
            xp = state.xp + Xp.earned(state.history, entry),
        )
    }

    fun missionDone(state: AppState, now: Long): AppState {
        val s = state.session?.takeIf { it.phase == Phase.RINGING } ?: return state
        val next = s.missionIndex + 1
        if (next < s.missions.size) return state.copy(session = s.copy(missionIndex = next))
        if (s.alarm.wakeCheckMinutes > 0 && !s.test && state.queue.isEmpty()) {
            return state.copy(
                session = s.copy(
                    phase = Phase.CHECK_WAIT,
                    missionIndex = next,
                    nextAt = now + s.alarm.wakeCheckMinutes * MINUTE,
                ),
            )
        }
        return finish(state, Outcome.AWAKE, now)
    }

    fun snooze(state: AppState, now: Long): AppState {
        val s = state.session?.takeIf { it.phase == Phase.RINGING && it.canSnooze } ?: return state
        val snoozed = s.copy(
            phase = Phase.SNOOZED,
            snoozesUsed = s.snoozesUsed + 1,
            nextAt = now + s.alarm.snooze.minutesFor(s.snoozesUsed) * MINUTE,
        )
        // Another alarm is already waiting, so there is nothing to sleep through: it takes over at
        // once, with the unfinished missions.
        val waiting = state.queue.firstOrNull() ?: return state.copy(session = snoozed)
        return startSession(state.copy(session = snoozed, queue = state.queue.drop(1)), waiting, now)
    }

    /** Leave a snooze early, to get the missions over with. */
    fun endSnooze(state: AppState, now: Long): AppState {
        val s = state.session?.takeIf { it.phase == Phase.SNOOZED } ?: return state
        return ringAgain(state, s, now)
    }

    fun confirmAwake(state: AppState, now: Long): AppState {
        state.session?.takeIf { it.phase == Phase.CHECK_ASK } ?: return state
        return finish(state, Outcome.AWAKE, now)
    }

    fun emergencyExit(state: AppState, now: Long): AppState = finish(state, Outcome.EMERGENCY, now)

    /** Moves the session on if its time has come; safe to call early or more than once. */
    fun tick(state: AppState, now: Long): AppState {
        val s = state.session ?: return state
        if (s.phase == Phase.RINGING) {
            val set = state.settings.autoStopMinutes
            val limit = if (s.test) 5 else if (set > 0) set else NEVER_LIMIT
            val over = now - s.ringingSince - limit * MINUTE
            if (over < 0) return state
            // Long past its end means the phone was off, and what waited behind is stale as well.
            return finish(if (over > LATE_WINDOW) dropStale(state, now) else state, Outcome.MISSED, now)
        }
        if (now < s.nextAt) return state
        // The phone was off for a long time; ringing now would make no sense.
        if (now - s.nextAt > LATE_WINDOW) return finish(state, Outcome.MISSED, now)
        return when (s.phase) {
            Phase.CHECK_WAIT -> state.copy(
                session = s.copy(phase = Phase.CHECK_ASK, nextAt = now + CHECK_ANSWER_WINDOW),
            )
            else -> ringAgain(state, s, now)
        }
    }

    private fun dropStale(state: AppState, now: Long): AppState {
        val (stale, fresh) = state.queue.partition { it.armedAt > 0 && now - it.armedAt > LATE_WINDOW }
        val entries = stale.map { HistoryEntry(it.label, it.armedAt, now, Outcome.MISSED) }
        return state.copy(queue = fresh, history = (state.history + entries).takeLast(HISTORY_LIMIT))
    }

    private fun ringAgain(state: AppState, s: RingSession, now: Long) = state.copy(
        session = s.copy(
            phase = Phase.RINGING,
            ringingSince = now,
            missionIndex = if (s.phase == Phase.SNOOZED) s.missionIndex else 0,
            seed = now,
            nextAt = 0,
        ),
    )

    private fun finish(state: AppState, outcome: Outcome, now: Long): AppState {
        val s = state.session ?: return state
        val done = (if (s.test) state else record(state, s, outcome, now)).copy(session = null)
        val waiting = state.queue.firstOrNull() ?: return done
        return startSession(done.copy(queue = state.queue.drop(1)), waiting, now)
    }

    data class Reconciled(val state: AppState, val missed: List<Alarm>)

    /**
     * Brings every alarm's [Alarm.armedAt] up to date and starts what is due. Runs when an alarm
     * fires and after a reboot, an update, or a clock change.
     */
    fun reconcile(state: AppState, now: Long, zone: ZoneId): Reconciled {
        val due = mutableListOf<Alarm>()
        val missed = mutableListOf<Alarm>()
        val alarms = state.alarms.map { alarm ->
            if (!alarm.enabled) return@map alarm.copy(armedAt = 0)
            if (alarm.armedAt in 1..now) {
                if (now - alarm.armedAt <= LATE_WINDOW) due += alarm else missed += alarm
                if (alarm.days.isEmpty()) return@map alarm.copy(enabled = false, armedAt = 0)
            }
            // A one-time alarm whose date has gone by cannot ring any more.
            if (NextRing.of(alarm, now, zone) == null) return@map alarm.copy(enabled = false, armedAt = 0)
            alarm.copy(armedAt = NextRing.of(alarm, now, zone, state.settings.pauseUntil) ?: 0)
        }
        var next = state.copy(
            alarms = alarms,
            history = (
                state.history + missed.map { HistoryEntry(it.label, it.armedAt, now, Outcome.MISSED) }
                ).takeLast(HISTORY_LIMIT),
        )
        next = tick(next, now)
        due.sortedBy { it.armedAt }.forEach { next = startSession(next, it, now) }
        if (next.pendingTest != null && next.pendingTestAt <= now) {
            val test = next.pendingTest!!
            val fresh = now - next.pendingTestAt < MINUTE
            next = next.copy(pendingTest = null, pendingTestAt = 0)
            if (fresh) next = startSession(next, test, now, test = true)
        }
        return Reconciled(next, missed)
    }
}

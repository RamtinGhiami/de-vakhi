package com.devakhi.app.engine

import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Backup
import com.devakhi.app.core.NextRing
import com.devakhi.app.core.Phase
import com.devakhi.app.core.SessionLogic
import com.devakhi.app.core.Settings
import com.devakhi.app.core.Store
import com.devakhi.app.widget.Widgets
import java.time.ZoneId

/**
 * The only way to change alarms or the ringing session. Every call changes [Store] first and then
 * brings the system (scheduled alarms, service, notifications) in line with it, so a call that is
 * repeated or interrupted does no harm. Call it on the main thread.
 */
object Engine {
    // region alarms

    /** Adds the alarm (id 0) or replaces the one with its id. Returns the id. */
    fun save(context: Context, alarm: Alarm): Int {
        var id = alarm.id
        change(context) { state ->
            if (id == 0 || state.alarms.none { it.id == id }) {
                id = state.nextId
                state.copy(alarms = state.alarms + alarm.copy(id = id, armedAt = 0), nextId = id + 1)
            } else {
                state.copy(
                    alarms = state.alarms.map {
                        if (it.id != id) return@map it
                        // A skipped day stays skipped unless the time or the days change.
                        val same = it.hour == alarm.hour && it.minute == alarm.minute && it.days == alarm.days
                        alarm.copy(armedAt = 0, skipUntil = if (same) it.skipUntil else 0)
                    },
                )
            }
        }
        return id
    }

    fun setEnabled(context: Context, id: Int, enabled: Boolean) =
        edit(context, id) { it.copy(enabled = enabled, skipUntil = 0, armedAt = 0) }

    fun delete(context: Context, id: Int) {
        AlarmScheduler.cancel(context, id)
        change(context) { state -> state.copy(alarms = state.alarms.filterNot { it.id == id }) }
    }

    /** Skips the next occurrence of a repeating alarm. */
    fun skipNext(context: Context, id: Int) = edit(context, id) { alarm ->
        val next = NextRing.of(alarm, System.currentTimeMillis(), ZoneId.systemDefault())
        if (alarm.days.isEmpty() || next == null) alarm else alarm.copy(skipUntil = next, armedAt = 0)
    }

    fun undoSkip(context: Context, id: Int) = edit(context, id) { it.copy(skipUntil = 0, armedAt = 0) }

    /** No alarm rings before [until]; 0 ends the pause. */
    fun pause(context: Context, until: Long) = change(context) { it.copy(settings = it.settings.copy(pauseUntil = until)) }

    /** Changes settings that the schedule depends on. */
    fun settings(context: Context, change: (Settings) -> Settings) =
        change(context) { it.copy(settings = change(it.settings)) }

    /** Replaces alarms, settings and history with those of a backup. False if the text is not one. */
    fun restore(context: Context, text: String): Boolean {
        var done = false
        change(context) { state -> Backup.restore(text, state)?.also { done = true } ?: state }
        return done
    }

    /** Rings [alarm] once in [delayMillis], through the same path as a real alarm. */
    fun test(context: Context, alarm: Alarm, delayMillis: Long = 10_000) = change(context) {
        it.copy(pendingTest = alarm, pendingTestAt = System.currentTimeMillis() + delayMillis)
    }

    private fun edit(context: Context, id: Int, change: (Alarm) -> Alarm) = change(context) { state ->
        state.copy(alarms = state.alarms.map { if (it.id == id) change(it) else it })
    }

    // endregion
    // region session

    fun missionDone(context: Context) = change(context) { SessionLogic.missionDone(it, now()) }
    fun snooze(context: Context) = change(context) { SessionLogic.snooze(it, now()) }
    fun endSnooze(context: Context) = change(context) { SessionLogic.endSnooze(it, now()) }
    fun confirmAwake(context: Context) = change(context) { SessionLogic.confirmAwake(it, now()) }
    fun emergencyExit(context: Context) = change(context) { SessionLogic.emergencyExit(it, now()) }

    /** The user is working on a mission; the sound is turned down for a moment. */
    fun missionActivity() = RingPlayer.duck()

    /** A motion mission is running: the vibration motor would shake the sensors. Repeat every second. */
    fun motionSensing() = RingPlayer.holdMotor()

    // endregion

    /**
     * Rings what is due and schedules the rest. Runs when a scheduled alarm fires, at boot, after
     * an update or a clock change, and when the app is opened.
     */
    fun sync(context: Context) = change(context) { it }

    private fun now() = System.currentTimeMillis()

    private fun change(context: Context, change: (AppState) -> AppState) {
        val app = context.applicationContext
        Store.init(app)
        val before = Store.state.value
        var missed = emptyList<Alarm>()
        val after = Store.update { state ->
            // First what is due, then the change, then the schedule for the changed alarms.
            val due = SessionLogic.reconcile(state, now(), ZoneId.systemDefault())
            val result = SessionLogic.reconcile(change(due.state), now(), ZoneId.systemDefault())
            missed = due.missed + result.missed
            result.state
        }
        missed.forEach { Notifications.missed(app, it) }
        applyToSystem(app, before, after)
    }

    private fun applyToSystem(context: Context, before: AppState, after: AppState) {
        AlarmScheduler.scheduleAll(context, after)
        NoticeScheduler.schedule(context, after)
        Widgets.update(context)
        val session = after.session
        if (session?.phase == Phase.RINGING) {
            Notifications.cancelSession(context)
            Notifications.cancelNotices(context)
            startRinging(context)
        } else {
            RingPlayer.stop(context)
            RingService.stop()
            Notifications.cancelRinging(context)
            when {
                session == null -> Notifications.cancelSession(context)
                session != before.session -> Notifications.session(context, session)
            }
        }
    }

    private fun startRinging(context: Context) {
        if (RingService.isRunning) {
            RingPlayer.start(context)
            return
        }
        try {
            ContextCompat.startForegroundService(context, RingService.intent(context))
        } catch (e: RuntimeException) {
            // Android refused the service (for example without the exact-alarm exemption). Ring from
            // the receiver's process instead; the watchdog alarm keeps trying the service.
            Log.e("Engine", "ring service refused", e)
            RingPlayer.start(context)
            Notifications.ringWithoutService(context)
        }
    }
}

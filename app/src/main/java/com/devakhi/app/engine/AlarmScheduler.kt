package com.devakhi.app.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Phase
import com.devakhi.app.ui.MainActivity

/** Mirrors [AppState] into [AlarmManager]. Scheduling the same thing twice replaces it. */
object AlarmScheduler {
    // Alarm ids count up from 1 and never get near these.
    private const val SESSION = 2_000_000_001
    private const val TEST = 2_000_000_002
    private const val WATCHDOG_MILLIS = 60_000L

    fun canSchedule(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || manager(context).canScheduleExactAlarms()

    fun scheduleAll(context: Context, state: AppState) {
        state.alarms.forEach { set(context, it.id, it.armedAt) }
        set(context, TEST, if (state.pendingTest != null) state.pendingTestAt else 0)
        val session = state.session
        when (session?.phase) {
            null -> cancel(context, SESSION)
            // Brings the service back if the system or the phone maker's battery saver killed it.
            Phase.RINGING -> watchdog(context)
            else -> set(context, SESSION, session.nextAt)
        }
    }

    fun cancel(context: Context, code: Int) = manager(context).cancel(fire(context, code))

    fun watchdog(context: Context) {
        val at = System.currentTimeMillis() + WATCHDOG_MILLIS
        val manager = manager(context)
        if (canSchedule(context)) {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(context, SESSION))
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(context, SESSION))
        }
    }

    private fun set(context: Context, code: Int, at: Long) {
        if (at <= 0) return cancel(context, code)
        val manager = manager(context)
        val fire = fire(context, code)
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, showApp(context)), fire)
        } catch (e: SecurityException) {
            // Android 12 only: the user took the permission away. Late is better than never.
            Log.e("AlarmScheduler", "exact alarm refused", e)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
        }
    }

    private fun fire(context: Context, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmReceiver::class.java).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun showApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun manager(context: Context) = context.getSystemService(AlarmManager::class.java)
}

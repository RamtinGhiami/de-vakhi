package com.devakhi.app.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Notices
import com.devakhi.app.core.Store

/**
 * Reminders before an alarm. They use inexact alarms on purpose: an alarm clock entry would show up
 * as the phone's next alarm.
 */
object NoticeScheduler {
    private const val BEDTIME = 2_000_000_003
    private const val UPCOMING = 2_000_000_004
    private const val EXTRA_BEDTIME = "bedtime"

    fun schedule(context: Context, state: AppState) {
        val plan = Notices.plan(state, System.currentTimeMillis())
        set(context, BEDTIME, plan.bedtimeAt)
        set(context, UPCOMING, plan.upcomingAt)
    }

    private fun set(context: Context, code: Int, at: Long) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, NoticeReceiver::class.java).putExtra(EXTRA_BEDTIME, code == BEDTIME)
        val fire = PendingIntent.getBroadcast(
            context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at <= 0) manager.cancel(fire) else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire)
    }

    class Fired(val bedtime: Boolean, val ringAt: Long)

    fun read(intent: Intent): Fired? {
        val ringAt = Notices.plan(Store.state.value, System.currentTimeMillis()).ringAt
        return if (ringAt == 0L) null else Fired(intent.getBooleanExtra(EXTRA_BEDTIME, false), ringAt)
    }
}

class NoticeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        val fired = NoticeScheduler.read(intent) ?: return
        Notifications.notice(context, fired.bedtime, fired.ringAt)
    }
}

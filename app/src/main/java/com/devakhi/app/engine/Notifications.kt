package com.devakhi.app.engine

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.devakhi.app.R
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Phase
import com.devakhi.app.core.RingSession
import com.devakhi.app.core.Store
import com.devakhi.app.ring.RingActivity
import com.devakhi.app.ui.MainActivity
import java.time.Instant
import java.time.ZoneId

/** None of these notifications has a button that ends the alarm without its missions. */
@SuppressLint("NotificationPermission", "MissingPermission")
object Notifications {
    const val RING_ID = 1
    private const val SESSION_ID = 2
    private const val MISSED_BASE = 1000
    private const val BEDTIME_ID = 3
    private const val UPCOMING_ID = 4

    const val CHANNEL_RING = "ring"
    const val CHANNEL_CHECK = "check"
    private const val CHANNEL_SNOOZE = "snooze"
    private const val CHANNEL_MISSED = "missed"
    private const val CHANNEL_NOTICE = "notice"

    fun createChannels(context: Context) {
        // The ring channel is silent on purpose: RingPlayer makes the sound.
        val ring = NotificationChannel(CHANNEL_RING, "زنگ", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val check = NotificationChannel(CHANNEL_CHECK, "بیدار موندی؟", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val snooze = NotificationChannel(CHANNEL_SNOOZE, "چرت", NotificationManager.IMPORTANCE_LOW)
        val missed = NotificationChannel(CHANNEL_MISSED, "زنگ‌های ازدست‌رفته", NotificationManager.IMPORTANCE_DEFAULT)
        val notice = NotificationChannel(CHANNEL_NOTICE, "یادآور خواب و زنگ بعدی", NotificationManager.IMPORTANCE_DEFAULT)
        manager(context).createNotificationChannels(listOf(ring, check, snooze, missed, notice))
    }

    fun ringing(context: Context, session: RingSession?): Notification {
        if (session?.phase != Phase.RINGING) {
            // Android demands a notification even from a service that is about to stop.
            return base(context, CHANNEL_SNOOZE).setContentTitle("زنگ تموم شد").build()
        }
        return base(context, CHANNEL_RING)
            .setContentTitle(session.alarm.label.ifBlank { "د وخی!" })
            .setContentText("برای خاموش کردن زنگ، این‌جا بزن")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(true)
            .setContentIntent(ringScreen(context))
            .setFullScreenIntent(ringScreen(context), true)
            .build()
    }

    /** The same id as the service's notification, so that only one is ever shown. */
    fun ringWithoutService(context: Context) =
        manager(context).notify(RING_ID, ringing(context, Store.state.value.session))

    /** Shows the ringing notification as a new one, so that it pops up again. */
    fun remind(context: Context) = ringWithoutService(context)

    fun session(context: Context, session: RingSession) {
        val notification = when (session.phase) {
            Phase.SNOOZED -> base(context, CHANNEL_SNOOZE)
                .setContentTitle("چرت تا ساعت ${clock(session.nextAt)}")
                .setContentText("بیدار شدی؟ بزن و مأموریت رو تموم کن")
                .setOngoing(true)
                .setContentIntent(ringScreen(context))
                .build()
            Phase.CHECK_WAIT -> base(context, CHANNEL_SNOOZE)
                .setContentTitle("آفرین! دوباره نخوابی‌ها")
                .setContentText("ساعت ${clock(session.nextAt)} می‌پرسم بیداری یا نه")
                .setOngoing(true)
                .setContentIntent(ringScreen(context))
                .build()
            Phase.CHECK_ASK -> base(context, CHANNEL_CHECK)
                .setContentTitle("بیداری؟")
                .setContentText("اگه جواب ندی، زنگ دوباره می‌خوره")
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setOngoing(true)
                .setContentIntent(ringScreen(context))
                .setFullScreenIntent(ringScreen(context), true)
                .build()
            Phase.RINGING -> return
        }
        manager(context).notify(SESSION_ID, notification)
    }

    fun cancelSession(context: Context) = manager(context).cancel(SESSION_ID)

    fun cancelRinging(context: Context) = manager(context).cancel(RING_ID)

    fun missed(context: Context, alarm: Alarm) = manager(context).notify(
        MISSED_BASE + alarm.id,
        base(context, CHANNEL_MISSED)
            .setContentTitle("زنگ ${Fa.time(alarm.hour, alarm.minute)} نخورد")
            .setContentText("گوشی موقع زنگ خاموش بود")
            .setAutoCancel(true)
            .setContentIntent(mainScreen(context))
            .build(),
    )

    fun notice(context: Context, bedtime: Boolean, ringAt: Long) = manager(context).notify(
        if (bedtime) BEDTIME_ID else UPCOMING_ID,
        base(context, CHANNEL_NOTICE)
            .setContentTitle(if (bedtime) "وقت خوابه" else "زنگ بعدی ساعت ${clock(ringAt)}")
            .setContentText(if (bedtime) "زنگت ساعت ${clock(ringAt)} می‌خوره؛ شب بخیر" else "اگه زودتر بیدار شدی، از برنامه خاموشش کن")
            .setAutoCancel(true)
            .setContentIntent(mainScreen(context))
            .build(),
    )

    fun cancelNotices(context: Context) {
        manager(context).cancel(BEDTIME_ID)
        manager(context).cancel(UPCOMING_ID)
    }

    private fun base(context: Context, channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(0xFFFF9A3D.toInt())
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

    private fun clock(at: Long): String {
        val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
        return Fa.time(time.hour, time.minute)
    }

    private fun ringScreen(context: Context) = activity(context, 1, RingActivity.intent(context))

    private fun mainScreen(context: Context) =
        activity(context, 2, Intent(context, MainActivity::class.java))

    private fun activity(context: Context, code: Int, intent: Intent) = PendingIntent.getActivity(
        context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}

package com.devakhi.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.devakhi.app.R
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Notices
import com.devakhi.app.core.Store
import com.devakhi.app.ui.MainActivity
import java.time.Instant
import java.time.ZoneId

/** Home-screen widgets; refreshed by the engine after every change. */
object Widgets {
    fun update(context: Context) {
        // A widget must never stop an alarm: the engine calls this on its way to ringing.
        try {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, NextAlarmWidget::class.java))
            if (ids.isEmpty()) return
            Store.init(context)
            manager.updateAppWidget(ids, views(context))
        } catch (e: RuntimeException) {
            Log.w("Widgets", "cannot update", e)
        }
    }

    private fun views(context: Context): RemoteViews {
        val state = Store.state.value
        val ringAt = Notices.plan(state, System.currentTimeMillis()).ringAt
        val views = RemoteViews(context.packageName, R.layout.widget_next)
        if (ringAt == 0L) {
            views.setViewVisibility(R.id.widget_time, View.GONE)
            views.setTextViewText(R.id.widget_day, context.getString(R.string.widget_none))
        } else {
            val time = Instant.ofEpochMilli(ringAt).atZone(ZoneId.systemDefault())
            views.setViewVisibility(R.id.widget_time, View.VISIBLE)
            views.setTextViewText(R.id.widget_time, Fa.time(time.hour, time.minute))
            // A real date, never «فردا»: nothing redraws the widget at midnight.
            views.setTextViewText(R.id.widget_day, Fa.date(ringAt))
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        return views
    }
}

class NextAlarmWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        Widgets.update(context)
    }
}

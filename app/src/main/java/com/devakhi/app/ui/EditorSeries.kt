package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SunSheet
import com.devakhi.app.ui.design.SunSlider

/**
 * [count] alarms, [interval] minutes apart, each a copy of [template]. A time that passes midnight
 * also moves to the next weekday.
 */
internal fun alarmSeries(template: Alarm, hour: Int, minute: Int, interval: Int, count: Int): List<Alarm> =
    List(count) { i ->
        val total = hour * 60 + minute + i * interval
        val later = total / 1440
        template.copy(
            id = 0,
            hour = total / 60 % 24,
            minute = total % 60,
            days = template.days.map { (it - 1 + later) % 7 + 1 }.toSet(),
            date = null,
            enabled = true,
            armedAt = 0,
            skipUntil = 0,
        )
    }

/** «چند زنگ پشت سر هم». */
@Composable
internal fun EditorSeriesSheet(alarms: List<Alarm>, onCreate: (List<Alarm>) -> Unit, onDismiss: () -> Unit) {
    var hour by rememberSaveable { mutableIntStateOf(7) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var interval by rememberSaveable { mutableIntStateOf(5) }
    var count by rememberSaveable { mutableIntStateOf(3) }
    /** The id of the alarm to copy; 0 for a plain new one. */
    var templateId by rememberSaveable { mutableIntStateOf(0) }
    var typing by rememberSaveable { mutableStateOf(false) }

    val template = alarms.firstOrNull { it.id == templateId } ?: Alarm(hour = 0, minute = 0)
    val series = alarmSeries(template, hour, minute, interval, count)
    val templates = listOf(0 to localText("تازه (پازل ریاضی)", "New (math)")) + alarms.map {
        it.id to localText("مثل ${it.label.ifBlank { Fa.time(it.hour, it.minute) }}", "Like ${it.label.ifBlank { Fa.time(it.hour, it.minute) }}")
    }

    SunSheet(onDismiss, localText("چند زنگ پشت سر هم", "Alarm series")) {
        Text(localText("اولیش کِی؟", "Start time"), style = MaterialTheme.typography.titleMedium)
        EditorWheels(hour, minute, onType = { typing = true }, onHour = { hour = it }, onMinute = { minute = it })
        SunSlider(localText("فاصله", "Interval"), localText("${Fa.num(interval)} دقیقه", "${Fa.num(interval)} min"), interval, 1..30) { interval = it }
        SunSlider(localText("چند تا؟", "Count"), Fa.num(count), count, 2..10) { count = it }
        Text(localText("تنظیماتش مثل کدوم باشه؟", "Copy settings from"), style = MaterialTheme.typography.titleMedium)
        ChoiceChips(templates, templateId, { templateId = it })
        EditorHint(
            "${Fa.days(template.days)}: " + series.joinToString("، ") { Fa.time(it.hour, it.minute) },
        )
        PrimaryButton(localText("بساز", "Create"), { onCreate(series) }, Modifier.fillMaxWidth())
    }
    if (typing) {
        EditorTimeDialog(
            hour = hour,
            minute = minute,
            onDone = { h, m ->
                typing = false
                hour = h
                minute = m
            },
            onDismiss = { typing = false },
        )
    }
}

package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.DayDots
import com.devakhi.app.ui.design.SettingRow
import java.time.LocalDate

private val dayShortcuts = listOf(emptySet<Int>(), (1..7).toSet(), setOf(6, 7, 1, 2, 3), setOf(4, 5))
    .map { it to Fa.days(it) }

internal fun alarmDate(alarm: Alarm): LocalDate? =
    alarm.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

internal fun daysSummary(alarm: Alarm): String {
    val date = alarmDate(alarm)
    return if (alarm.days.isEmpty() && date != null) {
        "${com.devakhi.app.core.localText("فقط", "Only")} ${Fa.date(noonOf(date), "EEEE d MMMM yyyy")}"
    } else {
        Fa.days(alarm.days)
    }
}

/** Weekdays or one date; choosing one clears the other. */
@Composable
internal fun EditorDaysContent(draft: Alarm, update: EditorUpdate) {
    var picking by rememberSaveable { mutableStateOf(draft.days.isEmpty() && draft.date != null) }
    fun days(days: Set<Int>) {
        picking = false
        update { it.copy(days = days, date = null) }
    }
    DayDots(draft.days, onToggle = { day -> days(if (day in draft.days) draft.days - day else draft.days + day) })
    ChoiceChips(dayShortcuts, draft.days, ::days)
    SettingRow(
        localText("یه تاریخ مشخص", "Specific date"),
        summary = if (draft.days.isEmpty() && draft.date != null) daysSummary(draft) else localText("مثلاً روز امتحان یا پرواز", "For an exam or a flight"),
        onClick = { picking = !picking },
    )
    if (picking) {
        EditorDatePicker(
            selected = alarmDate(draft).takeIf { draft.days.isEmpty() },
            onPick = { date -> update { it.copy(days = emptySet(), date = date.toString()) } },
        )
    }
    if (draft.days.isEmpty()) EditorHint(localText("فقط یک‌بار می‌خوره و بعد خودش خاموش می‌شه.", "Rings once and turns off automatically."))
}

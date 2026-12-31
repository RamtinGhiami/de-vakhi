package com.devakhi.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.SnoozeConfig
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.SunSlider
import com.devakhi.app.ui.design.SwitchRow

private val wakeChecks = listOf(0, 3, 5, 10, 15, 20)
    .map { it to if (it == 0) "خاموش" else "${Fa.num(it)} دقیقه" }

internal fun snoozeSummary(alarm: Alarm): String {
    val snooze = alarm.snooze
    return when {
        alarm.evil -> "تو حالت بدجنس، چرت نداریم"
        !snooze.enabled -> "بدون چرت"
        else -> "${Fa.num(snooze.minutes)} دقیقه، تا ${Fa.num(snooze.maxCount)} بار" +
            if (snooze.shrinking) "، هر بار کوتاه‌تر" else ""
    }
}

internal fun extrasSummary(alarm: Alarm): String = listOfNotNull(
    alarm.label.ifBlank { null },
    if (alarm.message.isBlank()) null else "پیام روی زنگ",
    if (alarm.evil) "بدجنس" else null,
    if (alarm.wakeCheckMinutes > 0) "بیداری‌سنج" else null,
).joinToString(" · ").ifEmpty { "اسم، پیام، حالت بدجنس، بیداری‌سنج" }

@Composable
internal fun EditorSnoozeContent(draft: Alarm, update: EditorUpdate) {
    val snooze = draft.snooze
    fun change(edit: (SnoozeConfig) -> SnoozeConfig) = update { it.copy(snooze = edit(it.snooze)) }
    SwitchRow(
        "اجازهٔ چرت زدن",
        summary = if (draft.evil) "تو حالت بدجنس، چرت در کار نیست." else null,
        checked = snooze.enabled && !draft.evil,
        onCheckedChange = { on -> change { it.copy(enabled = on) } },
        enabled = !draft.evil,
    )
    if (snooze.enabled && !draft.evil) {
        SunSlider("هر چرت", "${Fa.num(snooze.minutes)} دقیقه", snooze.minutes, 1..30) { minutes ->
            change { it.copy(minutes = minutes) }
        }
        SunSlider("حداکثر", "${Fa.num(snooze.maxCount)} بار", snooze.maxCount, 1..10) { count ->
            change { it.copy(maxCount = count) }
        }
        SwitchRow(
            "هر بار کوتاه‌تر",
            summary = "هر چرت یک دقیقه از قبلی کمتره.",
            checked = snooze.shrinking,
            onCheckedChange = { on -> change { it.copy(shrinking = on) } },
        )
    }
}

@Composable
internal fun EditorExtrasContent(draft: Alarm, update: EditorUpdate) {
    OutlinedTextField(
        value = draft.label,
        onValueChange = { text -> update { it.copy(label = text.take(40)) } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("اسم زنگ") },
        placeholder = { Text("مثلاً: کلاس داری") },
        singleLine = true,
    )
    OutlinedTextField(
        value = draft.message,
        onValueChange = { text -> update { it.copy(message = text.take(80)) } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("پیام روی صفحهٔ زنگ") },
        placeholder = { Text("مثلاً: امتحان داری!") },
        maxLines = 3,
    )
    SwitchRow(
        "حالت بدجنس",
        summary = "چرت نداره، صدا رو نمی‌شه کم کرد، وسط مأموریت هم بلند می‌مونه و خروج اضطراری طولانی‌تره.",
        checked = draft.evil,
        onCheckedChange = { on -> update { it.copy(evil = on) } },
    )
    Text("بیدار موندی؟")
    EditorHint("چند دقیقه بعد از خاموش کردن می‌پرسم بیداری یا نه. جواب ندی، زنگ دوباره می‌خوره.")
    ChoiceChips(wakeChecks, draft.wakeCheckMinutes, { minutes -> update { it.copy(wakeCheckMinutes = minutes) } })
}

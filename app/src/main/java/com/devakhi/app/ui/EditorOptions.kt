package com.devakhi.app.ui

import com.devakhi.app.core.localText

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

private val wakeChecks get() = listOf(0, 3, 5, 10, 15, 20)
    .map { it to if (it == 0) localText("خاموش", "Off") else localText("${Fa.num(it)} دقیقه", "${Fa.num(it)} min") }

internal fun snoozeSummary(alarm: Alarm): String {
    val snooze = alarm.snooze
    return when {
        alarm.evil -> localText("تو حالت بدجنس، چرت نداریم", "Strict mode disables snoozing")
        !snooze.enabled -> localText("بدون چرت", "No snooze")
        else -> localText("${Fa.num(snooze.minutes)} دقیقه، تا ${Fa.num(snooze.maxCount)} بار", "${Fa.num(snooze.minutes)} min, up to ${Fa.num(snooze.maxCount)} times") +
            if (snooze.shrinking) localText("، هر بار کوتاه‌تر", ", decreasing") else ""
    }
}

internal fun extrasSummary(alarm: Alarm): String = listOfNotNull(
    alarm.label.ifBlank { null },
    if (alarm.message.isBlank()) null else localText("پیام روی زنگ", "Alarm message"),
    if (alarm.evil) localText("بدجنس", "Strict") else null,
    if (alarm.wakeCheckMinutes > 0) localText("بیداری‌سنج", "Wake check") else null,
).joinToString(" · ").ifEmpty { localText("اسم، پیام، حالت بدجنس، بیداری‌سنج", "Name, message, strict mode, wake check") }

@Composable
internal fun EditorSnoozeContent(draft: Alarm, update: EditorUpdate) {
    val snooze = draft.snooze
    fun change(edit: (SnoozeConfig) -> SnoozeConfig) = update { it.copy(snooze = edit(it.snooze)) }
    SwitchRow(
        localText("اجازهٔ چرت زدن", "Allow snooze"),
        summary = if (draft.evil) localText("تو حالت بدجنس، چرت در کار نیست.", "Snoozing is disabled in strict mode.") else null,
        checked = snooze.enabled && !draft.evil,
        onCheckedChange = { on -> change { it.copy(enabled = on) } },
        enabled = !draft.evil,
    )
    if (snooze.enabled && !draft.evil) {
        SunSlider(localText("هر چرت", "Each snooze"), localText("${Fa.num(snooze.minutes)} دقیقه", "${Fa.num(snooze.minutes)} min"), snooze.minutes, 1..30) { minutes ->
            change { it.copy(minutes = minutes) }
        }
        SunSlider(localText("حداکثر", "Limit"), localText("${Fa.num(snooze.maxCount)} بار", "${Fa.num(snooze.maxCount)} times"), snooze.maxCount, 1..10) { count ->
            change { it.copy(maxCount = count) }
        }
        SwitchRow(
            localText("هر بار کوتاه‌تر", "Shorten each time"),
            summary = localText("هر چرت یک دقیقه از قبلی کمتره.", "Each snooze is one minute shorter."),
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
        label = { Text(localText("اسم زنگ", "Alarm name")) },
        placeholder = { Text(localText("مثلاً: کلاس داری", "Example: class")) },
        singleLine = true,
    )
    OutlinedTextField(
        value = draft.message,
        onValueChange = { text -> update { it.copy(message = text.take(80)) } },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(localText("پیام روی صفحهٔ زنگ", "Message when ringing")) },
        placeholder = { Text(localText("مثلاً: امتحان داری!", "Example: exam today!")) },
        maxLines = 3,
    )
    SwitchRow(
        localText("حالت بدجنس", "Strict mode"),
        summary = localText("چرت نداره، صدا رو نمی‌شه کم کرد، وسط مأموریت هم بلند می‌مونه و خروج اضطراری طولانی‌تره.", "No snooze or volume reduction. Emergency exit takes longer."),
        checked = draft.evil,
        onCheckedChange = { on -> update { it.copy(evil = on) } },
    )
    Text(localText("بیدار موندی؟", "Wake check"))
    EditorHint(localText("چند دقیقه بعد از خاموش کردن می‌پرسم بیداری یا نه. جواب ندی، زنگ دوباره می‌خوره.", "Confirm you are awake after a delay or the alarm rings again."))
    ChoiceChips(wakeChecks, draft.wakeCheckMinutes, { minutes -> update { it.copy(wakeCheckMinutes = minutes) } })
}

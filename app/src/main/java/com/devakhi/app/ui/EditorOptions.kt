package com.devakhi.app.ui

import androidx.compose.runtime.Composable
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.SnoozeConfig

private val wakeChecks = listOf(0 to "خاموش", 3 to "۳ دقیقه", 5 to "۵ دقیقه", 10 to "۱۰ دقیقه")

@Composable
internal fun EditorSnoozeCard(draft: Alarm, update: EditorUpdate) {
    val snooze = draft.snooze
    fun change(edit: (SnoozeConfig) -> SnoozeConfig) = update { it.copy(snooze = edit(it.snooze)) }
    EditorCard("چرت") {
        EditorSwitch(
            title = "اجازهٔ چرت زدن",
            hint = if (draft.evil) "تو حالت بدجنس، چرت در کار نیست." else null,
            checked = snooze.enabled && !draft.evil,
            enabled = !draft.evil,
            onChange = { on -> change { it.copy(enabled = on) } },
        )
        if (snooze.enabled && !draft.evil) {
            EditorSlider("هر چرت", "${Fa.num(snooze.minutes)} دقیقه", snooze.minutes, 1..30) { minutes ->
                change { it.copy(minutes = minutes) }
            }
            EditorSlider("حداکثر", "${Fa.num(snooze.maxCount)} بار", snooze.maxCount, 1..10) { count ->
                change { it.copy(maxCount = count) }
            }
            EditorSwitch(
                title = "هر بار کوتاه‌تر",
                hint = "هر چرت یک دقیقه از قبلی کمتره.",
                checked = snooze.shrinking,
                onChange = { on -> change { it.copy(shrinking = on) } },
            )
        }
    }
}

@Composable
internal fun EditorEvilCard(evil: Boolean, onChange: (Boolean) -> Unit) {
    EditorCard(title = null) {
        EditorSwitch(
            title = "حالت بدجنس",
            hint = "چرت نداره، صدا رو نمی‌شه کم کرد، وسط مأموریت هم بلند می‌مونه و خروج اضطراری طولانی‌تره.",
            checked = evil,
            onChange = onChange,
        )
    }
}

@Composable
internal fun EditorWakeCheckCard(minutes: Int, onChange: (Int) -> Unit) {
    EditorCard("بیدار موندی؟") {
        EditorHint("چند دقیقه بعد از خاموش کردن می‌پرسم بیداری یا نه. جواب ندی، زنگ دوباره می‌خوره.")
        EditorChoices(wakeChecks, minutes, onChange)
    }
}

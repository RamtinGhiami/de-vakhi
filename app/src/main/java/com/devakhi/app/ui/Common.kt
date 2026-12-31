package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Snackbars that outlive the screen that asked for them, such as "saved" after the editor closes. */
internal class Messages(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(text: String) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            host.showSnackbar(text)
        }
    }
}

/** Null in tests and previews that show a screen on its own. */
internal val LocalMessages = staticCompositionLocalOf<Messages?> { null }

@Composable
internal fun MessagesHost() {
    LocalMessages.current?.let { SnackbarHost(it.host) }
}

private val alarmJson = Json { ignoreUnknownKeys = true }

internal fun encodeAlarm(alarm: Alarm): String = alarmJson.encodeToString(Alarm.serializer(), alarm)

internal fun decodeAlarm(text: String): Alarm? =
    runCatching { alarmJson.decodeFromString(Alarm.serializer(), text) }.getOrNull()

internal val AlarmSaver = Saver<Alarm, String>(save = { encodeAlarm(it) }, restore = { decodeAlarm(it) })

/** The current time, refreshed on every full minute, on resume, and when [key] changes. */
@Composable
internal fun rememberNow(key: Any?): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, key) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000 - now % 60_000)
            }
        }
    }
    return now
}

/** For example «۷ ساعت و ۲۰ دقیقهٔ دیگه». */
internal fun remaining(millis: Long): String {
    val text = Fa.duration(millis)
    return if (text.endsWith("ه")) localText("${text}\u0654 دیگه", "In ${text}") else localText("$text دیگه", "In $text")
}

internal fun clock(at: Long): String {
    val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    return Fa.time(time.hour, time.minute)
}

/** The day of [at] as people say it: امروز، فردا، or the name of the day. */
internal fun dayWord(at: Long, now: Long): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val distance = ChronoUnit.DAYS.between(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), day)
    val name = Fa.dayName(day.dayOfWeek.value)
    return when {
        distance <= 0L -> localText("امروز", "Today")
        distance == 1L -> localText("فردا", "Tomorrow")
        // A one-time date can be months away.
        distance >= 14L -> Fa.date(at)
        distance >= 7L -> localText("$name هفتهٔ بعد", "Next $name")
        else -> name
    }
}

/** What to say after an alarm was saved or turned on. Call it after the engine has scheduled it. */
internal fun armedMessage(id: Int): String {
    val state = Store.state.value
    if (state.settings.pauseUntil > System.currentTimeMillis()) return localText("ذخیره شد؛ ولی فعلاً همهٔ زنگ‌ها متوقفن", "Saved. Alarms are paused")
    val at = state.alarms.firstOrNull { it.id == id }?.armedAt ?: 0
    if (at == 0L) return localText("ذخیره شد", "Saved")
    return localText("زنگ برای ${remaining(at - System.currentTimeMillis())} تنظیم شد", "Alarm set. ${remaining(at - System.currentTimeMillis())}")
}

@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    dismiss: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

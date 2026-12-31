package com.devakhi.app.ui

import com.devakhi.app.core.localText

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.Notices
import com.devakhi.app.core.Phase
import com.devakhi.app.core.RingSession
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.ring.RingActivity
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.EmptyState
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SunSheet
import com.devakhi.app.ui.design.SunSlider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

private enum class HomeSheet { SERIES, QUICK, PAUSE, SLEEP }

@Composable
fun HomeScreen(
    state: AppState,
    now: Long,
    onEdit: (Alarm) -> Unit,
    onAdd: () -> Unit,
    onOpenHealth: () -> Unit,
) {
    val context = LocalContext.current
    val messages = LocalMessages.current
    var problems by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(state.alarms) {
        problems = Health.problems(context).size
        onPauseOrDispose { }
    }
    var sheet by rememberSaveable { mutableStateOf<HomeSheet?>(null) }
    /** The ids to delete once confirmed; empty while nothing is asked. */
    var deleting by rememberSaveable { mutableStateOf(intArrayOf()) }
    var selection by rememberSaveable { mutableStateOf(intArrayOf()) }
    val alarms = remember(state.alarms) { state.alarms.sortedWith(compareBy({ it.hour }, { it.minute })) }
    val picked = alarms.map { it.id }.filter { it in selection }
    val selecting = picked.isNotEmpty()
    fun toggle(id: Int) {
        selection = (if (id in picked) picked - id else picked + id).toIntArray()
    }
    fun enable(id: Int, on: Boolean) {
        Engine.setEnabled(context, id, on)
        if (!on) return
        // The engine switches a one-time alarm with a past date straight off again.
        val still = Store.state.value.alarms.firstOrNull { it.id == id }?.enabled == true
        messages?.show(if (still) armedMessage(id) else localText("تاریخش گذشته؛ بازش کن و یه روز دیگه انتخاب کن", "Choose a future date"))
    }
    BackHandler(enabled = selecting) { selection = intArrayOf() }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { MessagesHost() },
        // At the start side, so that it never covers a switch.
        floatingActionButtonPosition = FabPosition.Start,
        floatingActionButton = {
            if (!selecting) {
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) { Icon(Icons.Default.Add, contentDescription = localText("زنگ جدید", "New alarm")) }
            }
        },
        bottomBar = {
            if (selecting) {
                HomeSelectionBar(
                    count = picked.size,
                    onEnable = { on ->
                        picked.forEach { Engine.setEnabled(context, it, on) }
                        selection = intArrayOf()
                    },
                    onDelete = { deleting = picked.toIntArray() },
                    onClose = { selection = intArrayOf() },
                )
            }
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            // The last card must be able to scroll clear of the floating button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item(key = "header") {
                HomeHeader(state, now, onSleep = { sheet = HomeSheet.SLEEP })
            }
            if (state.settings.pauseUntil > now) {
                item(key = "paused") {
                    val until = state.settings.pauseUntil
                    HomeNotice(
                        title = localText("توقف موقت زنگ‌ها", "Alarms paused"),
                        text = localText("تا ${Fa.date(until)}، ساعت ${clock(until)} زنگی پخش نمی‌شود.", "Paused until ${Fa.date(until)} at ${clock(until)}"),
                        action = localText("ادامه", "Resume"),
                        onAction = { Engine.pause(context, 0) },
                    )
                }
            }
            if (state.dataLost) {
                item(key = "lost") {
                    HomeNotice(
                        title = localText("بازیابی زنگ‌ها ناموفق بود", "Could not restore alarms"),
                        text = localText("پیش از خواب، زنگ‌ها را دوباره تنظیم کنید.", "Set your alarms again before bed."),
                        action = localText("متوجه شدم", "Got it"),
                        onAction = { Store.update { it.copy(dataLost = false) } },
                    )
                }
            }
            state.session?.takeIf { it.phase == Phase.SNOOZED || it.phase == Phase.CHECK_WAIT }?.let { session ->
                item(key = "session") {
                    HomeSessionNotice(session) { context.startActivity(RingActivity.intent(context)) }
                }
            }
            if (problems > 0) {
                item(key = "health") {
                    HomeNotice(
                        title = localText("عملکرد زنگ نیاز به بررسی دارد", "Check alarm settings"),
                        text = localText("${Fa.num(problems)} مورد در تنظیمات دستگاه نیاز به بررسی دارد.", "Device settings to review: ${Fa.num(problems)}"),
                        onClick = onOpenHealth,
                    )
                }
            }
            item(key = "tools") {
                // Nothing stays selected: these are actions drawn as the app's pills.
                ChoiceChips<HomeSheet?>(
                    listOf(
                        HomeSheet.SERIES to localText("زنگ پیاپی", "Series"),
                        HomeSheet.QUICK to localText("چرت", "Nap"),
                        HomeSheet.PAUSE to localText("توقف", "Pause"),
                    ),
                    selected = null,
                    onSelect = { sheet = it },
                )
            }
            if (alarms.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        localText("زنگی ثبت نشده است", "No alarms yet"),
                        localText("برای شروع، زمان بیداری را انتخاب کنید.", "Choose a wake-up time to begin."),
                        actionText = localText("زنگ جدید", "New alarm"),
                        onAction = onAdd,
                    )
                }
            }
            items(alarms, key = { it.id }) { alarm ->
                HomeAlarmCard(
                    alarm = alarm,
                    now = now,
                    picked = (alarm.id in picked).takeIf { selecting },
                    onClick = { if (selecting) toggle(alarm.id) else onEdit(alarm) },
                    onLongClick = { toggle(alarm.id) },
                    onEnabled = { on -> enable(alarm.id, on) },
                    onSkip = { Engine.skipNext(context, alarm.id) },
                    onUndoSkip = { Engine.undoSkip(context, alarm.id) },
                    onCopy = {
                        // Off, or the two would ring at the same moment.
                        Engine.save(context, alarm.copy(id = 0, enabled = false, skipUntil = 0, armedAt = 0))
                        messages?.show(localText("کپی شد؛ فعلاً خاموشه", "Copy created and switched off"))
                    },
                    onDelete = { deleting = intArrayOf(alarm.id) },
                )
            }
        }
    }

    val close = { sheet = null }
    when (sheet) {
        HomeSheet.SERIES -> EditorSeriesSheet(
            alarms = alarms,
            onCreate = { series ->
                series.forEach { Engine.save(context, it) }
                sheet = null
                messages?.show(localText("${Fa.num(series.size)} تا زنگ ساخته شد", "Alarms created: ${Fa.num(series.size)}"))
            },
            onDismiss = close,
        )
        HomeSheet.QUICK -> SunSheet(close, localText("چرت", "Nap")) {
            ChoiceChips<Int>(
                listOf(10, 15, 20, 30, 45, 60, 90, 120).map { it to localText("${Fa.num(it)} دقیقه", "${Fa.num(it)} min") },
                selected = 0,
                onSelect = { minutes ->
                    sheet = null
                    messages?.show(quickRing(context, minutes))
                },
            )
        }
        HomeSheet.PAUSE -> HomePauseSheet(
            onPause = { until ->
                sheet = null
                Engine.pause(context, until)
                messages?.show(localText("همهٔ زنگ‌ها تا ${Fa.date(until)} متوقف شدن", "Paused until ${Fa.date(until)}"))
            },
            onDismiss = close,
        )
        HomeSheet.SLEEP -> SunSheet(close, localText("مدت خواب", "Sleep duration")) {
            val hours = state.settings.sleepHours
            SunSlider(localText("خواب شب", "Nightly sleep"), localText("${Fa.num(hours)} ساعت", "${Fa.num(hours)} h"), hours, 4..12) { value ->
                Engine.settings(context) { it.copy(sleepHours = value) }
            }
        }
        null -> Unit
    }

    if (deleting.isNotEmpty()) {
        ConfirmDialog(
            title = if (deleting.size == 1) localText("این زنگ حذف شود؟", "Delete alarm?") else localText("${Fa.num(deleting.size)} تا زنگ حذف شوند؟", "Delete ${Fa.num(deleting.size)} alarms?"),
            text = localText("این عملیات قابل بازگشت نیست.", "This cannot be undone."),
            confirm = localText("حذف", "Delete"),
            dismiss = localText("انصراف", "Cancel"),
            onConfirm = {
                deleting.forEach { Engine.delete(context, it) }
                deleting = intArrayOf()
                selection = intArrayOf()
            },
            onDismiss = { deleting = intArrayOf() },
        )
    }
}

/** The next alarm and when to go to bed for it. */
@Composable
private fun HomeHeader(state: AppState, now: Long, onSleep: () -> Unit) {
    val next = state.alarms.filter { it.enabled && it.armedAt > now }.minByOrNull { it.armedAt }
    GlassCard(
        highlight = next != null,
        onClick = onSleep.takeIf { next != null },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column {
            Text(
                if (next == null) localText("زنگ فعالی ندارید", "No active alarms") else remaining(next.armedAt - now),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (next == null) {
                    localText("با د وخی به زندگیت دیسیپلین بده", "Start your day with discipline")
                } else {
                    localText("زنگ بعدی ${dayWord(next.armedAt, now)}، ساعت ${clock(next.armedAt)}", "Next alarm: ${dayWord(next.armedAt, now)} at ${clock(next.armedAt)}")
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            sleepHint(next?.armedAt, state.settings.sleepHours, now)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

/** Only for an alarm of the coming night; a bedtime for next week helps nobody. */
private fun sleepHint(ringAt: Long?, sleepHours: Int, now: Long): String? {
    if (ringAt == null || ringAt - now > DAY + DAY / 2) return null
    val asleep = Notices.FALL_ASLEEP_MINUTES * MINUTE
    val bed = ringAt - sleepHours * 60 * MINUTE - asleep
    return when {
        bed > now -> localText("برای ${Fa.num(sleepHours)} ساعت خواب، تا ساعت ${clock(bed)} بخوابید", "For ${Fa.num(sleepHours)} hours of sleep, go to bed by ${clock(bed)}")
        ringAt - now > asleep -> localText("خواب ممکن تا زنگ بعدی: ${Fa.duration(ringAt - now - asleep)}", "Time to sleep: ${Fa.duration(ringAt - now - asleep)}")
        else -> null
    }
}

@Composable
private fun HomeSessionNotice(session: RingSession, onClick: () -> Unit) {
    val snoozed = session.phase == Phase.SNOOZED
    HomeNotice(
        title = if (snoozed) localText("چرت تا ساعت ${clock(session.nextAt)}", "Snoozed until ${clock(session.nextAt)}") else localText("تأیید بیداری", "Wake check"),
        text = if (snoozed) {
            localText("بیدار شدی؟ بزن و مأموریت رو تموم کن.", "Tap to complete your mission.")
        } else {
            localText("ساعت ${clock(session.nextAt)} می‌پرسم بیداری یا نه.", "Check at ${clock(session.nextAt)}")
        },
        onClick = onClick,
    )
}

/** A card above the list, with an optional button. */
@Composable
private fun HomeNotice(
    title: String,
    text: String,
    onClick: (() -> Unit)? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    GlassCard(highlight = true, onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            if (action != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun HomeSelectionBar(count: Int, onEnable: (Boolean) -> Unit, onDelete: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = localText("لغو انتخاب", "Clear selection")) }
            Text(localText("${Fa.num(count)} تا انتخاب شده", "${Fa.num(count)} selected"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onDelete) { Text(localText("حذف", "Delete"), color = MaterialTheme.colorScheme.error) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(localText("روشن", "On"), { onEnable(true) }, Modifier.weight(1f))
            SecondaryButton(localText("خاموش", "Off"), { onEnable(false) }, Modifier.weight(1f))
        }
    }
}

/** «توقفٔ زنگ‌ها». A picked date is the first day on which alarms ring again. */
@Composable
private fun HomePauseSheet(onPause: (Long) -> Unit, onDismiss: () -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    SunSheet(onDismiss, localText("توقفٔ زنگ‌ها", "Pause alarms")) {
        ChoiceChips<Int>(
            listOf(1 to localText("۱ روز", "1 day"), 3 to localText("۳ روز", "3 days"), 7 to localText("۱ هفته", "1 week"), -1 to localText("تا یه تاریخ", "Until a date")),
            selected = if (picking) -1 else 0,
            onSelect = { days ->
                if (days < 0) picking = true else onPause(System.currentTimeMillis() + days * DAY)
            },
        )
        if (picking) {
            EditorHint(localText("روزی رو انتخاب کن که زنگ‌ها دوباره کار کنن.", "Choose when alarms should resume."))
            EditorDatePicker(
                selected = null,
                onPick = { date ->
                    onPause(date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
                },
                first = LocalDate.now().plusDays(1),
            )
        }
    }
}

/** Sets a one-time alarm [minutes] from now and returns what to tell the user. */
private fun quickRing(context: Context, minutes: Int): String {
    val label = localText("چرت ${Fa.num(minutes)} دقیقه‌ای", "${Fa.num(minutes)} min nap")
    // Rounded up, so that nobody gets less sleep than they asked for.
    val at = Math.floorDiv(System.currentTimeMillis() + minutes * 60_000L + 59_999, 60_000L) * 60_000
    val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    val alarm = Alarm(
        hour = time.hour,
        minute = time.minute,
        label = label,
        missions = listOf(MissionConfig(MissionType.MATH, difficulty = 1, count = 1)),
    )
    // Old quick alarms are cleared away, but not one that the user has changed.
    Store.state.value.alarms
        .filter {
            !it.enabled && it.copy(
                id = 0, hour = alarm.hour, minute = alarm.minute, enabled = true, armedAt = 0, skipUntil = 0,
            ) == alarm
        }
        .forEach { Engine.delete(context, it.id) }
    Engine.save(context, alarm)
    return localText("بخواب، ساعت ${clock(at)} بیدارت می‌کنم", "Wake-up time: ${clock(at)}")
}

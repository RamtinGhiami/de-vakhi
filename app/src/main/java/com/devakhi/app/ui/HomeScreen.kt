package com.devakhi.app.ui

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
        messages?.show(if (still) armedMessage(id) else "تاریخش گذشته؛ بازش کن و یه روز دیگه انتخاب کن")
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
                ) { Icon(Icons.Default.Add, contentDescription = "زنگ جدید") }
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
                        title = "همهٔ زنگ‌ها متوقفن",
                        text = "تا ${Fa.date(until)}، ساعت ${clock(until)} هیچ زنگی نمی‌خوره.",
                        action = "ادامه",
                        onAction = { Engine.pause(context, 0) },
                    )
                }
            }
            if (state.dataLost) {
                item(key = "lost") {
                    HomeNotice(
                        title = "زنگ‌های قبلیت خونده نشد",
                        text = "از اول چیدمشون. قبل از خواب یه نگاه بنداز و دوباره تنظیمشون کن.",
                        action = "فهمیدم",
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
                        title = "ممکنه زنگ درست نخوره",
                        text = "${Fa.num(problems)} تا تنظیم گوشی باید درست بشه. بزن تا با هم درستش کنیم.",
                        onClick = onOpenHealth,
                    )
                }
            }
            item(key = "tools") {
                // Nothing stays selected: these are actions drawn as the app's pills.
                ChoiceChips<HomeSheet?>(
                    listOf(
                        HomeSheet.SERIES to "چند زنگ پشت هم",
                        HomeSheet.QUICK to "چرت سریع",
                        HomeSheet.PAUSE to "توقف همه",
                    ),
                    selected = null,
                    onSelect = { sheet = it },
                )
            }
            if (alarms.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        "هنوز زنگی نداری",
                        "اولیش رو بساز، صبح با من.",
                        actionText = "زنگ جدید",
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
                        messages?.show("کپی شد؛ فعلاً خاموشه")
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
                messages?.show("${Fa.num(series.size)} تا زنگ ساخته شد")
            },
            onDismiss = close,
        )
        HomeSheet.QUICK -> SunSheet(close, "چرت سریع") {
            ChoiceChips<Int>(
                listOf(10, 15, 20, 30, 45, 60, 90, 120).map { it to "${Fa.num(it)} دقیقه" },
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
                messages?.show("همهٔ زنگ‌ها تا ${Fa.date(until)} متوقف شدن")
            },
            onDismiss = close,
        )
        HomeSheet.SLEEP -> SunSheet(close, "چند ساعت می‌خوابی؟") {
            val hours = state.settings.sleepHours
            SunSlider("خواب شب", "${Fa.num(hours)} ساعت", hours, 4..12) { value ->
                Engine.settings(context) { it.copy(sleepHours = value) }
            }
        }
        null -> Unit
    }

    if (deleting.isNotEmpty()) {
        ConfirmDialog(
            title = if (deleting.size == 1) "این زنگ حذف بشه؟" else "${Fa.num(deleting.size)} تا زنگ حذف بشن؟",
            text = "دیگه برنمی‌گرده.",
            confirm = "حذف کن",
            dismiss = "نه، باشه",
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
                if (next == null) "فعلاً زنگی روشن نیست" else remaining(next.armedAt - now),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                if (next == null) {
                    "راحت بخواب، یا یکی رو روشن کن."
                } else {
                    "زنگ بعدی ${dayWord(next.armedAt, now)}، ساعت ${clock(next.armedAt)}"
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
        bed > now -> "برای ${Fa.num(sleepHours)} ساعت خواب، تا ساعت ${clock(bed)} برو تو تخت"
        ringAt - now > asleep -> "الان بخوابی، ${Fa.duration(ringAt - now - asleep)} می‌خوابی"
        else -> null
    }
}

@Composable
private fun HomeSessionNotice(session: RingSession, onClick: () -> Unit) {
    val snoozed = session.phase == Phase.SNOOZED
    HomeNotice(
        title = if (snoozed) "چرت تا ساعت ${clock(session.nextAt)}" else "آفرین! دوباره نخوابی‌ها",
        text = if (snoozed) {
            "بیدار شدی؟ بزن و مأموریت رو تموم کن."
        } else {
            "ساعت ${clock(session.nextAt)} می‌پرسم بیداری یا نه."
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
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "لغو انتخاب") }
            Text("${Fa.num(count)} تا انتخاب شده", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onDelete) { Text("حذف", color = MaterialTheme.colorScheme.error) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("روشن", { onEnable(true) }, Modifier.weight(1f))
            SecondaryButton("خاموش", { onEnable(false) }, Modifier.weight(1f))
        }
    }
}

/** «توقف همهٔ زنگ‌ها». A picked date is the first day on which alarms ring again. */
@Composable
private fun HomePauseSheet(onPause: (Long) -> Unit, onDismiss: () -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    SunSheet(onDismiss, "توقف همهٔ زنگ‌ها") {
        ChoiceChips<Int>(
            listOf(1 to "۱ روز", 3 to "۳ روز", 7 to "۱ هفته", -1 to "تا یه تاریخ"),
            selected = if (picking) -1 else 0,
            onSelect = { days ->
                if (days < 0) picking = true else onPause(System.currentTimeMillis() + days * DAY)
            },
        )
        if (picking) {
            EditorHint("روزی رو انتخاب کن که زنگ‌ها دوباره کار کنن.")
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
    val label = "چرت ${Fa.num(minutes)} دقیقه‌ای"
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
    return "بخواب، ساعت ${clock(at)} بیدارت می‌کنم"
}

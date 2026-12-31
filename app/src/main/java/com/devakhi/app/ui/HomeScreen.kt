package com.devakhi.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.devakhi.app.core.Phase
import com.devakhi.app.core.RingSession
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.ring.RingActivity
import java.time.Instant
import java.time.ZoneId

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
    var deleting by rememberSaveable { mutableStateOf<Int?>(null) }
    val alarms = remember(state.alarms) { state.alarms.sortedWith(compareBy({ it.hour }, { it.minute })) }

    Scaffold(
        snackbarHost = { MessagesHost() },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text("زنگ جدید") },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = onAdd,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            // The last card must be able to scroll clear of the floating button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") { HomeHeader(state.alarms, now) }
            if (state.dataLost) {
                item(key = "lost") {
                    HomeNotice(
                        icon = Icons.Default.Warning,
                        title = "زنگ‌های قبلیت خونده نشد",
                        text = "از اول چیدمشون. قبل از خواب یه نگاه بنداز و دوباره تنظیمشون کن.",
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                        onDismiss = { Store.update { it.copy(dataLost = false) } },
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
                        icon = Icons.Default.Warning,
                        title = "ممکنه زنگ درست نخوره",
                        text = "${Fa.num(problems)} تا تنظیم گوشی باید درست بشه. بزن تا با هم درستش کنیم.",
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onOpenHealth,
                    )
                }
            }
            item(key = "quick") {
                HomeQuickRings { minutes ->
                    val text = quickRing(context, minutes)
                    messages?.show(text)
                }
            }
            if (alarms.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "هنوز زنگی نداری. اولیش رو بساز، صبح با من.",
                        modifier = Modifier.padding(vertical = 24.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(alarms, key = { it.id }) { alarm ->
                HomeAlarmCard(
                    alarm = alarm,
                    now = now,
                    onClick = { onEdit(alarm) },
                    onEnabled = { on ->
                        Engine.setEnabled(context, alarm.id, on)
                        if (on) messages?.show(armedMessage(alarm.id))
                    },
                    onSkip = { Engine.skipNext(context, alarm.id) },
                    onUndoSkip = { Engine.undoSkip(context, alarm.id) },
                    onCopy = {
                        // Off, or the two would ring at the same moment.
                        Engine.save(context, alarm.copy(id = 0, enabled = false, skipUntil = 0, armedAt = 0))
                        messages?.show("کپی شد؛ فعلاً خاموشه")
                    },
                    onDelete = { deleting = alarm.id },
                )
            }
        }
    }

    deleting?.let { id ->
        ConfirmDialog(
            title = "این زنگ حذف بشه؟",
            text = "دیگه برنمی‌گرده.",
            confirm = "حذف کن",
            dismiss = "نه، باشه",
            onConfirm = {
                Engine.delete(context, id)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun HomeHeader(alarms: List<Alarm>, now: Long) {
    val next = alarms.filter { it.enabled && it.armedAt > now }.minByOrNull { it.armedAt }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(
            if (next == null) "د وخی" else "زنگ بعدی",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (next == null) "فعلاً زنگی روشن نیست" else remaining(next.armedAt - now),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            if (next == null) {
                "راحت بخواب، یا یکی رو روشن کن."
            } else {
                "${dayWord(next.armedAt, now)}، ساعت ${clock(next.armedAt)}"
            },
            style = MaterialTheme.typography.bodyLarge,
            color = if (next == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun HomeSessionNotice(session: RingSession, onClick: () -> Unit) {
    val snoozed = session.phase == Phase.SNOOZED
    HomeNotice(
        icon = Icons.Default.Notifications,
        title = if (snoozed) "چرت تا ساعت ${clock(session.nextAt)}" else "آفرین! دوباره نخوابی‌ها",
        text = if (snoozed) {
            "بیدار شدی؟ بزن و مأموریت رو تموم کن."
        } else {
            "ساعت ${clock(session.nextAt)} می‌پرسم بیداری یا نه."
        },
        container = MaterialTheme.colorScheme.secondaryContainer,
        content = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onClick,
    )
}

/** A card above the list. It either leads somewhere ([onClick]) or can be put away ([onDismiss]). */
@Composable
private fun HomeNotice(
    icon: ImageVector,
    title: String,
    text: String,
    container: Color,
    content: Color,
    onClick: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val colors = CardDefaults.cardColors(containerColor = container, contentColor = content)
    val body: @Composable () -> Unit = {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "بستن") }
            }
        }
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), colors = colors) { body() }
    } else {
        Card(modifier = Modifier.fillMaxWidth(), colors = colors) { body() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeQuickRings(onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "چرت سریع",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60, 90).forEach { minutes ->
                AssistChip(onClick = { onPick(minutes) }, label = { Text("${Fa.num(minutes)} دقیقه") })
            }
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

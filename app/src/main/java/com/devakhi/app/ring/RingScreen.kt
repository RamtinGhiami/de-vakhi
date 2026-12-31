package com.devakhi.app.ring

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.Outcome
import com.devakhi.app.core.Phase
import com.devakhi.app.core.RingSession
import com.devakhi.app.core.Stats
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.missions.MissionHost
import com.devakhi.app.missions.MissionScope
import com.devakhi.app.missions.MissionSupport
import com.devakhi.app.missions.iconRes
import com.devakhi.app.missions.summary
import com.devakhi.app.missions.title
import java.time.ZoneId
import kotlinx.coroutines.delay

private const val GOODBYE_MILLIS = 2_500L

@Composable
fun RingScreen(session: RingSession?, onClose: () -> Unit) {
    var last by remember { mutableStateOf<RingSession?>(null) }
    SideEffect { if (session != null) last = session }
    val ended = last
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            session != null -> LiveSession(session, onClose)
            ended != null -> Goodbye(ended, onClose)
            else -> LaunchedEffect(Unit) { onClose() }
        }
    }
}

@Composable
private fun LiveSession(session: RingSession, onClose: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    // Stays open from one mission to the next, but every new ringing starts with the overview.
    var opened by rememberSaveable(session.seed) { mutableStateOf(false) }
    var exiting by rememberSaveable(session.seed) { mutableStateOf(false) }
    val mission = session.currentMission?.let { remember(it) { MissionSupport.orFallback(context, it) } }
    val panel = exiting && (session.phase == Phase.RINGING || session.phase == Phase.SNOOZED)
    val onExit: () -> Unit = {
        if (session.test) {
            Engine.emergencyExit(context)
        } else {
            focus.clearFocus()
            exiting = true
        }
    }

    Box(Modifier.fillMaxSize()) {
        // The mission stays composed under the panel, so that a change of mind costs no progress.
        Box(if (panel) Modifier.clearAndSetSemantics { } else Modifier) {
            when (session.phase) {
                Phase.RINGING -> {
                    val showing = opened && mission != null
                    // The mission that was left with "back" stays composed under the overview, so
                    // that its progress is not lost.
                    var left by remember(session.seed) { mutableStateOf<Int?>(null) }
                    if (mission != null && (showing || left == session.missionIndex)) {
                        Box(if (showing) Modifier else Modifier.clearAndSetSemantics { }) {
                            MissionView(
                                session,
                                mission,
                                hidden = !showing,
                                onBack = {
                                    focus.clearFocus()
                                    left = session.missionIndex
                                    opened = false
                                },
                                onExit = onExit,
                            )
                        }
                    }
                    if (!showing) {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            Overview(session, mission, onOpen = { opened = true }, onExit = onExit)
                        }
                    }
                }
                Phase.SNOOZED -> Snoozed(session, onExit, onClose)
                Phase.CHECK_WAIT -> CheckWait(session, onClose)
                Phase.CHECK_ASK -> CheckAsk(session)
            }
        }
        // Not a dialog: its own window would let the volume keys through to the ringing sound.
        if (panel) EmergencyPanel(session.alarm.evil, onBack = { exiting = false })
    }
}

/** What there is to read in the middle (scrolls if it has to), what there is to press at the bottom. */
@Composable
private fun RingLayout(actions: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = actions,
        )
    }
}

@Composable
private fun Overview(session: RingSession, mission: MissionConfig?, onOpen: () -> Unit, onExit: () -> Unit) {
    val context = LocalContext.current
    Sunrise()
    RingLayout(
        actions = {
            if (mission == null) {
                HoldButton(
                    text = "بیدارم؛ ۲ ثانیه نگه دار تا قطع بشه",
                    spokenText = "بیدارم؛ بزن تا بعد از ۲ ثانیه قطع بشه",
                    seconds = 2,
                    prominent = true,
                    onDone = { Engine.missionDone(context) },
                )
            } else {
                MainButton("پاشدم، بزن بریم", onOpen)
            }
            if (session.canSnooze) {
                val snooze = session.alarm.snooze
                val minutes = Fa.num(snooze.minutesFor(session.snoozesUsed))
                val left = Fa.num(snooze.maxCount - session.snoozesUsed)
                OutlinedButton({ Engine.snooze(context) }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("$minutes دقیقه چرت · $left بار مونده", textAlign = TextAlign.Center)
                }
            }
            ExitButton(session.test, onExit)
        },
    ) {
        LiveClock()
        DateText()
        Spacer(Modifier.height(16.dp))
        Text(
            session.alarm.label.ifBlank { "د وخی!" },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        if (mission != null) {
            Spacer(Modifier.height(24.dp))
            MissionCard(session, mission)
        }
        if (session.alarm.evil) {
            Spacer(Modifier.height(12.dp))
            Surface(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    "حالت بدجنس: چرت نداریم",
                    Modifier.padding(12.dp),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MissionCard(session: RingSession, mission: MissionConfig) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(mission.type.iconRes()),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    missionNumber(session),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(mission.type.title(), style = MaterialTheme.typography.titleMedium)
                Text(
                    mission.summary(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun missionNumber(session: RingSession) =
    "مأموریت ${Fa.num(session.missionIndex + 1)} از ${Fa.num(session.missions.size)}"

@Composable
private fun MissionView(
    session: RingSession,
    mission: MissionConfig,
    hidden: Boolean,
    onBack: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val seed = session.seed
    val index = session.missionIndex
    val scope = remember(seed, index) {
        MissionScope(
            seed = seed + index,
            evil = session.alarm.evil,
            onActivity = { Engine.missionActivity() },
            onDone = {
                // A late or second call must not finish the mission that comes after this one.
                val current = Store.state.value.session
                if (current?.seed == seed && current.missionIndex == index) Engine.missionDone(context)
            },
        )
    }
    BackHandler(enabled = !hidden, onBack = onBack)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت") }
            Column(Modifier.weight(1f)) {
                LiveClock(style = MaterialTheme.typography.titleLarge)
                Text(
                    missionNumber(session),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExitButton(session.test, onExit)
        }
        key(seed, index) {
            MissionHost(mission, scope, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
private fun ExitButton(test: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.heightIn(min = 48.dp)) {
        Text(
            if (test) "پایان آزمایش" else "خروج اضطراری",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmergencyPanel(evil: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val seconds = if (evil) 60 else 20
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        RingLayout(
            actions = {
                HoldButton(
                    text = "${Fa.num(seconds)} ثانیه نگه دار",
                    spokenText = "شروع شمارش ${Fa.num(seconds)} ثانیه‌ای",
                    seconds = seconds,
                    prominent = false,
                    onDone = { Engine.emergencyExit(context) },
                )
                MainButton("پشیمون شدم، برگردیم", onBack)
            },
        ) {
            Text("خروج اضطراری", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Detail("فقط برای وقتی که واقعاً نمی‌تونی مأموریت رو انجام بدی. اگه وسطش ول کنی، از اول شمرده می‌شه.")
            Spacer(Modifier.height(8.dp))
            Detail("توی سابقه‌ات هم «خروج اضطراری» ثبت می‌شه.")
        }
    }
}

@Composable
private fun Snoozed(session: RingSession, onExit: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    RingLayout(
        actions = {
            MainButton("بیدارم، تمومش کنیم") { Engine.endSnooze(context) }
            CloseButton(onClose)
            ExitButton(test = false, onClick = onExit)
        },
    ) {
        Text("یه چرت کوچولو", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Countdown(session.nextAt)
        Detail("ساعت ${clockText(session.nextAt)} دوباره صدات می‌کنم")
    }
}

@Composable
private fun CheckWait(session: RingSession, onClose: () -> Unit) {
    RingLayout(actions = { CloseButton(onClose) }) {
        Text("آفرین!", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Detail("ساعت ${clockText(session.nextAt)} یه سر می‌زنم ببینم هنوز بیداری یا نه. دوباره نخوابی‌ها!")
    }
}

@Composable
private fun CheckAsk(session: RingSession) {
    val context = LocalContext.current
    RingLayout(
        actions = {
            Button(
                { Engine.confirmAwake(context) },
                Modifier.fillMaxWidth().heightIn(min = 160.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text("آره، بیدارم", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            }
        },
    ) {
        Text("هنوز بیداری؟", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Countdown(session.nextAt)
        Detail("اگه تا اون موقع جواب ندی، زنگ دوباره می‌خوره")
    }
}

@Composable
private fun Goodbye(ended: RingSession, onClose: () -> Unit) {
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(Unit) {
        delay(GOODBYE_MILLIS)
        close()
    }
    val (title, detail) = remember { goodbyeText(ended) }
    RingLayout(actions = { }) {
        LiveClock()
        DateText()
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Detail(detail)
    }
}

private fun goodbyeText(ended: RingSession): Pair<String, String> {
    if (ended.test) return "آزمایش تموم شد" to "زنگ واقعی هم همین‌جوری بیدارت می‌کنه."
    val history = Store.state.value.history
    return when (history.lastOrNull { it.startedAt == ended.startedAt }?.outcome) {
        Outcome.EMERGENCY -> "زنگ قطع شد" to "به اسم خروج اضطراری توی سابقه ثبت شد."
        Outcome.MISSED -> "این بار نشد" to "زنگ جوابی نگرفت و خودش قطع شد. فردا از نو!"
        else -> {
            val streak = Stats.streak(history, ZoneId.systemDefault())
            "صبح بخیر!" to
                if (streak > 1) "${Fa.num(streak)} روز پشت سر هم پای زنگت بیدار شدی." else "شروع خوبیه، فردا هم همین‌جوری."
        }
    }
}

@Composable
private fun MainButton(text: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 64.dp), shape = MaterialTheme.shapes.large) {
        Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    OutlinedButton(onClose, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("بستن صفحه") }
}

@Composable
private fun DateText() {
    val now by rememberNow()
    Detail(Fa.date(now))
}

@Composable
private fun Detail(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

/** A faint sun that slowly comes up from below the screen. */
@Composable
private fun Sunrise() {
    val color = MaterialTheme.colorScheme.primary
    // Read only while drawing, so that a frame costs one draw and no recomposition.
    val height = rememberInfiniteTransition(label = "sunrise").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "height",
    )
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height * (1.1f - 0.3f * height.value))
        val radius = size.minDimension * 0.9f
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent), center, radius),
            radius,
            center,
        )
    }
}

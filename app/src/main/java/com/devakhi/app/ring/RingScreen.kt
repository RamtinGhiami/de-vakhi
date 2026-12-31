package com.devakhi.app.ring

import com.devakhi.app.core.localText

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.Outcome
import com.devakhi.app.core.Phase
import com.devakhi.app.core.RingSession
import com.devakhi.app.core.Settings
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.missions.MissionHost
import com.devakhi.app.missions.MissionScope
import com.devakhi.app.missions.MissionSupport
import com.devakhi.app.missions.iconRes
import com.devakhi.app.missions.summary
import com.devakhi.app.missions.title
import com.devakhi.app.ui.design.Dv
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SunriseBackground

@Composable
fun RingScreen(session: RingSession?, settings: Settings, onClose: () -> Unit) {
    var last by remember { mutableStateOf<RingSession?>(null) }
    SideEffect { if (session != null) last = session }
    val ended = last
    val outcome = if (session == null && ended != null) {
        remember(ended) { Store.state.value.history.lastOrNull { it.startedAt == ended.startedAt }?.outcome }
    } else {
        null
    }
    val shown = session ?: ended
    val target = when {
        shown == null -> 0f
        session == null && (shown.test || outcome == Outcome.AWAKE) -> 1f
        else -> sunProgress(shown.phase, shown.missionIndex, shown.missions.size)
    }
    // Held here and not per screen, so that the sun is seen climbing from one screen to the next.
    val sun = animateFloatAsState(target, tween(1600), label = "climb")
    SunriseBackground(target) {
        when {
            session != null -> LiveSession(session, settings, sun, onClose)
            ended != null -> Goodbye(ended, outcome, settings.quotes, sun, onClose)
            else -> LaunchedEffect(Unit) { onClose() }
        }
    }
}

@Composable
private fun LiveSession(session: RingSession, settings: Settings, sun: State<Float>, onClose: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    // Stays open from one mission to the next, but every new ringing starts with the overview.
    var opened by rememberSaveable(session.seed) { mutableStateOf(false) }
    var exiting by rememberSaveable(session.seed) { mutableStateOf(false) }
    val mission = session.currentMission?.let { remember(it) { MissionSupport.orFallback(context, it) } }
    val canExit = session.test || settings.emergencyExit
    val panel = canExit && exiting && (session.phase == Phase.RINGING || session.phase == Phase.SNOOZED)
    // Null hides the button: the emergency exit exists only for those who switched it on.
    val onExit: (() -> Unit)? = if (!canExit) {
        null
    } else {
        {
            if (session.test) {
                Engine.emergencyExit(context)
            } else {
                focus.clearFocus()
                exiting = true
            }
        }
    }
    BrightenWhileRinging(settings.brighten && session.phase == Phase.RINGING, session.ringingSince)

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
                                sun,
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
                        CoveringSky(sunProgress(session.phase, session.missionIndex, session.missions.size)) {
                            Overview(session, mission, sun, onOpen = { opened = true }, onExit = onExit)
                        }
                    }
                }
                Phase.SNOOZED -> Snoozed(session, sun, onExit, onClose)
                Phase.CHECK_WAIT -> CheckWait(session, sun, onClose)
                Phase.CHECK_ASK -> CheckAsk(session, sun)
            }
        }
        // Not a dialog: its own window would let the volume keys through to the ringing sound.
        if (panel) {
            CoveringSky(sunProgress(session.phase, session.missionIndex, session.missions.size)) {
                EmergencyPanel(session.alarm.evil, onBack = { exiting = false })
            }
        }
    }
}

/** An opaque sky over what stays composed below; unlike a Surface it has to stop the touches itself. */
@Composable
private fun CoveringSky(progress: Float, content: @Composable () -> Unit) {
    SunriseBackground(progress, Modifier.pointerInput(Unit) {}) { content() }
}

/** What there is to read in the middle (scrolls if it has to), what there is to press at the bottom. */
@Composable
internal fun RingLayout(actions: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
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
internal fun sunBandModifier(big: Boolean = false): Modifier {
    // Short phones give the room to the text and the buttons.
    val short = LocalConfiguration.current.screenHeightDp < 700
    val height = if (short) 80.dp else 132.dp
    return Modifier.fillMaxWidth().height(if (big) height * 1.3f else height)
}

@Composable
private fun Overview(
    session: RingSession,
    mission: MissionConfig?,
    sun: State<Float>,
    onOpen: () -> Unit,
    onExit: (() -> Unit)?,
) {
    val context = LocalContext.current
    val short = LocalConfiguration.current.screenHeightDp < 700
    RingLayout(
        actions = {
            if (mission == null) {
                HoldButton(
                    text = localText("بیدارم؛ ۲ ثانیه نگه دار تا قطع بشه", "Hold for 2 seconds to stop"),
                    spokenText = localText("بیدارم؛ بزن تا بعد از ۲ ثانیه قطع بشه", "Tap to stop in 2 seconds"),
                    seconds = 2,
                    prominent = true,
                    onDone = { Engine.missionDone(context) },
                )
            } else {
                MainButton(localText("پاشدم، بزن بریم", "Start mission"), onOpen)
            }
            if (session.canSnooze) {
                val snooze = session.alarm.snooze
                val minutes = Fa.num(snooze.minutesFor(session.snoozesUsed))
                val left = Fa.num(snooze.maxCount - session.snoozesUsed)
                SecondaryButton(
                    localText("$minutes دقیقه چرت · $left بار مونده", "$minutes min snooze · $left left"),
                    { Engine.snooze(context) },
                    Modifier.fillMaxWidth(),
                )
            }
            if (onExit != null) ExitButton(session.test, onExit)
        },
    ) {
        SunBand(sun, sunBandModifier())
        LiveClock(if (short) 72.sp else 96.sp)
        DateText()
        Spacer(Modifier.height(16.dp))
        AlarmMessage(session.alarm)
        if (mission != null) {
            Spacer(Modifier.height(20.dp))
            MissionCard(session, mission)
        }
        if (session.alarm.evil) {
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Text(
                    localText("حالت بدجنس: چرت نداریم", "Strict mode: no snooze"),
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AlarmMessage(alarm: Alarm) {
    val title = alarm.message.ifBlank { com.devakhi.app.core.Presets.displayLabel(alarm) }.ifBlank { localText("د وخی!", "De Vakhi!") }
    Text(
        title,
        style = if (title.length <= 24) {
            MaterialTheme.typography.displaySmall
        } else {
            MaterialTheme.typography.headlineMedium
        },
        textAlign = TextAlign.Center,
    )
    if (alarm.message.isNotBlank() && alarm.label.isNotBlank() && alarm.label != title) Detail(alarm.label)
}

@Composable
private fun MissionCard(session: RingSession, mission: MissionConfig) {
    GlassCard(highlight = true) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(52.dp).background(Dv.sun, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(mission.type.iconRes()),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = Dv.colors.onSun,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    missionNumber(session),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(mission.type.title(), style = MaterialTheme.typography.titleLarge)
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
    localText("مأموریت ${Fa.num(session.missionIndex + 1)} از ${Fa.num(session.missions.size)}", "Mission ${Fa.num(session.missionIndex + 1)} of ${Fa.num(session.missions.size)}")

@Composable
private fun MissionView(
    session: RingSession,
    mission: MissionConfig,
    sun: State<Float>,
    hidden: Boolean,
    onBack: () -> Unit,
    onExit: (() -> Unit)?,
) {
    val context = LocalContext.current
    val seed = session.seed
    val index = session.missionIndex
    val isHidden by rememberUpdatedState(hidden)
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
            // A mission left with "back" keeps reading its sensors; it must not mute the vibration.
            onMotion = { if (!isHidden) Engine.motionSensing() },
        )
    }
    BackHandler(enabled = !hidden, onBack = onBack)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, localText("برگشت", "Back")) }
            Column(Modifier.weight(1f)) {
                LiveClock(24.sp)
                Text(
                    missionNumber(session),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Missions follow one another without the overview, so the climb has to show here too.
            SunBand(sun, Modifier.padding(horizontal = 8.dp).size(width = 64.dp, height = 44.dp))
            if (onExit != null) ExitButton(session.test, onExit)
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
            if (test) localText("پایان آزمایش", "End test") else localText("خروج اضطراری", "Emergency exit"),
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
    RingLayout(
        actions = {
            HoldButton(
                text = localText("${Fa.num(seconds)} ثانیه نگه دار", "Hold for ${Fa.num(seconds)} seconds"),
                spokenText = localText("شروع شمارش ${Fa.num(seconds)} ثانیه‌ای", "Start ${Fa.num(seconds)} second countdown"),
                seconds = seconds,
                prominent = false,
                onDone = { Engine.emergencyExit(context) },
            )
            MainButton(localText("پشیمون شدم، برگردیم", "Go back"), onBack)
        },
    ) {
        Text(localText("خروج اضطراری", "Emergency exit"), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        GlassCard {
            Detail(localText("فقط برای وقتی که واقعاً نمی‌تونی مأموریت رو انجام بدی. اگه وسطش ول کنی، از اول شمرده می‌شه.", "Use only when you cannot complete a mission. Releasing resets the countdown."))
            Detail(localText("توی سابقه‌ات هم «خروج اضطراری» ثبت می‌شه.", "This will be recorded as an emergency exit."))
        }
    }
}

@Composable
private fun Snoozed(session: RingSession, sun: State<Float>, onExit: (() -> Unit)?, onClose: () -> Unit) {
    val context = LocalContext.current
    RingLayout(
        actions = {
            MainButton(localText("بیدارم، تمومش کنیم", "I am awake")) { Engine.endSnooze(context) }
            CloseButton(onClose)
            if (onExit != null) ExitButton(session.test, onExit)
        },
    ) {
        SunBand(sun, sunBandModifier())
        Spacer(Modifier.height(12.dp))
        Text(localText("یه چرت کوچولو", "Snooze"), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Countdown(session.nextAt, Modifier.align(Alignment.CenterHorizontally))
            Detail(localText("ساعت ${clockText(session.nextAt)} دوباره صدات می‌کنم", "Alarm at ${clockText(session.nextAt)}"))
        }
    }
}

@Composable
private fun CheckWait(session: RingSession, sun: State<Float>, onClose: () -> Unit) {
    RingLayout(actions = { CloseButton(onClose) }) {
        SunBand(sun, sunBandModifier(big = true))
        Spacer(Modifier.height(12.dp))
        Text(localText("آفرین!", "Well done!"), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        GlassCard {
            Detail(localText("ساعت ${clockText(session.nextAt)} یه سر می‌زنم ببینم هنوز بیداری یا نه. دوباره نخوابی‌ها!", "Wake check at ${clockText(session.nextAt)}. Stay awake!"))
        }
    }
}

@Composable
private fun CheckAsk(session: RingSession, sun: State<Float>) {
    val context = LocalContext.current
    RingLayout(
        actions = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(Dv.sun)
                    .clickable(role = Role.Button) { Engine.confirmAwake(context) }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    localText("آره، بیدارم", "Yes, I am awake"),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Dv.colors.onSun,
                    textAlign = TextAlign.Center,
                )
            }
        },
    ) {
        SunBand(sun, sunBandModifier())
        Spacer(Modifier.height(12.dp))
        Text(localText("هنوز بیداری؟", "Still awake?"), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Countdown(session.nextAt)
        Detail(localText("اگه تا اون موقع جواب ندی، زنگ دوباره می‌خوره", "Respond in time or the alarm rings again"))
    }
}

@Composable
private fun MainButton(text: String, onClick: () -> Unit) {
    PrimaryButton(text, onClick, Modifier.fillMaxWidth().heightIn(min = 64.dp))
}

@Composable
private fun CloseButton(onClose: () -> Unit) {
    SecondaryButton(localText("بستن صفحه", "Close screen"), onClose, Modifier.fillMaxWidth())
}

@Composable
private fun DateText() {
    val now by rememberNow()
    Detail(Fa.date(now))
}

@Composable
internal fun Detail(text: String) = Text(
    text,
    modifier = Modifier.fillMaxWidth(),
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

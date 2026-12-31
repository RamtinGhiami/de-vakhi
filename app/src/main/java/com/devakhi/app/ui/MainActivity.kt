package com.devakhi.app.ui

import android.os.Bundle
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import com.devakhi.app.BuildConfig
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.ring.RingActivity
import com.devakhi.app.ui.design.AppSystemBars
import com.devakhi.app.ui.design.SunriseBackground

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        setContent {
            val state by Store.state.collectAsStateWithLifecycle()
            DeVakhiTheme(state.settings.theme, state.settings.lightHour, state.settings.darkHour, state.settings.english) {
                AppSystemBars()
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    androidx.compose.runtime.key(state.settings.english) { MainContent(state) }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Engine.sync(this)
    }
}

private enum class MainTab(private val fa: String, val icon: ImageVector) {
    ALARMS("زنگ‌ها", Icons.Default.Notifications),
    STATS("آمار و چالش", Icons.Default.DateRange),
    RANK("رتبه", Icons.Default.Star),
    SETTINGS("تنظیمات", Icons.Default.Settings);

    val title get() = com.devakhi.app.core.localText(fa, when (this) {
        ALARMS -> "Alarms"
        STATS -> "Progress"
        RANK -> "Rank"
        SETTINGS -> "Settings"
    })
}

@Composable
private fun MainContent(state: AppState) {
    val context = LocalContext.current
    val phase = state.session?.phase
    val weatherScope = rememberCoroutineScope()
    LifecycleResumeEffect(state.settings.weather) {
        weatherScope.launch { refreshWeather() }
        onPauseOrDispose { }
    }
    LifecycleResumeEffect(phase) {
        if (phase == Phase.RINGING || phase == Phase.CHECK_ASK) {
            context.startActivity(RingActivity.intent(context))
        }
        onPauseOrDispose { }
    }

    if (!state.settings.onboarded) {
        OnboardingScreen(
            onDone = { Store.update { it.copy(settings = it.settings.copy(onboarded = true)) } },
        )
        return
    }

    val scope = rememberCoroutineScope()
    val messages = remember { Messages(SnackbarHostState(), scope) }
    var tab by rememberSaveable { mutableStateOf(MainTab.ALARMS) }
    var health by rememberSaveable { mutableStateOf(false) }
    // The alarm as it was when the editor opened, as JSON; null while the editor is closed.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val edited = remember(editing) { editing?.let(::decodeAlarm) }
    val tabStates = rememberSaveableStateHolder()

    CompositionLocalProvider(LocalMessages provides messages) {
        // Which page is open: the tabs, the health screen, or the edited alarm itself.
        val page = editing ?: if (health) HEALTH else TABS
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (targetState == TABS) {
                    fadeIn(tween(250)) togetherWith slideOutVertically(tween(300)) { it / 6 } + fadeOut(tween(200))
                } else {
                    slideInVertically(tween(350)) { it / 6 } + fadeIn(tween(300)) togetherWith fadeOut(tween(200))
                }
            },
            label = "page",
        ) { shown ->
            when (shown) {
                TABS -> {
                    BackHandler(enabled = tab != MainTab.ALARMS) { tab = MainTab.ALARMS }
                    MainTabs(tab, onTab = { tab = it }) { visible ->
                        tabStates.SaveableStateProvider(visible.name) {
                            when (visible) {
                                MainTab.ALARMS -> HomeScreen(
                                    state = state,
                                    now = rememberNow(state.alarms),
                                    onEdit = { editing = encodeAlarm(it) },
                                    onAdd = { editing = encodeAlarm(Alarm(hour = 7, minute = 0)) },
                                    onOpenHealth = { health = true },
                                )
                                MainTab.STATS -> StatsScreen()
                                MainTab.RANK -> RankScreen(state)
                                MainTab.SETTINGS -> SettingsScreen(onOpenHealth = { health = true })
                            }
                        }
                    }
                }
                HEALTH -> {
                    BackHandler { health = false }
                    HealthScreen(onBack = { health = false })
                }
                else -> remember(shown) { decodeAlarm(shown) }?.let {
                    EditorScreen(initial = it, onClose = { editing = null })
                }
            }
        }
    }
}

private const val TABS = "tabs"
private const val HEALTH = "health"

@Composable
private fun MainTabs(selected: MainTab, onTab: (MainTab) -> Unit, content: @Composable (MainTab) -> Unit) {
    // Stats and settings draw their own weather with a different dawn gradient.
    SunriseBackground(progress = 0f, showWeather = selected == MainTab.ALARMS || selected == MainTab.RANK) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = { FloatingBar(selected, onTab) },
        ) { inner ->
            AnimatedContent(
                targetState = selected,
                modifier = Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner),
                transitionSpec = {
                    // Right to left: the next tab lies to the left.
                    val side = if (targetState.ordinal > initialState.ordinal) -1 else 1
                    slideInHorizontally(tween(320)) { side * it / 3 } + fadeIn(tween(280)) togetherWith
                        slideOutHorizontally(tween(320)) { -side * it / 3 } + fadeOut(tween(160))
                },
                label = "tab",
            ) { content(it) }
        }
    }
}

/** A rounded bar that floats above the bottom edge. */
@Composable
private fun FloatingBar(selected: MainTab, onTab: (MainTab) -> Unit) {
    Surface(
        modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
    ) {
        NavigationBar(containerColor = Color.Transparent, windowInsets = WindowInsets(0)) {
            MainTab.entries.filter { it != MainTab.RANK || BuildConfig.SERVER.isNotEmpty() }.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onTab(tab) },
                    icon = { Icon(tab.icon, contentDescription = null) },
                    label = { Text(tab.title) },
                )
            }
        }
    }
}

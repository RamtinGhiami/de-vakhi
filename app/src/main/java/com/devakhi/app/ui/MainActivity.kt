package com.devakhi.app.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.AppState
import com.devakhi.app.core.Phase
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.ring.RingActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        setContent {
            val state by Store.state.collectAsStateWithLifecycle()
            DeVakhiTheme(state.settings.theme) {
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                // The app's theme may differ from the phone's, and the bar icons have to follow the app.
                LaunchedEffect(dark) {
                    val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(bars, bars)
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MainContent(state)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Engine.sync(this)
    }
}

private enum class MainTab(val title: String, val icon: ImageVector) {
    ALARMS("زنگ‌ها", Icons.Default.Notifications),
    STATS("آمار", Icons.Default.DateRange),
    SETTINGS("تنظیمات", Icons.Default.Settings),
}

@Composable
private fun MainContent(state: AppState) {
    val context = LocalContext.current
    val phase = state.session?.phase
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
        when {
            edited != null -> EditorScreen(initial = edited, onClose = { editing = null })
            health -> {
                BackHandler { health = false }
                HealthScreen(onBack = { health = false })
            }
            else -> {
                BackHandler(enabled = tab != MainTab.ALARMS) { tab = MainTab.ALARMS }
                MainTabs(tab, onTab = { tab = it }) {
                    tabStates.SaveableStateProvider(tab.name) {
                        when (tab) {
                            MainTab.ALARMS -> HomeScreen(
                                state = state,
                                now = rememberNow(state.alarms),
                                onEdit = { editing = encodeAlarm(it) },
                                onAdd = { editing = encodeAlarm(Alarm(hour = 7, minute = 0)) },
                                onOpenHealth = { health = true },
                            )
                            MainTab.STATS -> StatsScreen()
                            MainTab.SETTINGS -> SettingsScreen(onOpenHealth = { health = true })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabs(selected: MainTab, onTab: (MainTab) -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selected,
                        onClick = { onTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.title) },
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner)) { content() }
    }
}

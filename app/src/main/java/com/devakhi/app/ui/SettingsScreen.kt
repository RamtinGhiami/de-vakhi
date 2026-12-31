package com.devakhi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.BuildConfig
import com.devakhi.app.core.Fa
import com.devakhi.app.core.SessionLogic
import com.devakhi.app.core.Settings
import com.devakhi.app.core.Store
import com.devakhi.app.core.ThemeMode

private val AUTO_STOP = listOf(15, 30, 60, 120)

@Composable
fun SettingsScreen(onOpenHealth: () -> Unit) {
    val state by Store.state.collectAsStateWithLifecycle()
    val settings = state.settings
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("تنظیمات", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        HealthLink(onOpenHealth)
        SupportCard {
            Text("ظاهر برنامه", style = MaterialTheme.typography.titleMedium)
            Choices(ThemeMode.entries, settings.theme, ::themeName) { theme -> changeSettings { it.copy(theme = theme) } }
        }
        SupportCard {
            Text("قطع خودکار زنگ", style = MaterialTheme.typography.titleMedium)
            SupportNote(
                "اگه کسی جواب نده، زنگ بعد از این مدت خودش قطع می‌شه و توی سابقه «از دست رفت» ثبت می‌شه.",
            )
            Choices(AUTO_STOP, settings.autoStopMinutes, { Fa.duration(it * SessionLogic.MINUTE) }) { minutes ->
                changeSettings { it.copy(autoStopMinutes = minutes) }
            }
        }
        SupportCard {
            Text("د وخی", style = MaterialTheme.typography.titleMedium)
            SupportNote("«د وخی» به اصفهانی یعنی پاشو دیگه!")
            SupportNote("زنگ‌ها و سابقه‌ات فقط روی همین گوشی می‌مونه. برنامه اصلاً اجازهٔ اینترنت نداره.")
            SupportNote("نسخهٔ ${Fa.digits(BuildConfig.VERSION_NAME)}")
        }
    }
}

private fun changeSettings(change: (Settings) -> Settings) {
    Store.update { it.copy(settings = change(it.settings)) }
}

private fun themeName(theme: ThemeMode): String = when (theme) {
    ThemeMode.DARK -> "شب"
    ThemeMode.LIGHT -> "روز"
    ThemeMode.SYSTEM -> "هرچی گوشی بگه"
}

@Composable
private fun HealthLink(onClick: () -> Unit) {
    val problems = rememberOnResume { Health.problems(it).size }.value
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (problems == 0) {
                Icon(Icons.Filled.CheckCircle, null, tint = colors.tertiary)
            } else {
                Icon(Icons.Filled.Warning, null, tint = colors.error)
            }
            Column(Modifier.weight(1f)) {
                Text("سلامت زنگ", style = MaterialTheme.typography.titleMedium)
                SupportNote(
                    if (problems == 0) "همه‌چیز روبه‌راهه" else "${Fa.num(problems)} مورد مونده که ممکنه نذاره زنگ بخوره",
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun <T> Choices(options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = option == selected, role = Role.RadioButton) { onSelect(option) },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Text(name(option), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

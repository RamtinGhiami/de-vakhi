package com.devakhi.app.ui

import com.devakhi.app.core.localText

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.Store
import com.devakhi.app.engine.Engine
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SectionCard
import com.devakhi.app.ui.design.SunriseBackground

@Composable
fun HealthScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val guides = remember { Health.guides(context) }
    SunriseBackground(0.2f) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, localText("برگشت", "Back")) }
                Text(
                    localText("سلامت زنگ", "Alarm health"),
                    Modifier.padding(start = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HealthItems()
                if (guides.isNotEmpty()) {
                    SupportHeading(localText("مخصوص گوشی تو", "Device-specific settings"))
                    SupportNote(localText("این‌ها رو خودم نمی‌تونم چک کنم؛ یه بار دستی تنظیمشون کن.", "Check these manually in system settings."))
                    guides.forEach { guide ->
                        SectionCard(guide.title, summary = guide.steps) {
                            SecondaryButton(localText("باز کردن تنظیمات", "Open settings"), { Health.open(context, guide.screens) })
                        }
                    }
                }
                SupportHeading(localText("آزمایش", "Test"))
                SupportNote(localText("دکمه رو بزن، گوشی رو قفل کن و ببین زنگ روی صفحهٔ قفل میاد یا نه.", "Lock your phone and check if the alarm appears."))
                TestRingButton()
                GlassCard(active = false) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.secondary)
                        SupportNote(
                            localText("راستش رو بخوای: اگه گوشی خاموش باشه یا از تنظیمات «توقف اجباری» رو بزنی، ", "If you turn off your device or force stop the app, ") +
                                localText("زنگ نمی‌خوره. هیچ برنامه‌ای نمی‌تونه جلوی این دو تا رو بگیره.", "alarms will not ring."),
                        )
                    }
                }
            }
        }
    }
}

/** The checkable items with their state and a button for each one that is not in order yet. */
@Composable
internal fun HealthItems() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val items = rememberOnResume { Health.items(it) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        items.refresh()
        // After repeated refusals Android stops showing the dialog; then only the settings are left.
        val blocked = items.value.firstOrNull { it.permission != null } ?: return@rememberLauncherForActivityResult
        val canAskAgain = activity?.shouldShowRequestPermissionRationale(blocked.permission.orEmpty()) == true
        if (!granted && !canAskAgain) Health.open(context, listOfNotNull(blocked.action))
    }
    items.value.forEach { item ->
        GlassCard(
            active = !item.fixed,
            highlight = !item.fixed && item.critical,
            contentPadding = PaddingValues(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (item.fixed) {
                    Icon(Icons.Filled.CheckCircle, localText("درسته", "Ready"), tint = MaterialTheme.colorScheme.tertiary)
                } else {
                    val color = if (item.critical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                    Icon(Icons.Filled.Warning, if (item.critical) localText("لازمه", "Required") else localText("بهتره باشه", "Recommended"), tint = color)
                }
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    if (!item.fixed) SupportNote(item.why)
                }
            }
            if (!item.fixed) {
                SecondaryButton(
                    localText("درستش کن", "Fix"),
                    {
                        if (item.permission != null) {
                            launcher.launch(item.permission)
                        } else {
                            Health.open(context, listOfNotNull(item.action))
                        }
                    },
                    Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Rings a real alarm with one easy problem, through the same path as every other alarm. */
@Composable
internal fun TestRingButton() {
    val context = LocalContext.current
    val state by Store.state.collectAsStateWithLifecycle()
    val waiting = state.pendingTest != null
    PrimaryButton(
        when {
            waiting -> localText("گوشی رو قفل کن، الان زنگ می‌زنم", "Lock your phone now")
            state.session != null -> localText("الان یه زنگ دیگه در جریانه", "Another alarm is active")
            else -> localText("آزمایش: ۱۰ ثانیه دیگه زنگ بزن", "Test in 10 seconds")
        },
        {
            Engine.test(
                context,
                Alarm(hour = 0, minute = 0, label = localText("آزمایش", "Test"), missions = listOf(MissionConfig(MissionType.MATH, 1, 1))),
            )
        },
        Modifier.fillMaxWidth(),
        enabled = !waiting && state.session == null,
    )
}

/** A value the system owns; read again when the user comes back from the settings. */
internal class OnResumeValue<T>(private val read: () -> T) {
    var value by mutableStateOf(read())
        private set

    fun refresh() {
        value = read()
    }
}

@Composable
internal fun <T> rememberOnResume(read: (Context) -> T): OnResumeValue<T> {
    val context = LocalContext.current
    val holder = remember { OnResumeValue { read(context) } }
    LifecycleResumeEffect(holder) {
        holder.refresh()
        onPauseOrDispose { }
    }
    return holder
}

@Composable
internal fun SupportHeading(text: String) = Text(
    text,
    Modifier.padding(top = 12.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
internal fun SupportNote(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

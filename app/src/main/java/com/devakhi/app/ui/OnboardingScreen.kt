package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.ui.draw.clip

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionType
import com.devakhi.app.missions.iconRes
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.PrimaryButton
import com.devakhi.app.ui.design.SettingRow
import com.devakhi.app.ui.design.SunriseBackground

private const val PAGES = 4

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val last = page == PAGES - 1
    BackHandler(enabled = page > 0) { page-- }
    // The sun comes up as the pages go by.
    SunriseBackground(page / (PAGES - 1f)) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SupportNote(localText("${Fa.num(page + 1)} از ${Fa.num(PAGES)}", "${Fa.num(page + 1)} of ${Fa.num(PAGES)}"))
                TextButton(onClick = { com.devakhi.app.core.Store.update { it.copy(settings = it.settings.copy(english = !it.settings.english)) } }) { Text(localText("English", "فارسی")) }
                if (!last) TextButton(onDone, Modifier.heightIn(min = 48.dp)) { Text(localText("رد شدن", "Skip")) }
            }
            // Every page starts at its top.
            key(page) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (page) {
                        0 -> Welcome()
                        1 -> Walkthrough()
                        2 -> Permissions()
                        else -> TryIt()
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                if (last) localText("مشاهدهٔ زنگ‌ها", "View alarms") else localText("بعدی", "Next"),
                { if (last) onDone() else page++ },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Welcome() {
    androidx.compose.foundation.Image(
        painterResource(com.devakhi.app.R.drawable.brand),
        contentDescription = null,
        modifier = Modifier.height(96.dp).clip(MaterialTheme.shapes.large),
    )
    Text(
        localText("د وخی!", "De Vakhi!"),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.displayMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    Text(localText("با د وخی به زندگیت دیسیپلین بده", "Start your day with discipline"), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(12.dp))
    Point(rememberVectorPainter(Icons.Filled.Notifications), localText("زنگ زمان‌بندی‌شده", "Scheduled alarms"), localText("قابل استفاده در حالت قفل صفحه", "Works with your screen locked"))
    Point(
        painterResource(MissionType.MATH.iconRes()),
        localText("پایان زنگ با انجام مأموریت", "Complete a mission to dismiss"),
        localText("از حل مسئله تا راه رفتن و ثبت تصویر", "From math to walking or matching a photo"),
    )
    Point(rememberVectorPainter(Icons.Filled.CheckCircle), localText("بررسی دوبارهٔ بیداری", "Wake check"), localText("در صورت فعال‌سازی، چند دقیقه بعد بیداری را تأیید می‌کنید.", "Optionally confirm you are still awake a few minutes later."))
}

@Composable
private fun Point(icon: Painter, title: String, detail: String) {
    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        SettingRow(title = title, summary = detail, icon = icon)
    }
}

@Composable
private fun Walkthrough() {
    var step by rememberSaveable { mutableIntStateOf(0) }
    PageTitle(localText("ساخت اولین زنگ", "Your first alarm"))
    SupportNote(localText("گزینه‌های روشن را به ترتیب بزنید. این تمرین زنگ واقعی نمی‌سازد.", "Tap the highlighted controls in order. This demo does not set an alarm."))
    val steps = listOf(
        localText("+ زنگ جدید", "+ New alarm") to localText("در صفحهٔ زنگ‌ها روی + بزنید.", "Tap + on the alarms screen."),
        localText("انتخاب ساعت و روزها", "Time and days") to localText("ساعت و روزهای تکرار را مشخص کنید.", "Choose a time and repeat days."),
        localText("مأموریت‌ها", "Missions") to localText("مأموریت را انتخاب کنید و پیش از ذخیره آن را امتحان کنید.", "Choose a mission and try it before saving."),
        localText("ذخیره", "Save") to localText("پس از ذخیره، زمان باقی‌مانده را بررسی کنید.", "Check the countdown after saving."),
    )
    steps.forEachIndexed { index, (title, hint) ->
        if (index == step) {
            PrimaryButton(title, { step++ }, Modifier.fillMaxWidth())
            SupportNote(hint)
        } else {
            com.devakhi.app.ui.design.SecondaryButton(
                if (index < step) "✓ $title" else title, { step = index }, Modifier.fillMaxWidth(), enabled = index < step,
            )
        }
    }
    if (step == steps.size) SupportNote(localText("تمرین کامل شد. برای ادامه، بعدی را بزنید.", "Demo complete. Tap Next to continue."))
}

@Composable
private fun Permissions() {
    PageTitle(localText("مجوزهای دستگاه", "Device permissions"))
    SupportNote(localText("این موارد در بخش «سلامت زنگ» نیز در دسترس هستند.", "You can review these later in Alarm health."))
    PrivacyButton()
    HealthItems()
}

@Composable
private fun TryIt() {
    PageTitle(localText("آزمایش زنگ", "Test alarm"))
    SupportNote(localText("با د وخی خودتو فیت کن", "Get fit with De Vakhi"))
    SupportNote(localText("دکمه را بزنید و صفحه را قفل کنید. پس از ۱۰ ثانیه، زنگ را با حل یک مسئلهٔ ساده قطع کنید.", "Tap and lock your screen. In 10 seconds, solve a simple puzzle to stop the alarm."))
    TestRingButton()
    SupportNote(localText("زنگ‌های پیشنهادی در ابتدا غیرفعال هستند.", "Suggested alarms are off by default."))
}

@Composable
private fun PageTitle(text: String) =
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

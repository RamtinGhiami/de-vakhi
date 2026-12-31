package com.devakhi.app.ui

import com.devakhi.app.core.localText

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.BuildConfig
import com.devakhi.app.core.Backup
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Notices
import com.devakhi.app.core.SessionLogic
import com.devakhi.app.core.Settings
import com.devakhi.app.core.Store
import com.devakhi.app.core.ThemeMode
import com.devakhi.app.engine.Engine
import com.devakhi.app.ui.design.ChoiceChips
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SectionCard
import com.devakhi.app.ui.design.SettingRow
import com.devakhi.app.ui.design.SunriseBackground
import com.devakhi.app.ui.design.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

private val AUTO_STOP = listOf(0, 15, 30, 60, 120)
private val SLEEP_HOURS = listOf(6, 7, 8, 9, 10)
private val UPCOMING = listOf(0, 30, 60, 120)

/** Days after today without any alarm. */
private val PAUSES get() = listOf(1 to localText("تا آخر فردا", "Through tomorrow"), 3 to localText("۳ روز", "3 days"), 7 to localText("یک هفته", "1 week"), 14 to localText("دو هفته", "2 weeks"), 30 to localText("یک ماه", "1 month"))

@Composable
fun SettingsScreen(onOpenHealth: () -> Unit) {
    val state by Store.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val context = LocalContext.current
    fun change(how: (Settings) -> Settings) {
        Engine.settings(context, how)
    }
    SunriseBackground(0.3f) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(localText("تنظیمات", "Settings"), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            ChoiceChips(listOf(false to "فارسی", true to "English"), settings.english, { value -> change { it.copy(english = value) } })
            HealthLink(onOpenHealth)
            PauseSection(settings.pauseUntil)

            SectionCard(localText("زنگ", "Alarm")) {
                Text(localText("قطع خودکار", "Auto stop"), style = MaterialTheme.typography.titleMedium)
                SupportNote(
                    localText("با انتخاب «هیچ‌وقت»، زنگ تا پایان مأموریت‌ها ادامه دارد (حداکثر ۱۲ ساعت). ", "Never keeps ringing until missions are complete (up to 12 hours). ") +
                        localText("قطع خودکار با وضعیت «از دست رفت» ثبت می‌شود.", "Auto stops count as missed."),
                )
                ChoiceChips(
                    AUTO_STOP.map { it to if (it == 0) localText("هیچ‌وقت", "Never") else Fa.duration(it * SessionLogic.MINUTE) },
                    settings.autoStopMinutes,
                    { minutes -> change { it.copy(autoStopMinutes = minutes) } },
                )
                SwitchRow(
                    title = localText("خروج اضطراری", "Emergency exit"),
                    summary = localText("خروج بدون انجام مأموریت در سابقه ثبت می‌شود و ", "Leaving without completing a mission is recorded ") +
                        localText("روند بیداری‌های متوالی را قطع می‌کند.", "and ends your streak."),
                    checked = settings.emergencyExit,
                    onCheckedChange = { on -> change { it.copy(emergencyExit = on) } },
                )
                SwitchRow(
                    title = localText("افزایش تدریجی روشنایی", "Gradual brightness"),
                    summary = localText("هنگام زنگ، نور صفحه به‌تدریج افزایش می‌یابد.", "Increase brightness while ringing."),
                    checked = settings.brighten,
                    onCheckedChange = { on -> change { it.copy(brighten = on) } },
                )
                SwitchRow(
                    title = localText("جملهٔ صبحگاهی", "Morning quote"),
                    summary = localText("نمایش یک جمله پس از بیداری", "Show a quote after waking up"),
                    checked = settings.quotes,
                    onCheckedChange = { on -> change { it.copy(quotes = on) } },
                )
            }

            SectionCard(localText("یادآورها", "Reminders")) {
                SwitchRow(
                    title = localText("یادآور وقت خواب", "Bedtime reminder"),
                    summary = localText("${Fa.num(settings.sleepHours)} ساعت خواب و ${Fa.num(Notices.FALL_ASLEEP_MINUTES)} ", "${Fa.num(settings.sleepHours)} hours of sleep plus ${Fa.num(Notices.FALL_ASLEEP_MINUTES)} ") +
                        localText("دقیقه برای خواب رفتن، قبل از زنگ بعدی.", "minutes to fall asleep before your next alarm."),
                    checked = settings.bedtimeReminder,
                    onCheckedChange = { on -> change { it.copy(bedtimeReminder = on) } },
                )
                if (settings.bedtimeReminder) {
                    Text(localText("مدت خواب", "Sleep duration"), style = MaterialTheme.typography.titleMedium)
                    ChoiceChips(
                        SLEEP_HOURS.map { it to localText("${Fa.num(it)} ساعت", "${Fa.num(it)} h") },
                        settings.sleepHours,
                        { hours -> change { it.copy(sleepHours = hours) } },
                    )
                }
                Text(localText("اعلان پیش از زنگ", "Upcoming alarm reminder"), style = MaterialTheme.typography.titleMedium)
                ChoiceChips(
                    UPCOMING.map { it to if (it == 0) localText("خاموش", "Off") else Fa.duration(it * SessionLogic.MINUTE) },
                    settings.upcomingMinutes,
                    { minutes -> change { it.copy(upcomingMinutes = minutes) } },
                )
            }

            SectionCard(localText("ظاهر برنامه", "Appearance")) {
                ChoiceChips(
                    ThemeMode.entries.map { it to themeName(it) },
                    settings.theme,
                    { theme -> change { it.copy(theme = theme) } },
                )
                if (settings.theme == ThemeMode.SCHEDULE) {
                    com.devakhi.app.ui.design.SunSlider(localText("آغاز روز", "Day starts"), Fa.time(settings.lightHour, 0), settings.lightHour, 0..23) { h ->
                        if (h != settings.darkHour) change { it.copy(lightHour = h) }
                    }
                    com.devakhi.app.ui.design.SunSlider(localText("آغاز شب", "Night starts"), Fa.time(settings.darkHour, 0), settings.darkHour, 0..23) { h ->
                        if (h != settings.lightHour) change { it.copy(darkHour = h) }
                    }
                }
                SwitchRow(
                    title = localText("هدف روزانه و جشن رکورد", "Daily goal and record celebration"),
                    checked = settings.motivation,
                    onCheckedChange = { on -> change { it.copy(motivation = on) } },
                )
                SwitchRow(
                    title = localText("حرکت پس‌زمینه", "Animated sky"),
                    summary = localText("هنگام استفاده از هواشناسی، حرکت ابرها و بارش را نمایش می‌دهد.", "Show moving clouds and precipitation when weather is on."),
                    checked = settings.animatedSky,
                    onCheckedChange = { on -> change { it.copy(animatedSky = on) } },
                )
            }

            WeatherSection(settings, ::change)

            BackupSection()

            SectionCard(localText("راهنما", "Guide")) {
                SupportNote(localText("برای ساخت زنگ، در صفحهٔ زنگ‌ها روی + بزنید و ساعت را انتخاب کنید.", "Tap + on the alarms screen and choose a time."))
                SupportNote(localText("در بخش مأموریت‌ها، حرکت یا معما را انتخاب و قبل از ذخیره آزمایش کنید.", "Select a movement or puzzle in Missions and try it before saving."))
                SupportNote(localText("برای دعوت دوستان، در آمار و چالش، هدف هفته را انتخاب کنید.", "Choose a goal in Progress to invite friends."))
                SecondaryButton(localText("نمایش دوبارهٔ آموزش", "Replay introduction"), { change { it.copy(onboarded = false) } }, Modifier.fillMaxWidth())
            }
            SectionCard(localText("د وخی!", "De Vakhi!")) {
                SupportNote(localText("«د وخی!» به اصفهانی یعنی پاشو دیگه!", "De Vakhi means Get up! in the Isfahan dialect."))
                SupportNote(localText("داده‌ها روی دستگاه ذخیره می‌شوند. هواشناسی و رتبه‌بندی اختیاری‌اند. در بخش آمار می‌توانید کارت پیشرفت خود را به اشتراک بگذارید.", "Data stays on your device. Weather and leaderboard are optional. Share a progress card from Progress."))
                SupportNote(localText("نسخهٔ ${Fa.digits(BuildConfig.VERSION_NAME)}", "Version ${Fa.digits(BuildConfig.VERSION_NAME)}"))
            }
        }
        // The tabs' Scaffold has no snackbar host of its own.
        Box(Modifier.align(Alignment.BottomCenter)) { MessagesHost() }
    }
}

private fun themeName(theme: ThemeMode): String = when (theme) {
    ThemeMode.DARK -> localText("شب", "Night")
    ThemeMode.LIGHT -> localText("روز", "Day")
    ThemeMode.SYSTEM -> localText("مطابق دستگاه", "System")
    ThemeMode.SCHEDULE -> localText("زمان‌بندی", "Schedule")
}

@Composable
private fun HealthLink(onClick: () -> Unit) {
    val problems = rememberOnResume { Health.problems(it).size }.value
    GlassCard(highlight = problems > 0, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        SettingRow(
            title = localText("سلامت زنگ", "Alarm health"),
            summary = if (problems == 0) {
                localText("تنظیمات دستگاه مناسب است", "Your device is ready")
            } else {
                localText("${Fa.num(problems)} مورد نیاز به بررسی دارد", "Review ${Fa.num(problems)} settings")
            },
            icon = rememberVectorPainter(if (problems == 0) Icons.Filled.CheckCircle else Icons.Filled.Warning),
            onClick = onClick,
        )
    }
}

@Composable
private fun PauseSection(pauseUntil: Long) {
    val context = LocalContext.current
    val now = rememberNow(pauseUntil)
    var asked by remember { mutableStateOf<Int?>(null) }
    val paused = pauseUntil > now
    SectionCard(localText("توقف موقت", "Pause alarms")) {
        if (paused) {
            Text(
                localText("زنگ‌ها تا ${Fa.date(pauseUntil)}، ساعت ${clock(pauseUntil)} خاموشن", "Paused until ${Fa.date(pauseUntil)} at ${clock(pauseUntil)}"),
                style = MaterialTheme.typography.titleMedium,
            )
            SecondaryButton(localText("پایان توقف", "Resume"), { Engine.pause(context, 0) }, Modifier.fillMaxWidth())
        } else {
            SupportNote(localText("پس از پایان این مدت، زنگ‌ها خودکار فعال می‌شوند.", "Alarms resume automatically after the pause."))
        }
        ChoiceChips(PAUSES, -1, { asked = it })
    }
    asked?.let { days ->
        val zone = ZoneId.systemDefault()
        val until = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .plusDays(days + 1L).atStartOfDay(zone).toInstant().toEpochMilli()
        ConfirmDialog(
            title = localText("زنگ‌ها متوقف شوند؟", "Pause alarms?"),
            text = localText("تا شروع ${Fa.date(until)} زنگی پخش نمی‌شود.", "No alarms until ${Fa.date(until)}."),
            confirm = localText("توقف", "Pause"),
            dismiss = localText("نه", "No"),
            onConfirm = {
                asked = null
                Engine.pause(context, until)
            },
            onDismiss = { asked = null },
        )
    }
}

@Composable
private fun BackupSection() {
    val context = LocalContext.current.applicationContext
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    var chosen by remember { mutableStateOf<String?>(null) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { write(context, uri, Backup.export(Store.state.value)) }
                messages?.show(if (ok) localText("پشتیبان ذخیره شد", "Backup saved") else localText("ذخیره‌سازی ناموفق بود", "Save failed"))
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) { read(context, uri) }
                val state = Store.state.value
                when {
                    state.session != null -> messages?.show(localText("هنگام زنگ امکان بازیابی وجود ندارد", "Cannot restore while ringing"))
                    text == null || withContext(Dispatchers.Default) { Backup.restore(text, state) == null } -> messages?.show(localText("فایل پشتیبان نامعتبر یا بزرگ‌تر از ۸ مگابایت است", "Invalid backup or file larger than 8 MB"))
                    else -> chosen = text
                }
            }
        }
    }

    SectionCard(localText("پشتیبان", "Backup")) {
        SupportNote(localText("فایل شامل زنگ‌ها، تنظیمات و سابقه است. صداهای شخصی و عکس‌های مأموریت ذخیره نمی‌شوند.", "Includes alarms, settings and history. Personal audio and mission photos are excluded."))
        SecondaryButton(localText("ذخیره در فایل", "Save to file"), { save.launch("de-vakhi-backup.json") }, Modifier.fillMaxWidth())
        // Many file providers report JSON as text or as unknown bytes.
        SecondaryButton(
            localText("بازیابی از فایل", "Restore from file"),
            { open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
            Modifier.fillMaxWidth(),
        )
    }

    chosen?.let { text ->
        ConfirmDialog(
            title = localText("اطلاعات بازیابی شود؟", "Restore data?"),
            text = localText("زنگ‌ها، تنظیمات و سابقهٔ فعلی با محتوای فایل جایگزین می‌شوند.", "This replaces your alarms, settings and history."),
            confirm = localText("جایگزینی", "Replace"),
            dismiss = localText("نه", "No"),
            onConfirm = {
                chosen = null
                messages?.show(if (Engine.restore(context, text)) localText("بازیابی انجام شد", "Restored") else localText("بازیابی امکان‌پذیر نیست", "Restore failed"))
            },
            onDismiss = { chosen = null },
        )
    }
}

// "wt" truncates; without it an older, longer file would keep its tail.
private fun write(context: Context, uri: Uri, text: String): Boolean = runCatching {
    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(text.encodeToByteArray()) }
}.isSuccess

private fun read(context: Context, uri: Uri): String? = runCatching {
    checkNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
        val bytes = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(bytes.size() + n <= 8 * 1024 * 1024)
            bytes.write(buffer, 0, n)
        }
        bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
    }
}.getOrNull()

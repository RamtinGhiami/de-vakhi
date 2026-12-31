package com.devakhi.app.ui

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
private val PAUSES = listOf(1 to "تا آخر فردا", 3 to "۳ روز", 7 to "یه هفته", 14 to "دو هفته", 30 to "یه ماه")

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
            Text("تنظیمات", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            HealthLink(onOpenHealth)
            PauseSection(settings.pauseUntil)

            SectionCard("زنگ") {
                Text("قطع خودکار", style = MaterialTheme.typography.titleMedium)
                SupportNote(
                    "«هیچ‌وقت» یعنی تا مأموریت‌ها رو انجام ندی زنگ می‌خوره (حداکثر ۱۲ ساعت). " +
                        "اگه زمان بذاری، بعدش قطع می‌شه و توی سابقه «از دست رفت» ثبت می‌شه.",
                )
                ChoiceChips(
                    AUTO_STOP.map { it to if (it == 0) "هیچ‌وقت" else Fa.duration(it * SessionLogic.MINUTE) },
                    settings.autoStopMinutes,
                    { minutes -> change { it.copy(autoStopMinutes = minutes) } },
                )
                SwitchRow(
                    title = "خروج اضطراری",
                    summary = "راهی برای قطع زنگ بدون مأموریت. «خروج اضطراری» ثبت می‌شه و روزهای پشت سر همت رو " +
                        "صفر می‌کنه. حواست باشه: خودِ خواب‌آلودت هم می‌تونه ازش استفاده کنه.",
                    checked = settings.emergencyExit,
                    onCheckedChange = { on -> change { it.copy(emergencyExit = on) } },
                )
                SwitchRow(
                    title = "روشن شدن آروم صفحه",
                    summary = "موقع زنگ، نور صفحه کم‌کم زیاد می‌شه.",
                    checked = settings.brighten,
                    onCheckedChange = { on -> change { it.copy(brighten = on) } },
                )
                SwitchRow(
                    title = "جملهٔ صبحگاهی",
                    summary = "بعد از بیدار شدن، یه جمله برای شروع روز.",
                    checked = settings.quotes,
                    onCheckedChange = { on -> change { it.copy(quotes = on) } },
                )
            }

            SectionCard("یادآورها") {
                SwitchRow(
                    title = "یادآور وقت خواب",
                    summary = "${Fa.num(settings.sleepHours)} ساعت خواب و ${Fa.num(Notices.FALL_ASLEEP_MINUTES)} " +
                        "دقیقه برای خواب رفتن، قبل از زنگ بعدی.",
                    checked = settings.bedtimeReminder,
                    onCheckedChange = { on -> change { it.copy(bedtimeReminder = on) } },
                )
                if (settings.bedtimeReminder) {
                    Text("چند ساعت می‌خوای بخوابی؟", style = MaterialTheme.typography.titleMedium)
                    ChoiceChips(
                        SLEEP_HOURS.map { it to "${Fa.num(it)} ساعت" },
                        settings.sleepHours,
                        { hours -> change { it.copy(sleepHours = hours) } },
                    )
                }
                Text("خبر دادن قبل از زنگ", style = MaterialTheme.typography.titleMedium)
                ChoiceChips(
                    UPCOMING.map { it to if (it == 0) "خاموش" else Fa.duration(it * SessionLogic.MINUTE) },
                    settings.upcomingMinutes,
                    { minutes -> change { it.copy(upcomingMinutes = minutes) } },
                )
            }

            SectionCard("ظاهر برنامه") {
                ChoiceChips(
                    ThemeMode.entries.map { it to themeName(it) },
                    settings.theme,
                    { theme -> change { it.copy(theme = theme) } },
                )
            }

            WeatherSection(settings, ::change)

            BackupSection()

            SectionCard("د وخی!") {
                SupportNote("«د وخی!» به اصفهانی یعنی پاشو دیگه!")
                SupportNote("زنگ‌ها و سابقه‌ات فقط روی همین گوشی می‌مونه. اینترنت فقط برای «آسمون زنده» و رتبه‌بندی هفتگی استفاده می‌شه؛ تا وقتی خودت روشنشون نکنی هیچ‌چی فرستاده نمی‌شه.")
                SupportNote("نسخهٔ ${Fa.digits(BuildConfig.VERSION_NAME)}")
            }
        }
        // The tabs' Scaffold has no snackbar host of its own.
        Box(Modifier.align(Alignment.BottomCenter)) { MessagesHost() }
    }
}

private fun themeName(theme: ThemeMode): String = when (theme) {
    ThemeMode.DARK -> "شب"
    ThemeMode.LIGHT -> "روز"
    ThemeMode.SYSTEM -> "هرچی گوشی بگه"
}

@Composable
private fun HealthLink(onClick: () -> Unit) {
    val problems = rememberOnResume { Health.problems(it).size }.value
    GlassCard(highlight = problems > 0, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        SettingRow(
            title = "سلامت زنگ",
            summary = if (problems == 0) {
                "همه‌چیز روبه‌راهه"
            } else {
                "${Fa.num(problems)} مورد مونده که ممکنه نذاره زنگ بخوره"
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
    SectionCard("توقف موقت") {
        if (paused) {
            Text(
                "زنگ‌ها تا ${Fa.date(pauseUntil)}، ساعت ${clock(pauseUntil)} خاموشن",
                style = MaterialTheme.typography.titleMedium,
            )
            SecondaryButton("تموم شد، دوباره زنگ بزن", { Engine.pause(context, 0) }, Modifier.fillMaxWidth())
        } else {
            SupportNote("مسافرت یا تعطیلی؟ همهٔ زنگ‌ها رو یه‌جا ساکت کن؛ خودشون برمی‌گردن.")
        }
        ChoiceChips(PAUSES, -1, { asked = it })
    }
    asked?.let { days ->
        val zone = ZoneId.systemDefault()
        val until = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .plusDays(days + 1L).atStartOfDay(zone).toInstant().toEpochMilli()
        ConfirmDialog(
            title = "زنگ‌ها ساکت بشن؟",
            text = "تا شروع ${Fa.date(until)} هیچ زنگی نمی‌خوره.",
            confirm = "ساکت کن",
            dismiss = "نه",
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
                messages?.show(if (ok) "پشتیبان ذخیره شد" else "نشد که ذخیره‌اش کنم")
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) { read(context, uri) }
                val state = Store.state.value
                when {
                    state.session != null -> messages?.show("وسط زنگ نمی‌شه برگردوند")
                    text == null || Backup.restore(text, state) == null -> messages?.show("این فایل پشتیبانِ «د وخی» نیست")
                    else -> chosen = text
                }
            }
        }
    }

    SectionCard("پشتیبان") {
        SupportNote("زنگ‌ها، تنظیمات و سابقه توی یه فایل. صداهای خودت و عکس‌های مأموریت توش نیست.")
        SecondaryButton("ذخیره توی فایل", { save.launch("de-vakhi-backup.json") }, Modifier.fillMaxWidth())
        // Many file providers report JSON as text or as unknown bytes.
        SecondaryButton(
            "برگردوندن از فایل",
            { open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
            Modifier.fillMaxWidth(),
        )
    }

    chosen?.let { text ->
        ConfirmDialog(
            title = "برگردونم؟",
            text = "زنگ‌ها، تنظیمات و سابقهٔ الان پاک می‌شن و محتوای فایل جاشون رو می‌گیره.",
            confirm = "جایگزین کن",
            dismiss = "نه",
            onConfirm = {
                chosen = null
                messages?.show(if (Engine.restore(context, text)) "برگشت سر جاش" else "الان نمی‌شه برگردوند")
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
    checkNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes().decodeToString() }
}.getOrNull()

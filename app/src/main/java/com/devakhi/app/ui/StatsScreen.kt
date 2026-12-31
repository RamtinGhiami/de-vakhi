package com.devakhi.app.ui

import com.devakhi.app.core.localText

import com.devakhi.app.core.Xp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.core.Achievement
import com.devakhi.app.core.Fa
import com.devakhi.app.core.HistoryEntry
import com.devakhi.app.core.Outcome
import com.devakhi.app.core.Progress
import com.devakhi.app.core.Stats
import com.devakhi.app.core.Store
import com.devakhi.app.ui.design.Dv
import com.devakhi.app.ui.design.EmptyState
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.SectionCard
import com.devakhi.app.ui.design.StatTile
import com.devakhi.app.ui.design.SunriseBackground
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private const val RECENT = 60
private const val MONTH_MILLIS = 30 * 24 * 60 * 60_000L

@Composable
fun StatsScreen() {
    val state by Store.state.collectAsStateWithLifecycle()
    val now = rememberNow(Unit)
    val history = state.history
    val zone = ZoneId.systemDefault()
    val streak = remember(history, zone) { Stats.streak(history, zone) }
    val badges = remember(history, zone) { Stats.achievements(history, zone) }
    // A week in a row brings the sun all the way up.
    SunriseBackground(streak / 7f) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    localText("گزارش بیداری", "Wake report"),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            item {
                val level = Xp.level(state.xp)
                val from = Xp.levelStart(level)
                val to = Xp.levelStart(level + 1)
                val title = listOf(localText("سپیده", "Dawn"), localText("پرتو", "Ray"), localText("طلوع", "Sunrise"), localText("سحرخیز", "Early bird"), localText("پیشگام", "Pioneer"))[(level - 1).coerceIn(0, 4)]
                SectionCard(localText("سطح ${Fa.num(level)} · $title", "Level ${Fa.num(level)} · $title"), summary = localText("${Fa.num(to - state.xp)} امتیاز تا سطح بعدی", "${Fa.num(to - state.xp)} XP to next level")) {
                    LinearProgressIndicator(
                        progress = { (state.xp - from).toFloat() / (to - from) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(localText("مجموع: ${Fa.num(state.xp)} امتیاز", "Total: ${Fa.num(state.xp)} XP"))
                }
            }
            if (state.settings.motivation) item {
                val (goal, done) = remember(history, now) { com.devakhi.app.core.dailyGoal(history, now) }
                SectionCard(if (done) localText("هدف امروز تکمیل شد ✓", "Daily goal achieved ✓") else localText("هدف امروز", "Daily goal")) { Text(goal) }
            }
            item { ChallengeCard(history, now) }
            if (history.isEmpty()) {
                item {
                    EmptyState(
                        localText("هنوز بیداری ثبت نشده است", "No wake-ups yet"),
                        localText("پس از اولین زنگ، نتیجهٔ بیداری در این بخش نمایش داده می‌شود.", "Your results will appear after the first alarm."),
                    )
                }
            } else {
                item { StreakCard(streak, remember(history, zone) { Stats.bestStreak(history, zone) }, state.settings.motivation) }
                item { MonthRow(history.filter { it.startedAt >= now - MONTH_MILLIS }) }
                item {
                    WeekCard(
                        today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
                        byDay = remember(history, zone) { Stats.byDay(history, zone) },
                    )
                }
            }
            item {
                SupportHeading(
                    localText("نشان‌ها: ${Fa.num(badges.count { it.unlocked })} از ${Fa.num(badges.size)}", "Badges: ${Fa.num(badges.count { it.unlocked })} of ${Fa.num(badges.size)}"),
                )
            }
            items(badges.chunked(2)) { BadgeRow(it) }
            if (history.isNotEmpty()) {
                item { SupportHeading(localText("زنگ‌های اخیر", "Recent alarms")) }
                // Without keys: two alarms can have started in the same millisecond.
                items(history.takeLast(RECENT).asReversed()) { HistoryRow(it, zone) }
            }
        }
    }
}

@Composable
private fun StreakCard(streak: Int, best: Int, motivation: Boolean) {
    GlassCard(highlight = streak > 0) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(88.dp).background(Dv.sun, CircleShape), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (motivation) Icon(androidx.compose.ui.res.painterResource(if (streak > 0) com.devakhi.app.R.drawable.ic_flame else com.devakhi.app.R.drawable.ic_sleep), null, Modifier.size(24.dp), tint = Dv.colors.onSun)
                    Text(Fa.num(streak), style = MaterialTheme.typography.headlineMedium, color = Dv.colors.onSun)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(localText("روز پشت سر هم", "Days in a row"), style = MaterialTheme.typography.titleLarge)
                SupportNote(if (streak > 0) localText("روند بیداری موفق", "Wake-up streak") else localText("شروع دوباره از زنگ بعدی", "Start again with your next alarm"))
                SupportNote(localText("بهترین عملکرد: ${Fa.num(best)} روز", "Best: ${Fa.num(best)} days"))
            }
        }
    }
}

@Composable
private fun MonthRow(month: List<HistoryEntry>) {
    val awake = month.count { it.outcome == Outcome.AWAKE }
    val rate = if (month.isEmpty()) "–" else localText("${Fa.num((awake * 100f / month.size).roundToInt())}٪", "${Fa.num((awake * 100f / month.size).roundToInt())}%")
    val snoozes = if (month.isEmpty()) {
        "–"
    } else {
        val average = month.sumOf { it.snoozes }.toDouble() / month.size
        Fa.digits(String.format(Locale.ROOT, "%.1f", average)).replace('.', '٫')
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val tile = Modifier.weight(1f).fillMaxHeight()
        StatTile(rate, localText("بیداری در ۳۰ روز", "30-day success"), tile)
        StatTile(snoozes, localText("میانگین چرت", "Avg snoozes"), tile)
    }
}

@Composable
private fun BadgeRow(badges: List<Progress>) {
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        badges.forEach { Badge(it, Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun Badge(progress: Progress, modifier: Modifier) {
    val (title, detail) = badgeText(progress.achievement)
    val colors = MaterialTheme.colorScheme
    GlassCard(
        modifier.semantics(mergeDescendants = true) { },
        active = progress.unlocked,
        highlight = progress.unlocked,
        contentPadding = PaddingValues(12.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .then(
                    if (progress.unlocked) {
                        Modifier.background(Dv.sun, CircleShape)
                    } else {
                        Modifier.background(colors.surfaceContainerHighest, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = androidx.compose.ui.res.painterResource(
                    when (progress.achievement) {
                        Achievement.SUNRISES, Achievement.EARLY_BIRD -> com.devakhi.app.R.drawable.ic_mission_light
                        Achievement.ALL_ROUNDER -> com.devakhi.app.R.drawable.ic_mission_memory
                        Achievement.CLEAN_WAKES, Achievement.NO_SNOOZE_WEEK -> com.devakhi.app.R.drawable.ic_precision
                        else -> com.devakhi.app.R.drawable.ic_merit
                    },
                ),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (progress.unlocked) Dv.colors.onSun else colors.onSurfaceVariant,
            )
        }
        if (!progress.unlocked) LinearProgressIndicator(
            progress = { progress.value.toFloat() / progress.achievement.target },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Text(
            if (progress.unlocked) {
                localText("دریافت شده", "Unlocked")
            } else {
                localText("${Fa.num(progress.value)} از ${Fa.num(progress.achievement.target)}", "${Fa.num(progress.value)} of ${Fa.num(progress.achievement.target)}")
            },
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary,
        )
    }
}

private fun badgeText(achievement: Achievement): Pair<String, String> = when (achievement) {
    Achievement.SUNRISES -> localText("پیش از طلوع", "Before sunrise") to localText("۱۰ بیداری بین ۳ تا ۶ صبح", "10 wakes at 3–6 am")
    Achievement.CLEAN_WAKES -> localText("بی‌درنگ", "Instant") to localText("۲۰ بیداری بدون تعویق", "20 wakes without snoozing")
    Achievement.FIRST_WAKE -> localText("اولین بیداری", "First wake") to localText("یک بیداری موفق", "One successful wake")
    Achievement.STREAK_3 -> localText("آغاز نظم", "Consistency") to localText("۳ روز پشت سر هم", "3 alarm days in a row")
    Achievement.STREAK_7 -> localText("ثبات هفتگی", "Weekly rhythm") to localText("۷ روز پشت سر هم", "7 alarm days in a row")
    Achievement.STREAK_30 -> localText("آهنین", "Iron will") to localText("۳۰ روز پشت سر هم", "30 alarm days in a row")
    Achievement.NO_SNOOZE_WEEK -> localText("هفتهٔ بدون تعویق", "No-snooze week") to localText("۷ روز زنگ بدون چرت", "7 days without snoozing")
    Achievement.EARLY_BIRD -> localText("سحرخیز", "Early bird") to localText("زنگ بین ۳ تا ۶ صبح", "Alarm at 3–6 am")
    Achievement.FIFTY_WAKES -> localText("کهنه‌کار", "Veteran") to localText("۵۰ بار بیداری", "50 wake-ups")
    Achievement.ALL_ROUNDER -> localText("مهارت متنوع", "All-rounder") to localText("۵ نوع مأموریت متفاوت", "5 different mission types")
}

@Composable
private fun WeekCard(today: LocalDate, byDay: Map<LocalDate, List<HistoryEntry>>) {
    val saturday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
    SectionCard(localText("این هفته", "This week")) {
        Row(Modifier.fillMaxWidth()) {
            Fa.week.forEachIndexed { offset, iso ->
                val date = saturday.plusDays(offset.toLong())
                DayMark(iso, date == today, worst(byDay[date].orEmpty()), Modifier.weight(1f))
            }
        }
    }
}

/** One bad ending spoils the day, exactly as it does for the streak. */
private fun worst(day: List<HistoryEntry>): Outcome? = when {
    day.isEmpty() -> null
    day.any { it.outcome == Outcome.MISSED } -> Outcome.MISSED
    day.any { it.outcome == Outcome.EMERGENCY } -> Outcome.EMERGENCY
    else -> Outcome.AWAKE
}

@Composable
private fun DayMark(iso: Int, today: Boolean, outcome: Outcome?, modifier: Modifier) {
    val look = outcome?.let { outcomeLook(it) }
    val description = "${Fa.dayName(iso)}: ${look?.text ?: localText("بدون زنگ", "No alarm")}"
    Column(
        modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            Modifier.size(32.dp),
            shape = CircleShape,
            color = look?.container ?: MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            if (look != null) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(look.icon, null, Modifier.size(18.dp), tint = look.content)
                }
            }
        }
        Text(
            Fa.dayShort(iso),
            style = MaterialTheme.typography.labelLarge,
            color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, zone: ZoneId) {
    val start = Instant.ofEpochMilli(entry.startedAt).atZone(zone)
    val look = outcomeLook(entry.outcome)
    GlassCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(entry.label.ifBlank { localText("زنگ", "Alarm") }, style = MaterialTheme.typography.titleMedium)
                SupportNote(localText("${Fa.date(entry.startedAt)}، ساعت ${Fa.time(start.hour, start.minute)}", "${Fa.date(entry.startedAt)} at ${Fa.time(start.hour, start.minute)}"))
                if (entry.snoozes > 0) SupportNote(localText("${Fa.num(entry.snoozes)} بار چرت", "Snoozes: ${Fa.num(entry.snoozes)}"))
            }
            Surface(shape = MaterialTheme.shapes.small, color = look.container, contentColor = look.content) {
                Text(
                    look.text,
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

private class OutcomeLook(val text: String, val icon: ImageVector, val container: Color, val content: Color)

@Composable
private fun outcomeLook(outcome: Outcome): OutcomeLook {
    val colors = MaterialTheme.colorScheme
    return when (outcome) {
        Outcome.AWAKE ->
            OutcomeLook(localText("بیدار شدی", "Awake"), Icons.Filled.Check, colors.tertiaryContainer, colors.onTertiaryContainer)
        Outcome.EMERGENCY ->
            OutcomeLook(localText("خروج اضطراری", "Emergency exit"), Icons.Filled.Warning, colors.secondaryContainer, colors.onSecondaryContainer)
        Outcome.MISSED ->
            OutcomeLook(localText("از دست رفت", "Missed"), Icons.Filled.Close, colors.errorContainer, colors.onErrorContainer)
    }
}

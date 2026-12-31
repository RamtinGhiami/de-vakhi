package com.devakhi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.DateRange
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devakhi.app.core.Fa
import com.devakhi.app.core.HistoryEntry
import com.devakhi.app.core.Outcome
import com.devakhi.app.core.Stats
import com.devakhi.app.core.Store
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
    val now = rememberOnResume { System.currentTimeMillis() }.value
    val history = state.history
    val zone = ZoneId.systemDefault()
    LazyColumn(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "بیدارشدن‌هات",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        if (history.isEmpty()) {
            item { NoHistory() }
        } else {
            item { StreakCard(remember(history, zone) { Stats.streak(history, zone) }) }
            item { MonthRow(history.filter { it.startedAt >= now - MONTH_MILLIS }) }
            item {
                WeekCard(
                    today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
                    byDay = remember(history, zone) { Stats.byDay(history, zone) },
                )
            }
            item { SupportHeading("زنگ‌های اخیر") }
            // Without keys: two alarms can have started in the same millisecond.
            items(history.takeLast(RECENT).asReversed()) { HistoryRow(it, zone) }
        }
    }
}

@Composable
private fun NoHistory() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.DateRange, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.secondary)
        Text("هنوز خبری نیست", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            "یه زنگ روشن کن. از فردا صبح، حساب بیدارشدن‌هات رو این‌جا نگه می‌دارم.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StreakCard(streak: Int) {
    SupportCard {
        Text("${Fa.num(streak)} روز پشت سر هم", style = MaterialTheme.typography.headlineLarge)
        SupportNote(
            if (streak > 0) "هر زنگی که خورده، پاش بیدار شدی. همین‌جوری برو جلو!" else "از زنگ بعدی دوباره شروع می‌کنیم.",
        )
    }
}

@Composable
private fun MonthRow(month: List<HistoryEntry>) {
    val awake = month.count { it.outcome == Outcome.AWAKE }
    val rate = if (month.isEmpty()) "–" else "${Fa.num((awake * 100f / month.size).roundToInt())}٪"
    val snoozes = if (month.isEmpty()) {
        "–"
    } else {
        val average = month.sumOf { it.snoozes }.toDouble() / month.size
        Fa.digits(String.format(Locale.ROOT, "%.1f", average)).replace('.', '٫')
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(rate, "بیداری در ۳۰ روز", Modifier.weight(1f))
        Figure(snoozes, "میانگین چرت در ۳۰ روز", Modifier.weight(1f))
    }
}

@Composable
private fun Figure(number: String, caption: String, modifier: Modifier) {
    SupportCard(modifier) {
        Text(number, style = MaterialTheme.typography.headlineMedium)
        SupportNote(caption)
    }
}

@Composable
private fun WeekCard(today: LocalDate, byDay: Map<LocalDate, List<HistoryEntry>>) {
    val saturday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
    SupportCard {
        Text("این هفته", style = MaterialTheme.typography.titleMedium)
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
    val description = "${Fa.dayName(iso)}: ${look?.text ?: "بدون زنگ"}"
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
    SupportCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(entry.label.ifBlank { "زنگ" }, style = MaterialTheme.typography.titleMedium)
                SupportNote("${Fa.date(entry.startedAt)}، ساعت ${Fa.time(start.hour, start.minute)}")
                if (entry.snoozes > 0) SupportNote("${Fa.num(entry.snoozes)} بار چرت")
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
            OutcomeLook("بیدار شدی", Icons.Filled.Check, colors.tertiaryContainer, colors.onTertiaryContainer)
        Outcome.EMERGENCY ->
            OutcomeLook("خروج اضطراری", Icons.Filled.Warning, colors.secondaryContainer, colors.onSecondaryContainer)
        Outcome.MISSED ->
            OutcomeLook("از دست رفت", Icons.Filled.Close, colors.errorContainer, colors.onErrorContainer)
    }
}

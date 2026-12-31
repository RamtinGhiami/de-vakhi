package com.devakhi.app.ring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.core.Outcome
import com.devakhi.app.core.RingSession
import com.devakhi.app.core.Stats
import com.devakhi.app.core.Store
import com.devakhi.app.ui.design.GlassCard
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.StatTile
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

private const val SHORT_MILLIS = 3_500L
/** Long enough to read the numbers and the line of the day; the button closes it sooner. */
private const val MORNING_MILLIS = 30_000L

@Composable
internal fun Goodbye(
    ended: RingSession,
    outcome: Outcome?,
    quotes: Boolean,
    sun: State<Float>,
    onClose: () -> Unit,
) {
    val morning = !ended.test && outcome != Outcome.EMERGENCY && outcome != Outcome.MISSED
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(morning) {
        delay(if (morning) MORNING_MILLIS else SHORT_MILLIS)
        close()
    }
    RingLayout(
        actions = { if (morning) SecondaryButton("بستن", onClose, Modifier.fillMaxWidth()) },
    ) {
        SunBand(sun, sunBandModifier(big = morning))
        Spacer(Modifier.height(8.dp))
        when {
            morning -> Morning(ended, quotes)
            ended.test -> Ending("آزمایش تموم شد", "زنگ واقعی هم همین‌جوری بیدارت می‌کنه.")
            outcome == Outcome.EMERGENCY -> Ending("زنگ قطع شد", "به اسم خروج اضطراری توی سابقه ثبت شد.")
            else -> Ending("این بار نشد", "زنگ جوابی نگرفت و خودش قطع شد. فردا از نو!")
        }
    }
}

@Composable
private fun Ending(title: String, detail: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Detail(detail)
}

@Composable
private fun Morning(ended: RingSession, quotes: Boolean) {
    val now = remember { System.currentTimeMillis() }
    val zone = ZoneId.systemDefault()
    val time = remember(now) { Instant.ofEpochMilli(now).atZone(zone) }
    val history = remember { Store.state.value.history }
    val streak = remember(history) { Stats.streak(history, zone) }
    val snoozes = remember(history) {
        snoozesOn(history, Instant.ofEpochMilli(ended.startedAt).atZone(zone).toLocalDate(), zone)
    }
    Text(greeting(time.hour), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
    Detail(Fa.date(now))
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(Fa.num(streak), "روز پشت سر هم", Modifier.weight(1f))
        StatTile(Fa.num(snoozes), "چرت امروز", Modifier.weight(1f))
    }
    if (quotes) {
        Spacer(Modifier.height(8.dp))
        GlassCard {
            Text(
                quoteFor(time.toLocalDate()),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

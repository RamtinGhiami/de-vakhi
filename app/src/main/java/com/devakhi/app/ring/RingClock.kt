package com.devakhi.app.ring

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import com.devakhi.app.core.Fa
import com.devakhi.app.ui.design.BigTime
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.delay

/** The current time, refreshed at the start of every second. */
@Composable
internal fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(1000 - value % 1000)
    }
}

internal fun clockText(at: Long): String {
    val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
    return Fa.time(time.hour, time.minute)
}

private fun countdownText(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0) + 999) / 1000
    return Fa.digits(String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60))
}

// These two tick on their own, so that the rest of the screen does not recompose every second.

@Composable
internal fun LiveClock(size: TextUnit, modifier: Modifier = Modifier) {
    val now by rememberNow()
    val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    BigTime(time.hour, time.minute, modifier, size = size)
}

@Composable
internal fun Countdown(until: Long, modifier: Modifier = Modifier) {
    val now by rememberNow()
    NumeralText(countdownText(until - now), MaterialTheme.typography.displayLarge, modifier)
}

@Composable
private fun NumeralText(text: String, style: TextStyle, modifier: Modifier) =
    Text(text, modifier, style = style.copy(textDirection = TextDirection.Ltr), maxLines = 1, softWrap = false)

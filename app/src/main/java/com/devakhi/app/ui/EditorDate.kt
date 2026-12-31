package com.devakhi.app.ui

import com.devakhi.app.core.localText

import android.icu.util.Calendar
import android.icu.util.ULocale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Noon, so that no time zone or daylight-saving change can move the day. */
internal fun noonOf(date: LocalDate): Long =
    date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun dayOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

/** Android has no public Persian calendar class, only the locale keyword. */
private fun persian(date: LocalDate): Calendar =
    Calendar.getInstance(ULocale("fa_IR@calendar=persian")).also {
        it.timeZone = android.icu.util.TimeZone.getTimeZone(ZoneId.systemDefault().id)
        it.timeInMillis = noonOf(date)
    }

/** A month of the Persian calendar, Saturday first. Days before [first] cannot be picked. */
@Composable
internal fun EditorDatePicker(selected: LocalDate?, onPick: (LocalDate) -> Unit, first: LocalDate = LocalDate.now()) {
    var shown by rememberSaveable { mutableLongStateOf((selected?.takeIf { it >= first } ?: first).toEpochDay()) }
    val anchor = LocalDate.ofEpochDay(shown)
    val calendar = persian(anchor)
    val start = anchor.minusDays(calendar.get(Calendar.DAY_OF_MONTH) - 1L)
    val length = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val blanks = Fa.week.indexOf(start.dayOfWeek.value)

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { shown = start.minusDays(1).toEpochDay() }, enabled = start > first) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = localText("ماه قبل", "Previous month"))
            }
            Text(
                Fa.date(noonOf(start), "MMMM yyyy"),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = { shown = start.plusDays(length.toLong()).toEpochDay() }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = localText("ماه بعد", "Next month"))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Fa.week.forEach {
                Text(
                    Fa.dayShort(it),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        (0 until blanks + length).chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { cell ->
                    if (cell < blanks) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val date = start.plusDays((cell - blanks).toLong())
                        Day(date, cell - blanks + 1, date == selected, date >= first, Modifier.weight(1f), onPick)
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Day(
    date: LocalDate,
    number: Int,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onPick: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val spoken = Fa.date(noonOf(date))
    Box(
        modifier
            .height(44.dp)
            .selectable(selected = selected, enabled = enabled, role = Role.Button) { onPick(date) }
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(38.dp).background(colors.primary, CircleShape))
        Text(
            Fa.num(number),
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                selected -> colors.onPrimary
                enabled -> colors.onSurface
                else -> colors.onSurface.copy(alpha = 0.3f)
            },
        )
    }
}

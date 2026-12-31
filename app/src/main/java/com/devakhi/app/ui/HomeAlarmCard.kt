package com.devakhi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.missions.iconRes
import com.devakhi.app.missions.summary

@Composable
internal fun HomeAlarmCard(
    alarm: Alarm,
    now: Long,
    onClick: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onUndoSkip: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val time = Fa.time(alarm.hour, alarm.minute)
    val skipping = alarm.enabled && alarm.skipUntil > now
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
    ) {
        Column(
            Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    time,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.displaySmall.copy(textDirection = TextDirection.Ltr),
                    color = if (alarm.enabled) colors.onSurface else colors.onSurfaceVariant,
                    // "Start" would follow the LTR text and move the time away from its label.
                    textAlign = TextAlign.Right,
                    maxLines = 1,
                )
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onEnabled,
                    modifier = Modifier.semantics { contentDescription = "زنگ ساعت $time" },
                )
                HomeAlarmMenu(
                    canSkip = alarm.enabled && alarm.days.isNotEmpty(),
                    skipping = skipping,
                    onSkip = onSkip,
                    onUndoSkip = onUndoSkip,
                    onCopy = onCopy,
                    onDelete = onDelete,
                )
            }
            if (alarm.label.isNotBlank()) Text(alarm.label, style = MaterialTheme.typography.titleMedium)
            Text(
                Fa.days(alarm.days),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            if (skipping) {
                Text(
                    "زنگ ${dayWord(alarm.skipUntil, now)} رد می‌شه",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.tertiary,
                )
            }
            HomeMissions(alarm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMissions(alarm: Alarm) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodyMedium
    FlowRow(
        modifier = Modifier.padding(top = 4.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (alarm.missions.isEmpty()) Text("بدون مأموریت", style = style, color = quiet)
        if (alarm.randomMission && alarm.missions.size > 1) Text("یکی شانسی از:", style = style, color = quiet)
        alarm.missions.forEach { mission ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(mission.type.iconRes()),
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp).size(20.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(mission.summary(), style = style, color = quiet)
            }
        }
        if (alarm.evil) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.extraSmall,
            ) {
                Text(
                    "بدجنس",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun HomeAlarmMenu(
    canSkip: Boolean,
    skipping: Boolean,
    onSkip: () -> Unit,
    onUndoSkip: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "کارهای بیشتر")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun entry(text: String, action: () -> Unit) = DropdownMenuItem(
                text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
                onClick = {
                    open = false
                    action()
                },
            )
            if (canSkip && skipping) entry("لغو ردکردن", onUndoSkip)
            if (canSkip && !skipping) entry("رد کردن بارِ بعدی", onSkip)
            entry("کپی", onCopy)
            entry("حذف", onDelete)
        }
    }
}

package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.missions.iconRes
import com.devakhi.app.missions.title
import com.devakhi.app.ui.design.BigTime
import com.devakhi.app.ui.design.DayDots
import com.devakhi.app.ui.design.GlassCard

/** A compact card, so that at least five fit on a screen. */
@Composable
internal fun HomeAlarmCard(
    alarm: Alarm,
    now: Long,
    /** Null outside multi-select. */
    picked: Boolean?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onUndoSkip: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val time = Fa.time(alarm.hour, alarm.minute)
    val skipping = alarm.enabled && alarm.skipUntil > now
    val tone = if (alarm.enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.75f)
    GlassCard(
        modifier = Modifier
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onLongClickLabel = localText("انتخاب چندتایی", "Select multiple"), onLongClick = onLongClick, onClick = onClick)
            .semantics { if (picked != null) stateDescription = if (picked) localText("انتخاب شده", "Selected") else localText("انتخاب نشده", "Not selected") },
        active = alarm.enabled,
        highlight = picked == true,
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BigTime(alarm.hour, alarm.minute, size = 34.sp, color = tone)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        com.devakhi.app.core.Presets.displayLabel(alarm).ifBlank { daysSummary(alarm) },
                        style = MaterialTheme.typography.titleSmall,
                        color = tone,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HomeMissions(alarm, if (skipping) localText("${dayWord(alarm.skipUntil, now)} رد می‌شه", "Skipping ${dayWord(alarm.skipUntil, now)}") else null)
                }
                if (picked != null) {
                    Checkbox(checked = picked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                } else {
                    Switch(
                        checked = alarm.enabled,
                        onCheckedChange = onEnabled,
                        modifier = Modifier.semantics { contentDescription = localText("زنگ ساعت $time", "Alarm at $time") },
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
            }
            if (alarm.days.isEmpty()) {
                Text(daysSummary(alarm), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                DayDots(alarm.days, active = alarm.enabled)
            }
        }
    }
}

@Composable
private fun HomeMissions(alarm: Alarm, note: String?) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelMedium
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        alarm.missions.forEach { mission ->
            Icon(
                painterResource(mission.type.iconRes()),
                contentDescription = mission.type.title(),
                modifier = Modifier.size(18.dp),
                tint = colors.secondary,
            )
        }
        val words = listOfNotNull(
            note,
            if (alarm.evil) localText("بدجنس", "Strict") else null,
            if (alarm.randomMission && alarm.missions.size > 1) localText("شانسی", "Random") else null,
            if (alarm.missions.isEmpty()) localText("بدون مأموریت", "No mission") else null,
        )
        if (words.isNotEmpty()) {
            Text(
                words.joinToString(" · "),
                style = style,
                color = if (note != null) colors.tertiary else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
            Icon(Icons.Default.MoreVert, contentDescription = localText("کارهای بیشتر", "More options"))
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
            if (canSkip && skipping) entry(localText("لغو ردکردن", "Undo skip"), onUndoSkip)
            if (canSkip && !skipping) entry(localText("رد کردن بارِ بعدی", "Skip next alarm"), onSkip)
            entry(localText("کپی", "Duplicate"), onCopy)
            entry(localText("حذف", "Delete"), onDelete)
        }
    }
}

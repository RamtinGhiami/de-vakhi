package com.devakhi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa

private val dayShortcuts = listOf(emptySet<Int>(), (1..7).toSet(), setOf(6, 7, 1, 2, 3), setOf(4, 5))
    .map { it to Fa.days(it) }

@Composable
internal fun EditorDaysCard(days: Set<Int>, onChange: (Set<Int>) -> Unit) {
    EditorCard("کدوم روزها؟") {
        Row(Modifier.fillMaxWidth()) {
            Fa.week.forEach { day ->
                EditorDay(day, day in days, Modifier.weight(1f)) { on ->
                    onChange(if (on) days + day else days - day)
                }
            }
        }
        EditorChoices(dayShortcuts, selected = days, onSelect = onChange)
        if (days.isEmpty()) EditorHint("فقط یک‌بار می‌خوره و بعد خودش خاموش می‌شه.")
    }
}

@Composable
private fun EditorDay(day: Int, on: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = onChange)
            .semantics { contentDescription = Fa.dayName(day) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(38.dp).background(if (on) colors.primary else colors.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                Fa.dayShort(day),
                Modifier.clearAndSetSemantics { },
                style = MaterialTheme.typography.titleMedium,
                color = if (on) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

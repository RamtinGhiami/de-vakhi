package com.devakhi.app.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa

/**
 * The week, Saturday first. With [onToggle] it is a full-width picker; without it, a small
 * read-only strip for cards. [active] false greys the chosen days of a switched-off alarm.
 */
@Composable
fun DayDots(
    days: Set<Int>,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    onToggle: ((Int) -> Unit)? = null,
) {
    if (onToggle == null) {
        Row(
            modifier.clearAndSetSemantics { contentDescription = Fa.days(days) },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Fa.week.forEach { Dot(it, it in days, active, 24.dp) }
        }
    } else {
        // Seven targets have to share the width of a small phone, so there is no gap between them.
        Row(modifier.fillMaxWidth()) {
            Fa.week.forEach { day ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .toggleable(value = day in days, role = Role.Checkbox) { onToggle(day) }
                        .semantics { contentDescription = Fa.dayName(day) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.clearAndSetSemantics { }) { Dot(day, day in days, active, 38.dp) }
                }
            }
        }
    }
}

@Composable
private fun Dot(day: Int, on: Boolean, active: Boolean, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        when {
            !on -> colors.surfaceContainerHighest.copy(alpha = 0.6f)
            active -> colors.primary
            else -> colors.secondaryContainer
        },
        label = "day",
    )
    Box(Modifier.size(size).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            Fa.dayShort(day),
            style = if (size < 32.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium,
            color = when {
                !on -> colors.onSurfaceVariant
                active -> colors.onPrimary
                else -> colors.onSecondaryContainer
            },
        )
    }
}

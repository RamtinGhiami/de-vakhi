package com.devakhi.app.missions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa

/** For example "مسئلهٔ ۲ از ۳", with a bar for every round. */
@Composable
internal fun RoundHeader(noun: String, solved: Int, total: Int) {
    if (total <= 1) return
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "$noun ${Fa.num((solved + 1).coerceAtMost(total))} از ${Fa.num(total)}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                val colors = MaterialTheme.colorScheme
                Box(
                    Modifier
                        .width(20.dp)
                        .height(6.dp)
                        .background(if (i < solved) colors.primary else colors.surfaceContainerHighest, CircleShape),
                )
            }
        }
    }
}

/** One line of advice. It keeps its place when empty, so that nothing jumps. */
@Composable
internal fun Hint(text: String, warning: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (warning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The big ring of the missions that count movements. */
@Composable
internal fun CountRing(done: Int, total: Int, room: Dp) {
    val size = (room - 130.dp).coerceIn(176.dp, 240.dp)
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { done.toFloat() / total.coerceAtLeast(1) },
            modifier = Modifier.size(size),
            strokeWidth = 12.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Fa.num(done), style = MaterialTheme.typography.displayMedium)
            Text(
                "از ${Fa.num(total)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.ui.design.Dv

/** For example "مسئلهٔ ۲ از ۳", with a dot for every round. */
@Composable
internal fun RoundHeader(noun: String, solved: Int, total: Int) {
    if (total <= 1) return
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            localText("$noun ${Fa.num((solved + 1).coerceAtMost(total))} از ${Fa.num(total)}", "$noun ${Fa.num((solved + 1).coerceAtMost(total))} of ${Fa.num(total)}"),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(total) { i ->
                val fill = if (i < solved) Dv.sun else SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
                Box(Modifier.size(width = if (i == solved) 24.dp else 12.dp, height = 12.dp).background(fill, CircleShape))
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
            color = Dv.colors.sunStart,
            strokeWidth = 12.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Fa.num(done), style = MaterialTheme.typography.displayMedium)
            Text(
                localText("از ${Fa.num(total)}", "of ${Fa.num(total)}"),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

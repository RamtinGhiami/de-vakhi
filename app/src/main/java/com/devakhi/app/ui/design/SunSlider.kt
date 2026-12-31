package com.devakhi.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** A slider over whole numbers that stops at every [step]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SunSlider(
    title: String,
    valueText: String,
    value: Int,
    range: IntRange,
    step: Int = 1,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    onChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sun = Dv.colors
    val span = (range.last - range.first).coerceAtLeast(1)
    Column(modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(valueText, style = MaterialTheme.typography.titleLarge, color = colors.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val steps = ((raw - range.first) / step).roundToInt()
                val next = (range.first + steps * step).coerceIn(range)
                if (next != value) onChange(next)
            },
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = valueText
            },
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            // Without the stops, a screen reader's small step can round back to where it was.
            steps = if (span % step == 0) (span / step - 1).coerceAtLeast(0) else 0,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            thumb = {
                Box(
                    Modifier
                        .size(28.dp)
                        .background(Brush.verticalGradient(listOf(sun.sunStart, sun.sunEnd)), CircleShape)
                        .border(3.dp, colors.onSurface, CircleShape),
                )
            },
            track = {
                val fraction = ((value - range.first).toFloat() / span).coerceIn(0f, 1f)
                val rest = colors.surfaceContainerHighest
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    val corner = CornerRadius(size.height / 2f)
                    drawRoundRect(rest, cornerRadius = corner)
                    // A canvas does not mirror by itself.
                    val filled = size.width * fraction
                    drawRoundRect(
                        Brush.horizontalGradient(
                            if (rtl) listOf(sun.sunStart, sun.sunEnd) else listOf(sun.sunEnd, sun.sunStart),
                        ),
                        topLeft = Offset(if (rtl) size.width - filled else 0f, 0f),
                        size = Size(filled, size.height),
                        cornerRadius = corner,
                    )
                }
            },
        )
    }
}

package com.devakhi.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devakhi.app.core.Fa

/** A clock time in big Persian digits, aligned to the start of the screen. */
@Composable
fun BigTime(
    hour: Int,
    minute: Int,
    modifier: Modifier = Modifier,
    size: TextUnit = 56.sp,
    color: Color = Color.Unspecified,
) {
    // Huge digits are readable already; letting them grow with the font setting would clip them.
    val scale = LocalDensity.current.fontScale
    val fitted = size * (minOf(scale, 1.15f) / scale)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Text(
        Fa.time(hour, minute),
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = fitted,
            lineHeight = fitted * 1.35f,
            textDirection = TextDirection.Ltr,
        ),
        // "Start" would follow the LTR digits and move the time to the wrong side.
        textAlign = if (rtl) TextAlign.Right else TextAlign.Left,
        maxLines = 1,
        softWrap = false,
    )
}

/** What to show where there is nothing yet: a small sunrise, two lines and maybe a button. */
@Composable
fun EmptyState(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val sun = Dv.colors
        val line = MaterialTheme.colorScheme.outline
        Canvas(Modifier.size(width = 120.dp, height = 68.dp)) {
            val radius = 34.dp.toPx()
            val horizon = size.height - 6.dp.toPx()
            drawArc(
                Brush.verticalGradient(listOf(sun.sunStart, sun.sunEnd), horizon - radius, horizon),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(center.x - radius, horizon - radius),
                size = Size(radius * 2, radius * 2),
            )
            drawLine(
                line,
                Offset(0f, horizon),
                Offset(size.width, horizon),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionText != null && onAction != null) {
            PrimaryButton(actionText, onAction, Modifier.padding(top = 8.dp))
        }
    }
}

/** One number with its caption. Put two or three in a Row with weight(1f). */
@Composable
fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
) {
    GlassCard(modifier.semantics(mergeDescendants = true) { }) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
        Text(value, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

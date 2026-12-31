package com.devakhi.app.ring

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.devakhi.app.ui.design.Dv
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The sun over its horizon. It gets its own band, because a bright disc behind light text is
 * unreadable. [progress] is read only while drawing, so that the climb costs no recomposition.
 */
@Composable
internal fun SunBand(progress: State<Float>, modifier: Modifier = Modifier) {
    val sky = Dv.colors
    Canvas(modifier) {
        val p = progress.value.coerceIn(0f, 1f)
        val horizon = size.height - 3.dp.toPx()
        val radius = minOf(size.height * 0.28f, size.width * 0.2f)
        // A gradient of radius 0 throws on Android.
        if (radius <= 0f) return@Canvas
        // Already peeking out at 0: most alarms have one mission and would otherwise show nothing.
        val low = horizon + radius * 0.3f
        val high = radius * 1.6f
        val center = Offset(size.width / 2f, low + (high - low) * p)
        val reach = radius * (2f + p)
        // The default top would cut the glow in a straight line above a risen sun.
        clipRect(top = -reach, bottom = horizon) {
            drawCircle(
                Brush.radialGradient(
                    listOf(sky.glow.copy(alpha = 0.3f + 0.25f * p), Color.Transparent),
                    center,
                    reach,
                ),
                reach,
                center,
            )
            repeat(12) {
                val angle = it * PI.toFloat() / 6f
                val direction = Offset(cos(angle), sin(angle))
                drawLine(
                    sky.sunStart,
                    center + direction * (radius * 1.2f),
                    center + direction * (radius * (1.3f + 0.25f * p)),
                    strokeWidth = radius * 0.08f,
                    cap = StrokeCap.Round,
                    alpha = p,
                )
            }
            drawCircle(
                Brush.verticalGradient(
                    listOf(sky.sunStart, sky.sunEnd),
                    startY = center.y - radius,
                    endY = center.y + radius,
                ),
                radius,
                center,
            )
        }
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, sky.sunStart, Color.Transparent)),
            Offset(0f, horizon),
            Offset(size.width, horizon),
            strokeWidth = 2.dp.toPx(),
        )
    }
}

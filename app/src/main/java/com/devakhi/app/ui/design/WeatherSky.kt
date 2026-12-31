package com.devakhi.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Sky
import kotlin.math.sin
import kotlin.random.Random

private class Drop(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)

/** The moving weather over the sky gradient. Every frame is a pure function of the time. */
@Composable
fun WeatherSky(sky: Sky, day: Boolean, starColor: Color, fade: Float, modifier: Modifier = Modifier, animated: Boolean = true) {
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animated, sky) {
        seconds = 0f
        if (!animated) return@LaunchedEffect
        val start = withFrameMillis { it }
        val interval = if (sky == Sky.CLEAR || sky == Sky.FOG) 66L else 33L
        while (true) {
            kotlinx.coroutines.delay(interval)
            seconds = (withFrameMillis { it } - start) / 1000f
        }
    }
    val drops = remember {
        val random = Random(7)
        List(90) {
            Drop(random.nextFloat(), random.nextFloat(), random.nextFloat(), 0.6f + random.nextFloat() * 0.8f, random.nextFloat() * 6.28f)
        }
    }
    Canvas(modifier) {
        val t = seconds
        when (sky) {
            Sky.CLEAR -> if (day) sun(t) else stars(drops, t, starColor, fade)
            Sky.CLOUDY -> {
                if (day) sun(t) else stars(drops, t, starColor, fade, 30)
                clouds(t, day, 0.20f)
            }
            Sky.FOG -> fog(t, day)
            Sky.RAIN -> {
                clouds(t, day, 0.22f)
                rain(drops, t, day)
            }
            Sky.SNOW -> {
                clouds(t, day, 0.14f)
                snow(drops, t, day)
            }
            Sky.STORM -> {
                clouds(t, day, 0.30f)
                rain(drops, t, day)
                // Two quick flashes every seven seconds.
                val beat = t % 7f
                if (animated && (beat < 0.08f || beat in 0.18f..0.24f)) drawRect(Color.White.copy(alpha = 0.22f))
            }
        }
    }
}

private fun DrawScope.stars(drops: List<Drop>, t: Float, color: Color, fade: Float, count: Int = 60) {
    repeat(count) { index ->
        val it = drops[index]
        val twinkle = 0.55f + 0.45f * sin(t * it.speed * 2f + it.phase)
        drawCircle(
            color,
            radius = (0.5f + it.size).dp.toPx(),
            center = Offset(it.x * size.width, it.y * size.height * 0.6f),
            alpha = (twinkle * fade).coerceIn(0f, 1f),
        )
    }
}

/** A soft light from the corner: no disc and no rays, so that it stays behind the content. */
private fun DrawScope.sun(t: Float) {
    val center = Offset(size.width * 0.08f, 0f)
    val reach = size.width * (0.75f + 0.04f * sin(t * 0.5f))
    drawCircle(
        Brush.radialGradient(listOf(Color(0xFFFFD58A).copy(alpha = 0.38f), Color.Transparent), center, reach),
        reach,
        center,
    )
}

private fun DrawScope.clouds(t: Float, day: Boolean, alpha: Float) {
    val color = if (day) Color(0xFF8C93B8) else Color(0xFFB9BEE8)
    val unit = size.width * 0.12f
    repeat(4) { i ->
        val span = size.width + unit * 6
        val x = (i * 0.31f * span + t * (6 + i * 3).dp.toPx()) % span - unit * 3
        val y = size.height * (0.05f + 0.09f * i)
        listOf(Triple(-1.1f, 0.2f, 0.8f), Triple(0f, -0.2f, 1.15f), Triple(1.1f, 0.15f, 0.85f)).forEach { (dx, dy, r) ->
            val at = Offset(x + dx * unit, y + dy * unit)
            val reach = unit * r * 1.5f
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha * 0.7f), Color.Transparent), at, reach), reach, at)
        }
    }
}

private fun DrawScope.rain(drops: List<Drop>, t: Float, day: Boolean) {
    val color = if (day) Color(0xFF4A63B8) else Color(0xFFAFC3FF)
    drops.forEach {
        val y = (it.y + t * it.speed * 1.1f) % 1f * size.height
        val x = (it.x * size.width * 1.2f - y * 0.15f)
        val length = (10 + it.size * 12).dp.toPx()
        drawLine(color.copy(alpha = 0.25f + it.size * 0.3f), Offset(x, y), Offset(x - length * 0.15f, y + length), 1.4.dp.toPx(), StrokeCap.Round)
    }
}

private fun DrawScope.snow(drops: List<Drop>, t: Float, day: Boolean) {
    val color = if (day) Color(0xFF7C8CC4) else Color.White
    drops.forEach {
        val y = (it.y + t * it.speed * 0.08f) % 1f * size.height
        val x = it.x * size.width + sin(t * it.speed + it.phase) * 16.dp.toPx()
        drawCircle(color.copy(alpha = 0.4f + it.size * 0.4f), (1.2f + it.size * 2.4f).dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.fog(t: Float, day: Boolean) {
    val color = if (day) Color(0xFF9AA0BE) else Color(0xFFC9CCE6)
    repeat(5) { i ->
        val shift = sin(t * 0.15f + i * 1.7f) * size.width * 0.18f
        drawRoundRect(
            color.copy(alpha = 0.09f),
            topLeft = Offset(-size.width * 0.3f + shift, size.height * (0.08f + 0.17f * i)),
            size = Size(size.width * 1.6f, 46.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(23.dp.toPx()),
        )
    }
}

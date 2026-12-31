package com.devakhi.app.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private class Star(val x: Float, val y: Float, val radius: Float, val alpha: Float)

/**
 * The sky behind a screen. [progress] 0 is deep night with stars, 1 is sunrise.
 * A Scaffold on top of it needs containerColor = Color.Transparent.
 */
@Composable
fun SunriseBackground(
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val sky = Dv.colors
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1200), label = "sunrise")
    // A fixed seed: the sky must not reshuffle on every visit.
    val stars = remember {
        val random = Random(7)
        List(56) {
            Star(
                random.nextFloat(),
                random.nextFloat() * 0.55f,
                0.5f + random.nextFloat() * 0.9f,
                0.25f + random.nextFloat() * 0.6f,
            )
        }
    }
    Box(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val base = Brush.verticalGradient(
                    0f to lerp(sky.nightTop, sky.dawnTop, p),
                    0.55f to lerp(sky.nightMiddle, sky.dawnMiddle, p),
                    1f to lerp(sky.nightBottom, sky.dawnBottom, p),
                )
                val center = Offset(size.width / 2f, size.height * (1.12f - 0.14f * p))
                val reach = size.width * (0.7f + 0.4f * p)
                val glow = Brush.radialGradient(
                    listOf(sky.glow.copy(alpha = 0.1f + 0.35f * p), Color.Transparent),
                    center = center,
                    radius = reach.coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawRect(base)
                    drawRect(glow)
                    val fade = 1f - p
                    stars.forEach {
                        drawCircle(
                            sky.star,
                            radius = it.radius.dp.toPx(),
                            center = Offset(it.x * size.width, it.y * size.height),
                            alpha = it.alpha * fade,
                        )
                    }
                }
            },
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

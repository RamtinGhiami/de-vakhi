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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.devakhi.app.core.Sky
import com.devakhi.app.core.Store
import com.devakhi.app.core.Weather

/**
 * The sky behind a screen. [progress] 0 is deep night with stars, 1 is sunrise.
 * A Scaffold on top of it needs containerColor = Color.Transparent.
 */
@Composable
fun SunriseBackground(
    progress: Float,
    modifier: Modifier = Modifier,
    showWeather: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val sky = Dv.colors
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1200), label = "sunrise")
    val state by Store.state.collectAsState()
    val settings = state.settings
    val weather = if (settings.weather && settings.weatherCode >= 0) Weather.sky(settings.weatherCode) else Sky.CLEAR
    val day = !LocalDarkTheme.current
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
                }
            },
    ) {
        if (showWeather) {
            WeatherSky(
                weather, day, sky.star, fade = 1f - p, modifier = Modifier.fillMaxSize(),
                animated = settings.animatedSky && settings.weather,
            )
        }
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
            content()
        }
    }
}

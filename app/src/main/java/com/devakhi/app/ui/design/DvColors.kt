package com.devakhi.app.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** The colors that Material has no slot for. Read them through [Dv.colors]. */
@Immutable
data class DvColors(
    val nightTop: Color,
    val nightMiddle: Color,
    val nightBottom: Color,
    val dawnTop: Color,
    val dawnMiddle: Color,
    val dawnBottom: Color,
    val glass: Color,
    val glassQuiet: Color,
    val hairline: Color,
    val sunStart: Color,
    val sunEnd: Color,
    val onSun: Color,
    val glow: Color,
    val star: Color,
)

// Even the brightest dawn stays dark enough for the light text of the dark theme.
internal val DarkDvColors = DvColors(
    nightTop = Color(0xFF07111D), nightMiddle = Color(0xFF0A1624), nightBottom = Color(0xFF102336),
    dawnTop = Color(0xFF0B1929), dawnMiddle = Color(0xFF162A3D), dawnBottom = Color(0xFF342C2A),
    glass = Color(0xF5122334), glassQuiet = Color(0xC0101E2D), hairline = Color(0x1FFFFFFF),
    sunStart = Color(0xFFF6CA98), sunEnd = Color(0xFFDFA365), onSun = Color(0xFF301C0B),
    glow = Color(0xFFB37646), star = Color(0xFFDDE4F2),
)

internal val LightDvColors = DvColors(
    nightTop = Color(0xFFE9EDF2), nightMiddle = Color(0xFFF1F3F6), nightBottom = Color(0xFFF5F6F8),
    dawnTop = Color(0xFFE3EAF4), dawnMiddle = Color(0xFFEFF1F5), dawnBottom = Color(0xFFF4EFE8),
    glass = Color(0xF2FFFFFF), glassQuiet = Color(0x99FFFFFF), hairline = Color(0x1F1B2740),
    sunStart = Color(0xFF804215), sunEnd = Color(0xFF914F1D), onSun = Color.White,
    glow = Color(0xFFD9C3A0), star = Color(0x00FFFFFF),
)

/** Whether the app (not the phone) is showing its dark theme. */
val LocalDarkTheme = staticCompositionLocalOf { true }

internal val LocalDvColors = staticCompositionLocalOf { DarkDvColors }

object Dv {
    val colors: DvColors
        @Composable @ReadOnlyComposable get() = LocalDvColors.current

    /** The sunrise gradient, for whatever matters most on a screen. */
    val sun: Brush
        @Composable @ReadOnlyComposable get() =
            Brush.horizontalGradient(listOf(LocalDvColors.current.sunStart, LocalDvColors.current.sunEnd))
}

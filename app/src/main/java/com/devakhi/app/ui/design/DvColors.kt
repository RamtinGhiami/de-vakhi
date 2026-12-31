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
    nightTop = Color(0xFF070818), nightMiddle = Color(0xFF0E1029), nightBottom = Color(0xFF1B1A40),
    dawnTop = Color(0xFF1B1C4A), dawnMiddle = Color(0xFF4A2B5C), dawnBottom = Color(0xFF7C3732),
    glass = Color(0xB3222650), glassQuiet = Color(0x66191C3A), hairline = Color(0x24FFFFFF),
    sunStart = Color(0xFFFFC271), sunEnd = Color(0xFFFF8964), onSun = Color(0xFF2B1000),
    glow = Color(0xFFFF8A4C), star = Color(0xFFE9E6FF),
)

internal val LightDvColors = DvColors(
    nightTop = Color(0xFFDDDDF8), nightMiddle = Color(0xFFEDE9F8), nightBottom = Color(0xFFFCF7F5),
    dawnTop = Color(0xFFE6E2FB), dawnMiddle = Color(0xFFFFE3DA), dawnBottom = Color(0xFFFFD5AB),
    glass = Color(0xD9FFFFFF), glassQuiet = Color(0x73FFFFFF), hairline = Color(0x1F3A2F6B),
    sunStart = Color(0xFFA84A0C), sunEnd = Color(0xFFAE3540), onSun = Color.White,
    glow = Color(0xFFFFA25C), star = Color(0x00FFFFFF),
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

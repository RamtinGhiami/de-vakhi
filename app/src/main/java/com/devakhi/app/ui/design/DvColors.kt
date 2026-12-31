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
    nightTop = Color(0xFF0A0D12), nightMiddle = Color(0xFF0E1116), nightBottom = Color(0xFF131A24),
    dawnTop = Color(0xFF121A28), dawnMiddle = Color(0xFF1C2638), dawnBottom = Color(0xFF34313A),
    glass = Color(0xE6191F28), glassQuiet = Color(0x80151A22), hairline = Color(0x1FFFFFFF),
    sunStart = Color(0xFFA9C1EE), sunEnd = Color(0xFF8FAAE0), onSun = Color(0xFF0C1B36),
    glow = Color(0xFF7A8FC0), star = Color(0xFFDDE4F2),
)

internal val LightDvColors = DvColors(
    nightTop = Color(0xFFE9EDF2), nightMiddle = Color(0xFFF1F3F6), nightBottom = Color(0xFFF5F6F8),
    dawnTop = Color(0xFFE3EAF4), dawnMiddle = Color(0xFFEFF1F5), dawnBottom = Color(0xFFF4EFE8),
    glass = Color(0xF2FFFFFF), glassQuiet = Color(0x99FFFFFF), hairline = Color(0x1F1B2740),
    sunStart = Color(0xFF27476F), sunEnd = Color(0xFF355A87), onSun = Color.White,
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

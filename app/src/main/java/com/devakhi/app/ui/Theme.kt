package com.devakhi.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devakhi.app.R
import com.devakhi.app.core.ThemeMode
import com.devakhi.app.ui.design.DarkDvColors
import com.devakhi.app.ui.design.LightDvColors
import com.devakhi.app.ui.design.LocalDarkTheme
import com.devakhi.app.ui.design.LocalDvColors

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/** Graphite and steel blue: calm, with color only where it means something. */
private val Dark = darkColorScheme(
    primary = Color(0xFF9DB7E8), onPrimary = Color(0xFF0C1B36),
    primaryContainer = Color(0xFF253552), onPrimaryContainer = Color(0xFFD9E4FB),
    secondary = Color(0xFFAEBBCC), onSecondary = Color(0xFF17212E),
    secondaryContainer = Color(0xFF2A3442), onSecondaryContainer = Color(0xFFDCE4EF),
    tertiary = Color(0xFF8FCBB9), onTertiary = Color(0xFF00382C),
    tertiaryContainer = Color(0xFF1D453A), onTertiaryContainer = Color(0xFFC4EBDF),
    background = Color(0xFF0E1116), onBackground = Color(0xFFE9EBEF),
    surface = Color(0xFF0E1116), onSurface = Color(0xFFE9EBEF),
    surfaceVariant = Color(0xFF272D37), onSurfaceVariant = Color(0xFFB3BAC6),
    surfaceContainerLowest = Color(0xFF0A0C10), surfaceContainerLow = Color(0xFF12161D),
    surfaceContainer = Color(0xFF171C24), surfaceContainerHigh = Color(0xFF1D232C),
    surfaceContainerHighest = Color(0xFF282F3A),
    outline = Color(0xFF727B8A), outlineVariant = Color(0xFF323A47),
    error = Color(0xFFFF9C93), onError = Color(0xFF4A0905),
    errorContainer = Color(0xFF5E1F22), onErrorContainer = Color(0xFFFFDAD7),
)

private val Light = lightColorScheme(
    primary = Color(0xFF27476F), onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E3F3), onPrimaryContainer = Color(0xFF0B1D36),
    secondary = Color(0xFF4A5A70), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E7EF), onSecondaryContainer = Color(0xFF17212E),
    tertiary = Color(0xFF0B6654), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCBE9DF), onTertiaryContainer = Color(0xFF002019),
    background = Color(0xFFF5F6F8), onBackground = Color(0xFF171C24),
    surface = Color(0xFFF5F6F8), onSurface = Color(0xFF171C24),
    surfaceVariant = Color(0xFFE4E7EC), onSurfaceVariant = Color(0xFF4B5362),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F2F5),
    surfaceContainer = Color(0xFFEBEDF1), surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE0E4EA),
    outline = Color(0xFF707888), outlineVariant = Color(0xFFD5D9E0),
)

// Vazirmatn needs more line height than Latin fonts, or its dots get cut off.
private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Vazirmatn, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val Type = Typography(
    displayLarge = style(72, 92, FontWeight.Bold),
    displayMedium = style(52, 70, FontWeight.Bold),
    displaySmall = style(40, 56, FontWeight.Bold),
    headlineLarge = style(30, 46, FontWeight.Bold),
    headlineMedium = style(26, 40, FontWeight.Bold),
    headlineSmall = style(22, 36, FontWeight.Bold),
    titleLarge = style(20, 32, FontWeight.Bold),
    titleMedium = style(16, 28, FontWeight.Medium),
    titleSmall = style(14, 24, FontWeight.Medium),
    bodyLarge = style(16, 28, FontWeight.Normal),
    bodyMedium = style(14, 25, FontWeight.Normal),
    bodySmall = style(12, 21, FontWeight.Normal),
    labelLarge = style(15, 24, FontWeight.Medium),
    labelMedium = style(13, 20, FontWeight.Medium),
    labelSmall = style(11, 18, FontWeight.Medium),
)

@Composable
fun DeVakhiTheme(mode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = Type,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(14.dp),
            extraLarge = RoundedCornerShape(20.dp),
        ),
    ) {
        // The app only speaks Persian, whatever the language of the phone.
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl,
            LocalDarkTheme provides dark,
            LocalDvColors provides if (dark) DarkDvColors else LightDvColors,
            content = content,
        )
    }
}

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

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

/** Night turning into morning: indigo behind, sunrise orange for whatever matters. */
private val Dark = darkColorScheme(
    primary = Color(0xFFFF9A3D), onPrimary = Color(0xFF331A00),
    primaryContainer = Color(0xFF4A2C10), onPrimaryContainer = Color(0xFFFFDDBE),
    secondary = Color(0xFF9FA8FF), onSecondary = Color(0xFF14194A),
    secondaryContainer = Color(0xFF2A2F5E), onSecondaryContainer = Color(0xFFDFE1FF),
    tertiary = Color(0xFF6FDCB5), onTertiary = Color(0xFF00382A),
    tertiaryContainer = Color(0xFF144D3C), onTertiaryContainer = Color(0xFFB8F5DF),
    background = Color(0xFF0E1022), onBackground = Color(0xFFECEBF7),
    surface = Color(0xFF0E1022), onSurface = Color(0xFFECEBF7),
    surfaceVariant = Color(0xFF242849), onSurfaceVariant = Color(0xFFB4B6D3),
    surfaceContainerLowest = Color(0xFF0A0C1A), surfaceContainerLow = Color(0xFF14172E),
    surfaceContainer = Color(0xFF191D38), surfaceContainerHigh = Color(0xFF212545),
    surfaceContainerHighest = Color(0xFF2A2F54),
    outline = Color(0xFF6C7099), outlineVariant = Color(0xFF343960),
    error = Color(0xFFFF8A80), onError = Color(0xFF4A0905),
    errorContainer = Color(0xFF5C1A17), onErrorContainer = Color(0xFFFFDAD6),
)

private val Light = lightColorScheme(
    primary = Color(0xFFB4530A), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDC2), onPrimaryContainer = Color(0xFF3A1800),
    secondary = Color(0xFF4A53A8), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E2FF), onSecondaryContainer = Color(0xFF101654),
    tertiary = Color(0xFF0C6B52), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB8F1DC), onTertiaryContainer = Color(0xFF002117),
    background = Color(0xFFFBF8FF), onBackground = Color(0xFF1B1B2B),
    surface = Color(0xFFFBF8FF), onSurface = Color(0xFF1B1B2B),
    surfaceVariant = Color(0xFFE6E4F3), onSurfaceVariant = Color(0xFF4B4B62),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F2FC),
    surfaceContainer = Color(0xFFEFECF8), surfaceContainerHigh = Color(0xFFE9E6F4),
    surfaceContainerHighest = Color(0xFFE2DFEF),
    outline = Color(0xFF7A7990), outlineVariant = Color(0xFFCBC9DC),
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
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(32.dp),
        ),
    ) {
        // The app only speaks Persian, whatever the language of the phone.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}

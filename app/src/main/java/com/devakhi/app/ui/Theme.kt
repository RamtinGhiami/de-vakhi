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

/** Night turning into morning: indigo behind, sunrise amber for whatever matters. */
private val Dark = darkColorScheme(
    primary = Color(0xFFFFAB66), onPrimary = Color(0xFF301400),
    primaryContainer = Color(0xFF52301F), onPrimaryContainer = Color(0xFFFFDFCB),
    secondary = Color(0xFFB5B2FF), onSecondary = Color(0xFF1C1A55),
    secondaryContainer = Color(0xFF302F66), onSecondaryContainer = Color(0xFFE3E1FF),
    tertiary = Color(0xFF85DCC4), onTertiary = Color(0xFF00382C),
    tertiaryContainer = Color(0xFF164C40), onTertiaryContainer = Color(0xFFBDF4E3),
    background = Color(0xFF0B0D1F), onBackground = Color(0xFFF1EEFA),
    surface = Color(0xFF0B0D1F), onSurface = Color(0xFFF1EEFA),
    surfaceVariant = Color(0xFF272A4D), onSurfaceVariant = Color(0xFFC0BEDB),
    surfaceContainerLowest = Color(0xFF080918), surfaceContainerLow = Color(0xFF12142C),
    surfaceContainer = Color(0xFF181B37), surfaceContainerHigh = Color(0xFF202344),
    surfaceContainerHighest = Color(0xFF2B2F55),
    outline = Color(0xFF7A7BA6), outlineVariant = Color(0xFF363A62),
    error = Color(0xFFFF9C93), onError = Color(0xFF4A0905),
    errorContainer = Color(0xFF5E1F22), onErrorContainer = Color(0xFFFFDAD7),
)

private val Light = lightColorScheme(
    primary = Color(0xFF9E420C), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC6), onPrimaryContainer = Color(0xFF3A1600),
    secondary = Color(0xFF514AA3), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E1FF), onSecondaryContainer = Color(0xFF140E5C),
    tertiary = Color(0xFF0B6654), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB9EFDF), onTertiaryContainer = Color(0xFF002019),
    background = Color(0xFFFCF7F5), onBackground = Color(0xFF1D1A31),
    surface = Color(0xFFFCF7F5), onSurface = Color(0xFF1D1A31),
    surfaceVariant = Color(0xFFEAE5F2), onSurfaceVariant = Color(0xFF4C4865),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8F1F3),
    surfaceContainer = Color(0xFFF3ECF2), surfaceContainerHigh = Color(0xFFEDE6EF),
    surfaceContainerHighest = Color(0xFFE6DFEB),
    outline = Color(0xFF7B7692), outlineVariant = Color(0xFFD3CCDD),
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
            extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(32.dp),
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

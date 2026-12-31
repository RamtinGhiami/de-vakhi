package com.devakhi.app.ring

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

/** Raises the window's brightness over a minute; gives it back to the system when [enabled] ends. */
@Composable
internal fun BrightenWhileRinging(enabled: Boolean, ringingSince: Long) {
    val context = LocalContext.current
    LaunchedEffect(context, enabled, ringingSince) {
        if (!enabled) return@LaunchedEffect
        val window = context.findActivity()?.window ?: return@LaunchedEffect
        // Starting from the current level, so that the screen does not get darker first.
        val current = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 0)
        val from = (current / 255f).coerceIn(0.05f, 1f)
        try {
            while (true) {
                val level = brightnessAt(System.currentTimeMillis() - ringingSince, from)
                window.brightness(level)
                if (level >= 1f) awaitCancellation()
                delay(250)
            }
        } finally {
            window.brightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }
}

private fun Window.brightness(level: Float) {
    attributes = attributes.apply { screenBrightness = level }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

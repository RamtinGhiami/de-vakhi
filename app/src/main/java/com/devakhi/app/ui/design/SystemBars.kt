package com.devakhi.app.ui.design

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/** Makes the status and navigation bar icons follow the app's theme instead of the phone's. */
@Composable
fun AppSystemBars(dark: Boolean = LocalDarkTheme.current) {
    val context = LocalContext.current
    LaunchedEffect(context, dark) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        val bars = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(bars, bars)
    }
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

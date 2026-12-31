package com.devakhi.app.ring

import com.devakhi.app.core.localText

import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.ui.design.Dv
import kotlin.math.ceil
import kotlinx.coroutines.delay

/**
 * Fires after it has been held for [seconds]; letting go starts over. Holding is impossible with a
 * screen reader, so there one tap starts a countdown of the same length and another one cancels it.
 */
@Composable
internal fun HoldButton(
    text: String,
    spokenText: String,
    seconds: Int,
    prominent: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = touchExploration()
    val done by rememberUpdatedState(onDone)
    var active by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val left by remember(seconds) { derivedStateOf { ceil(seconds * (1 - progress)).toInt() } }

    // Timed by the clock and not by an animation, which would end at once with animations turned off.
    LaunchedEffect(active) {
        progress = 0f
        if (!active) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        while (progress < 1f) {
            delay(50)
            progress = ((SystemClock.elapsedRealtime() - start) / (seconds * 1000f)).coerceAtMost(1f)
        }
        active = false
        done()
    }

    val colors = MaterialTheme.colorScheme
    val sky = Dv.colors
    // Translucent, because the label lies across the filled and the empty part.
    val fill = if (prominent) sky.sunStart.copy(alpha = 0.4f) else colors.error.copy(alpha = 0.3f)
    val edge = if (prominent) sky.sunStart else sky.hairline
    val input = if (spoken) {
        Modifier
            .clickable(role = Role.Button) { active = !active }
            .semantics { liveRegion = LiveRegionMode.Polite }
    } else {
        // For Switch Access and keyboards, which cannot hold: they start and cancel the countdown.
        val keys = Modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    active = !active
                    true
                }
            }
            .onKeyEvent {
                val press = it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.DirectionCenter
                if (press && it.type == KeyEventType.KeyUp) active = !active
                press
            }
            .focusable()
        keys.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                active = true
                try {
                    // Consumed, so that a drifting finger does not scroll the page and end the hold.
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                } finally {
                    active = false
                }
            }
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(CircleShape)
            .background(sky.glass)
            .border(1.dp, edge, CircleShape)
            .drawBehind {
                // The app is always right to left, so the bar fills from the right.
                val width = size.width * progress
                drawRect(fill, Offset(size.width - width, 0f), Size(width, size.height))
            }
            .then(input)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when {
                !active -> if (spoken) spokenText else text
                // Without the running number, which a screen reader would read out every second.
                spoken -> localText("شمارش شروع شد، ${Fa.num(seconds)} ثانیه. برای لغو دوباره بزن", "Countdown: ${Fa.num(seconds)} seconds. Tap again to cancel")
                else -> localText("ول نکن… ${Fa.num(left)}", "Keep holding… ${Fa.num(left)}")
            },
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun touchExploration(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager.addTouchExplorationStateChangeListener(listener)
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

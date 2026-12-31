package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devakhi.app.core.Alarm
import com.devakhi.app.core.Fa
import com.devakhi.app.core.NextRing
import com.devakhi.app.ui.design.GlassCard
import kotlinx.coroutines.launch
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
internal fun EditorTimeCard(draft: Alarm, update: EditorUpdate) {
    var typing by rememberSaveable { mutableStateOf(false) }
    val now = rememberNow(draft)
    val next = NextRing.of(draft.copy(enabled = true, skipUntil = 0), now, ZoneId.systemDefault())
    GlassCard {
        EditorWheels(
            draft.hour,
            draft.minute,
            onType = { typing = true },
            onHour = { hour -> update { it.copy(hour = hour) } },
            onMinute = { minute -> update { it.copy(minute = minute) } },
        )
        Text(
            if (next != null) "${dayWord(next, now)}، ${remaining(next - now)}" else localText("این تاریخ و ساعت گذشته", "Time is in the past"),
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge,
            color = if (next != null) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.error
            },
            textAlign = TextAlign.Center,
        )
    }
    if (typing) {
        EditorTimeDialog(
            hour = draft.hour,
            minute = draft.minute,
            onDone = { hour, minute ->
                typing = false
                update { it.copy(hour = hour, minute = minute) }
            },
            onDismiss = { typing = false },
        )
    }
}

@Composable
internal fun EditorWheels(
    hour: Int,
    minute: Int,
    onType: () -> Unit,
    onHour: (Int) -> Unit,
    onMinute: (Int) -> Unit,
) {
    // A clock reads hour:minute from left to right in Persian, too.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorWheel(hour, 24, localText("ساعت", "Hour"), onType, onHour)
            Text(":", Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.displayMedium)
            EditorWheel(minute, 60, localText("دقیقه", "Minute"), onType, onMinute)
        }
    }
}

/** How often the numbers repeat, so that the wheel seems to have no end. */
private const val WHEEL_TURNS = 400

@Composable
private fun EditorWheel(value: Int, count: Int, name: String, onType: () -> Unit, onValue: (Int) -> Unit) {
    val style = MaterialTheme.typography.displayMedium
    val density = LocalDensity.current
    // Derived from the text size, or a large font would be cut off.
    val rowHeight = with(density) { style.lineHeight.toDp() }
    val rowPixels = with(density) { rowHeight.toPx() }
    val width = with(density) { 88.sp.toDp() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = count * (WHEEL_TURNS / 2) + value)
    val scope = rememberCoroutineScope()
    // The padding is one row, so the first item after it is the one in the middle.
    val centre by remember(list, rowPixels) {
        derivedStateOf {
            list.firstVisibleItemIndex + if (list.firstVisibleItemScrollOffset > rowPixels / 2) 1 else 0
        }
    }
    val report by rememberUpdatedState(onValue)
    LaunchedEffect(list, rowPixels) {
        // Reported while it still moves: saving in the middle of a fling must keep what is shown.
        snapshotFlow { centre % count }.collect { report(it) }
    }
    LaunchedEffect(value) {
        if (!list.isScrollInProgress && centre % count != value) {
            list.scrollToItem(centre - centre % count + value)
        }
    }
    Box(
        Modifier.width(width).height(rowHeight * 3).clearAndSetSemantics {
            contentDescription = name
            stateDescription = Fa.num(value)
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..(count - 1).toFloat(), count - 2)
            setProgress { target ->
                onValue(target.roundToInt().coerceIn(0, count - 1))
                true
            }
            onClick(label = localText("نوشتن ساعت", "Enter time")) {
                onType()
                true
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth().height(rowHeight)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.medium),
        )
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(vertical = rowHeight),
            flingBehavior = rememberSnapFlingBehavior(list),
        ) {
            items(count * WHEEL_TURNS) { index ->
                val selected = index == centre
                Text(
                    Fa.digits((index % count).toString().padStart(2, '0')),
                    Modifier.fillMaxWidth().height(rowHeight).clickable(interactionSource = null, indication = null) {
                        if (selected) onType() else scope.launch { list.animateScrollToItem(index) }
                    },
                    style = style,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun EditorTimeDialog(hour: Int, minute: Int, onDone: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var hourText by rememberSaveable { mutableStateOf(Fa.num(hour)) }
    var minuteText by rememberSaveable { mutableStateOf(Fa.num(minute)) }
    val newHour = Fa.latin(hourText).toIntOrNull()?.takeIf { it in 0..23 }
    val newMinute = Fa.latin(minuteText).toIntOrNull()?.takeIf { it in 0..59 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localText("چه ساعتی؟", "Set time"), style = MaterialTheme.typography.titleLarge) },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorNumberField(hourText, localText("ساعت", "Hour"), newHour == null, Modifier.weight(1f)) { hourText = it }
                    EditorNumberField(minuteText, localText("دقیقه", "Minute"), newMinute == null, Modifier.weight(1f)) { minuteText = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (newHour != null && newMinute != null) onDone(newHour, newMinute) },
                enabled = newHour != null && newMinute != null,
            ) { Text(localText("همینه", "OK")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(localText("بی‌خیال", "Cancel")) } },
    )
}

@Composable
private fun EditorNumberField(
    text: String,
    label: String,
    wrong: Boolean,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = text,
        onValueChange = { typed -> onChange(Fa.digits(Fa.latin(typed).filter { it in '0'..'9' }.take(2))) },
        modifier = modifier,
        textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
        label = { Text(label) },
        isError = wrong,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
    )
}

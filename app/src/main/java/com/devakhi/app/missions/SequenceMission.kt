package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import kotlinx.coroutines.delay
import kotlin.random.Random

private val padColors = listOf(Color(0xFFFF5D5D), Color(0xFF4CD97B), Color(0xFF4C9BFF), Color(0xFFFFD34C))
private val padNames get() = listOf(localText("قرمز", "Red"), localText("سبز", "Green"), localText("آبی", "Blue"), localText("زرد", "Yellow"))

@Composable
internal fun SequenceMission(config: MissionConfig, scope: MissionScope, room: Dp) {
    // Counts every sequence shown, also the failed ones.
    var index by remember { mutableIntStateOf(0) }
    var solved by remember { mutableIntStateOf(0) }
    var showing by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var lit by remember { mutableIntStateOf(-1) }
    var reached by remember { mutableIntStateOf(0) }
    var taps by remember { mutableIntStateOf(0) }
    val sequence = remember(index) { Boards.sequence(config.difficulty, Random(scope.seed + index)) }

    LaunchedEffect(index) {
        showing = true
        reached = 0
        lit = -1
        delay(if (failed) 1200 else 800)
        failed = false
        for (pad in sequence) {
            lit = pad
            delay(450)
            // The dark gap keeps two equal colours apart.
            lit = -1
            delay(220)
        }
        showing = false
    }
    // Lights the pad that was just tapped for a moment.
    LaunchedEffect(taps) {
        if (taps > 0 && !showing) {
            delay(200)
            lit = -1
        }
    }

    fun tap(pad: Int) {
        if (showing) return
        scope.onActivity()
        lit = pad
        taps++
        if (pad != sequence[reached]) {
            failed = true
            showing = true
            index++
            return
        }
        reached++
        if (reached == sequence.size) {
            showing = true
            solved++
            if (solved >= config.count) scope.onDone() else index++
        }
    }

    RoundHeader(localText("دور", "Round"), solved, config.count)
    Hint(
        when {
            failed -> localText("قاطی شد! یه ترتیب تازه ببین", "Try a new sequence")
            showing -> localText("خوب نگاه کن", "Watch closely")
            else -> localText("حالا تو بزن، ${Fa.num(sequence.size - reached)} تا مونده", "Your turn. Remaining: ${Fa.num(sequence.size - reached)}")
        },
        warning = failed,
    )
    Column(
        Modifier.widthIn(max = (room - 140.dp).coerceIn(200.dp, 340.dp)).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (row in 0..1) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (column in 0..1) {
                    val pad = row * 2 + column
                    val color by animateColorAsState(
                        if (lit == pad) padColors[pad] else padColors[pad].copy(alpha = 0.3f),
                        tween(80),
                        label = "pad",
                    )
                    Surface(
                        onClick = { tap(pad) },
                        shape = MaterialTheme.shapes.large,
                        color = color,
                        modifier = Modifier.weight(1f).aspectRatio(1f).semantics {
                            contentDescription = padNames[pad]
                            stateDescription = if (lit == pad) localText("روشن", "On") else localText("خاموش", "Off")
                        },
                    ) {}
                }
            }
        }
    }
}

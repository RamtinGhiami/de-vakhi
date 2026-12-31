package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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

private enum class MemoryPhase { READY, SHOW, PLAY, WRONG, RIGHT }

@Composable
internal fun MemoryMission(config: MissionConfig, scope: MissionScope, room: Dp) {
    // Counts every pattern shown, also the failed ones.
    var index by remember { mutableIntStateOf(0) }
    var solved by remember { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf(MemoryPhase.READY) }
    var found by remember { mutableStateOf(emptySet<Int>()) }
    var mistake by remember { mutableIntStateOf(-1) }
    val pattern = remember(index) { Boards.memory(config.difficulty, Random(scope.seed + index)) }

    fun next() {
        found = emptySet()
        mistake = -1
        index++
        phase = MemoryPhase.READY
    }

    LaunchedEffect(index, phase) {
        when (phase) {
            MemoryPhase.READY -> {
                delay(700)
                phase = MemoryPhase.SHOW
            }
            MemoryPhase.SHOW -> {
                delay(1000L + 250L * pattern.size)
                phase = MemoryPhase.PLAY
            }
            MemoryPhase.PLAY -> Unit
            MemoryPhase.WRONG -> {
                delay(1400)
                next()
            }
            MemoryPhase.RIGHT -> {
                delay(500)
                next()
            }
        }
    }

    RoundHeader(localText("دور", "Round"), solved, config.count)
    Hint(
        when (phase) {
            MemoryPhase.READY -> localText("حواست جمع باشه", "Focus")
            MemoryPhase.SHOW -> localText("خونه‌های روشن رو به خاطر بسپار", "Memorize the lit tiles")
            MemoryPhase.PLAY -> localText("حالا همون خونه‌ها رو بزن، ${Fa.num(pattern.size - found.size)} تا مونده", "Tap those tiles. Remaining: ${Fa.num(pattern.size - found.size)}")
            MemoryPhase.WRONG -> localText("این نبود! یه الگوی تازه بگیر", "Try a new pattern")
            MemoryPhase.RIGHT -> localText("آفرین!", "Well done!")
        },
        warning = phase == MemoryPhase.WRONG,
    )
    Board(Boards.side(config.difficulty), room) { tile ->
        val lit = tile in found || (tile in pattern && (phase == MemoryPhase.SHOW || phase == MemoryPhase.WRONG))
        val colors = MaterialTheme.colorScheme
        Tile(
            color = when {
                tile == mistake -> colors.error
                lit -> colors.primary
                else -> colors.surfaceContainerHigh
            },
            description = localText("خونهٔ ${Fa.num(tile + 1)}", "Tile ${Fa.num(tile + 1)}"),
            state = if (lit) localText("روشن", "On") else localText("خاموش", "Off"),
            onClick = {
                if (phase == MemoryPhase.PLAY && tile !in found) {
                    scope.onActivity()
                    if (tile !in pattern) {
                        mistake = tile
                        phase = MemoryPhase.WRONG
                    } else {
                        found = found + tile
                        if (found.size == pattern.size) {
                            solved++
                            if (solved >= config.count) scope.onDone() else phase = MemoryPhase.RIGHT
                        }
                    }
                }
            },
        )
    }
}

@Composable
internal fun OrderMission(config: MissionConfig, scope: MissionScope, room: Dp) {
    var round by remember { mutableIntStateOf(0) }
    var reached by remember { mutableIntStateOf(0) }
    var mistake by remember { mutableIntStateOf(0) }
    val numbers = remember(round) { Boards.order(config.difficulty, Random(scope.seed + round)) }

    RoundHeader(localText("دور", "Round"), round, config.count)
    Hint(
        if (mistake > 0) localText("قاطی شد! از اول بزن", "Start again") else localText("از کوچیک به بزرگ بزن", "Tap in ascending order"),
        warning = mistake > 0,
    )
    Board(Boards.side(config.difficulty), room) { tile ->
        val number = numbers[tile]
        val colors = MaterialTheme.colorScheme
        Tile(
            color = when {
                number == mistake -> colors.errorContainer
                number <= reached -> colors.primaryContainer
                else -> colors.surfaceContainerHigh
            },
            description = null,
            state = if (number <= reached) localText("زده شده", "Tapped") else null,
            onClick = {
                if (number > reached) {
                    scope.onActivity()
                    if (number != reached + 1) {
                        mistake = number
                        reached = 0
                    } else {
                        mistake = 0
                        reached = number
                        if (reached == numbers.size) {
                            if (round + 1 >= config.count) {
                                scope.onDone()
                            } else {
                                round++
                                reached = 0
                            }
                        }
                    }
                }
            },
        ) {
            Text(Fa.num(number), style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        }
    }
}

/** A square of [side]×[side] tiles that also fits when the screen is low. */
@Composable
private fun Board(side: Int, room: Dp, tile: @Composable (Int) -> Unit) {
    val gap = 6.dp
    // Header and hint take about 120 dp; below this width the tiles would be smaller than 48 dp.
    val smallest = 48.dp * side + gap * (side - 1)
    val width = (room - 120.dp).coerceIn(smallest, 360.dp)
    Column(Modifier.widthIn(max = width).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        repeat(side) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(side) { column ->
                    Box(Modifier.weight(1f).aspectRatio(1f)) { tile(row * side + column) }
                }
            }
        }
    }
}

@Composable
private fun Tile(
    color: Color,
    description: String?,
    state: String?,
    onClick: () -> Unit,
    content: @Composable () -> Unit = {},
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = color,
        modifier = Modifier.fillMaxSize().semantics {
            if (description != null) contentDescription = description
            if (state != null) stateDescription = state
        },
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

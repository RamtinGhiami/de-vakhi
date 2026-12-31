package com.devakhi.app.missions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.devakhi.app.R
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import kotlin.random.Random

private const val TRIES = 3
private const val MAX_DIGITS = 4

@Composable
internal fun MathMission(config: MissionConfig, scope: MissionScope, room: Dp) {
    // Counts every problem shown, also the ones given up, so that none of them comes back.
    var index by remember { mutableIntStateOf(0) }
    var solved by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableIntStateOf(0) }
    var entry by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    val problem = remember(index) { MathProblems.generate(config.difficulty, Random(scope.seed + index)) }

    fun submit() {
        val answer = entry.toIntOrNull() ?: return
        entry = ""
        if (answer == problem.answer) {
            solved++
            wrong = 0
            if (solved >= config.count) {
                scope.onDone()
            } else {
                index++
                hint = "آفرین! بعدی"
            }
            return
        }
        wrong++
        if (wrong >= TRIES) {
            wrong = 0
            index++
            hint = "عیب نداره، یکی دیگه رو امتحان کن"
        } else {
            hint = "نه، یه بار دیگه حساب کن"
        }
    }

    RoundHeader("مسئلهٔ", solved, config.count)
    Text(
        Fa.digits(problem.expression),
        style = MaterialTheme.typography.displaySmall.copy(textDirection = TextDirection.Ltr),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
    ) {
        Box(Modifier.heightIn(min = 60.dp), contentAlignment = Alignment.Center) {
            // The advice only appears while nothing is typed, so it can share the answer's place.
            if (entry.isEmpty()) {
                Hint(hint.ifEmpty { "جواب چنده؟" }, warning = wrong > 0)
            } else {
                Text(Fa.digits(entry), style = MaterialTheme.typography.headlineLarge)
            }
        }
    }
    Keypad(
        // Everything else, the gaps between the keys included, takes about 236 dp.
        keyHeight = ((room - 236.dp) / 4).coerceIn(48.dp, 64.dp),
        canSubmit = entry.isNotEmpty(),
        onDigit = {
            if (entry.length < MAX_DIGITS) {
                scope.onActivity()
                entry += it
            }
        },
        onDelete = {
            if (entry.isNotEmpty()) scope.onActivity()
            entry = entry.dropLast(1)
        },
        onSubmit = {
            if (entry.isNotEmpty()) scope.onActivity()
            submit()
        },
    )
}

@Composable
private fun Keypad(
    keyHeight: Dp,
    canSubmit: Boolean,
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier.widthIn(max = 360.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (first in listOf(1, 4, 7)) {
                KeyRow {
                    for (digit in first..first + 2) DigitKey(digit, keyHeight, onDigit)
                }
            }
            KeyRow {
                Key(keyHeight, colors.surfaceContainerHigh, onDelete) {
                    Icon(painterResource(R.drawable.ic_mission_backspace), contentDescription = "پاک کن")
                }
                DigitKey(0, keyHeight, onDigit)
                Key(keyHeight, if (canSubmit) colors.primary else colors.surfaceContainerHigh, onSubmit) {
                    Icon(Icons.Default.Check, contentDescription = "ثبت جواب")
                }
            }
        }
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun RowScope.DigitKey(digit: Int, height: Dp, onDigit: (Int) -> Unit) =
    Key(height, MaterialTheme.colorScheme.surfaceContainer, { onDigit(digit) }) {
        Text(Fa.num(digit), style = MaterialTheme.typography.headlineMedium)
    }

@Composable
private fun RowScope.Key(height: Dp, color: Color, onClick: () -> Unit, content: @Composable () -> Unit) =
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = color,
        modifier = Modifier.weight(1f).height(height),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) { content() }
    }

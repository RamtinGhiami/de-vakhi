package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.devakhi.app.R
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.ui.design.Dv
import com.devakhi.app.ui.design.GlassCard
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
    var negative by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    val problem = remember(index) { MathProblems.generate(config.difficulty, Random(scope.seed + index)) }

    fun next(message: String) {
        entry = ""
        negative = false
        wrong = 0
        index++
        hint = message
    }

    fun submit() {
        val size = entry.toIntOrNull() ?: return
        val answer = if (negative) -size else size
        entry = ""
        negative = false
        if (answer == problem.answer) {
            solved++
            if (solved >= config.count) scope.onDone() else next(localText("آفرین! بعدی", "Correct! Next"))
            return
        }
        wrong++
        if (wrong >= TRIES) {
            next(localText("عیب نداره، یکی دیگه رو امتحان کن", "Try a different problem"))
        } else {
            hint = localText("نه، یه بار دیگه حساب کن", "Try again")
        }
    }

    RoundHeader(localText("مسئلهٔ", "Problem"), solved, config.count)
    GlassCard {
        val prompt = problem.prompt
        if (prompt == null) {
            Text(
                Fa.digits(problem.expression),
                style = MaterialTheme.typography.displaySmall.copy(textDirection = TextDirection.Ltr),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                prompt.question(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            MathFormula(prompt)
        }
    }
    Hint(hint, warning = wrong > 0)
    Row(
        Modifier.widthIn(max = 360.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = Dv.colors.glassQuiet,
            modifier = Modifier.weight(1f),
        ) {
            Box(Modifier.heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                if (entry.isEmpty() && !negative) {
                    Text(
                        localText("جواب؟", "Answer"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.outline,
                    )
                } else {
                    Text(
                        (if (negative) "−" else "") + Fa.digits(entry),
                        style = MaterialTheme.typography.headlineLarge.copy(textDirection = TextDirection.Ltr),
                    )
                }
            }
        }
        IconButton(
            onClick = {
                if (entry.isNotEmpty()) {
                    scope.onActivity()
                    entry = entry.dropLast(1)
                } else {
                    negative = false
                }
            },
            modifier = Modifier.size(56.dp),
        ) {
            Icon(painterResource(R.drawable.ic_mission_backspace), contentDescription = localText("پاک کن", "Delete"))
        }
    }
    Keypad(
        // Everything else, the gaps included, takes about 340 dp; the mission scrolls if that is not enough.
        keyHeight = ((room - 340.dp) / 4).coerceIn(48.dp, 64.dp),
        canSubmit = entry.isNotEmpty(),
        onDigit = {
            if (entry.length < MAX_DIGITS) {
                scope.onActivity()
                entry += it
            }
        },
        onSign = { negative = !negative },
        onSubmit = {
            if (entry.isNotEmpty()) scope.onActivity()
            submit()
        },
    )
    // No onActivity: skipping around must not keep the alarm quiet.
    TextButton(onClick = { next("") }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(localText("یه سؤال دیگه", "Another question"))
    }
}

@Composable
private fun Keypad(
    keyHeight: Dp,
    canSubmit: Boolean,
    onDigit: (Int) -> Unit,
    onSign: () -> Unit,
    onSubmit: () -> Unit,
) {
    val glass = Dv.colors.glass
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
                Key(keyHeight, glass, onSign) {
                    Text(
                        "±",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { contentDescription = localText("منفی یا مثبت", "Change sign") },
                    )
                }
                DigitKey(0, keyHeight, onDigit)
                Key(keyHeight, if (canSubmit) MaterialTheme.colorScheme.primary else glass, onSubmit) {
                    Icon(Icons.Default.Check, contentDescription = localText("ثبت جواب", "Submit"))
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
    Key(height, Dv.colors.glass, { onDigit(digit) }) {
        Text(Fa.num(digit), style = MaterialTheme.typography.headlineMedium)
    }

@Composable
private fun RowScope.Key(height: Dp, color: Color, onClick: () -> Unit, content: @Composable () -> Unit) =
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = color,
        contentColor = if (color == MaterialTheme.colorScheme.primary) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.weight(1f).height(height),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) { content() }
    }

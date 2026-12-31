package com.devakhi.app.missions

import com.devakhi.app.core.localText

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.devakhi.app.core.Fa

/** What has to be found, in words. */
internal fun MathPrompt.question(): String = when (this) {
    is MathPrompt.Integral -> localText("حاصل انتگرال چنده؟", "Evaluate the integral")
    is MathPrompt.Derivative -> localText("مشتق تو این نقطه چنده؟", "Find the derivative at this point")
    is MathPrompt.Limit -> localText("حد چنده؟", "Find the limit")
    is MathPrompt.Determinant -> localText("دترمینان ماتریس چنده؟", "Find the determinant")
    is MathPrompt.Linear -> localText("حاصل x + y چنده؟", "Find x + y")
    is MathPrompt.Quadratic -> localText("ریشهٔ بزرگ‌تر کدومه؟", "Find the larger root")
    is MathPrompt.Sum -> localText("مجموع چنده؟", "Find the sum")
}

/** Persian digits, and whatever follows a `^` raised. */
private fun math(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        if (text[i] == '^' && i + 1 < text.length) {
            withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.65.em)) {
                append(Fa.digits(text[i + 1].toString()))
            }
            i += 2
        } else {
            append(Fa.digits(text[i].toString()))
            i++
        }
    }
}

/** The formula of a question, left to right, made smaller if the screen is too narrow for it. */
@Composable
internal fun MathFormula(prompt: MathPrompt, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.shrinkToFit()) { Formula(prompt) }
        }
    }
}

private fun Modifier.shrinkToFit() = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints())
    val scale = if (constraints.hasBoundedWidth && placeable.width > constraints.maxWidth) {
        constraints.maxWidth.toFloat() / placeable.width
    } else {
        1f
    }
    layout((placeable.width * scale).toInt(), (placeable.height * scale).toInt()) {
        placeable.placeWithLayer(0, 0) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0f)
        }
    }
}

@Composable
private fun Formula(prompt: MathPrompt) {
    when (prompt) {
        is MathPrompt.Integral -> Line {
            Big(signed(prompt.from), signed(prompt.to)) { IntegralSign() }
            Part("(${polynomial(prompt.poly)}) dx")
        }
        is MathPrompt.Derivative -> Lines {
            Part("f(x) = ${polynomial(prompt.poly)}")
            Part("f′(${signed(prompt.at)}) = ?")
        }
        is MathPrompt.Limit -> Line {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Part("lim")
                Part("x → ${signed(prompt.at)}", MaterialTheme.typography.titleSmall)
            }
            Fraction(polynomial(prompt.poly), polynomial(listOf(-prompt.at, 1)))
        }
        is MathPrompt.Determinant -> Matrix(prompt.rows)
        is MathPrompt.Linear -> Lines {
            Part("${linearSide(prompt.a, prompt.b)} = ${signed(prompt.e)}")
            Part("${linearSide(prompt.c, prompt.d)} = ${signed(prompt.f)}")
        }
        is MathPrompt.Quadratic -> Part("${polynomial(listOf(prompt.c, prompt.b, 1))} = 0")
        is MathPrompt.Sum -> Line {
            Big("k = ${signed(prompt.from)}", signed(prompt.to)) { SumSign() }
            Part("(${polynomial(prompt.poly, "k")})")
        }
    }
}

@Composable
private fun Part(text: String, style: TextStyle = MaterialTheme.typography.headlineMedium) {
    Text(math(text), style = style.copy(textDirection = TextDirection.Ltr), maxLines = 1, softWrap = false)
}

@Composable
private fun Line(content: @Composable () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }

@Composable
private fun Lines(content: @Composable () -> Unit) =
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        content()
    }

/** A sign with its bounds above and below. */
@Composable
private fun Big(lower: String, upper: String, sign: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Part(upper, MaterialTheme.typography.titleMedium)
        sign()
        Part(lower, MaterialTheme.typography.titleMedium)
    }
}

// Drawn by hand: the app's font may not have these signs.
@Composable
private fun IntegralSign() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(width = 24.dp, height = 56.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.9f, h * 0.1f)
            cubicTo(w * 0.4f, -h * 0.08f, w * 0.55f, h * 0.35f, w * 0.5f, h * 0.5f)
            cubicTo(w * 0.45f, h * 0.65f, w * 0.6f, h * 1.08f, w * 0.1f, h * 0.9f)
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun SumSign() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(width = 34.dp, height = 44.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.9f, h * 0.2f)
            lineTo(w * 0.9f, h * 0.08f)
            lineTo(w * 0.1f, h * 0.08f)
            lineTo(w * 0.55f, h * 0.5f)
            lineTo(w * 0.1f, h * 0.92f)
            lineTo(w * 0.9f, h * 0.92f)
            lineTo(w * 0.9f, h * 0.8f)
        }
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Fraction(top: String, bottom: String) {
    Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
        Part(top)
        Box(Modifier.fillMaxWidth().height(2.dp).background(LocalContentColor.current))
        Part(bottom)
    }
}

/** A determinant: numbers between two upright bars. */
@Composable
private fun Matrix(rows: List<List<Int>>) {
    val color = LocalContentColor.current
    Row(
        Modifier
            .drawBehind {
                val stroke = 2.5.dp.toPx()
                for (x in listOf(stroke / 2, size.width - stroke / 2)) {
                    drawLine(color, Offset(x, 0f), Offset(x, size.height), stroke)
                }
            }
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        for (column in rows.indices) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                for (row in rows) {
                    Text(
                        Fa.digits(signed(row[column])),
                        style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

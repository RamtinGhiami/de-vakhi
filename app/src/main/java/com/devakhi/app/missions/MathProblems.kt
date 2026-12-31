package com.devakhi.app.missions

import kotlin.math.abs
import kotlin.random.Random

/**
 * For levels 1 and 2 [expression] is what is shown: Latin digits and the signs `+`, `−` and `×`,
 * with spaces around the signs. Level 3 has a [prompt] that is drawn as a formula instead.
 */
data class MathProblem(val expression: String, val answer: Int, val prompt: MathPrompt? = null)

/** The "legendary" questions. A polynomial is the list of its coefficients, the constant first. */
sealed interface MathPrompt {
    data class Integral(val poly: List<Int>, val from: Int, val to: Int) : MathPrompt

    /** f'([at]) */
    data class Derivative(val poly: List<Int>, val at: Int) : MathPrompt

    /** The limit of poly / (x − at) for x → at. */
    data class Limit(val poly: List<Int>, val at: Int) : MathPrompt

    data class Determinant(val rows: List<List<Int>>) : MathPrompt

    /** ax + by = e and cx + dy = f; the question is x + y. */
    data class Linear(val a: Int, val b: Int, val e: Int, val c: Int, val d: Int, val f: Int) : MathPrompt

    /** The larger root of x² + bx + c = 0. */
    data class Quadratic(val b: Int, val c: Int) : MathPrompt

    data class Sum(val poly: List<Int>, val from: Int, val to: Int) : MathPrompt
}

/** Written out, with `^` before an exponent: `3x^2 − x + 5`. */
internal fun polynomial(poly: List<Int>, variable: String = "x"): String = terms(
    poly.indices.reversed().map { power ->
        poly[power] to when (power) {
            0 -> ""
            1 -> variable
            else -> "$variable^$power"
        }
    },
)

/** The left side of one line of a system. */
internal fun linearSide(a: Int, b: Int): String = terms(listOf(a to "x", b to "y"))

private fun terms(parts: List<Pair<Int, String>>): String = buildString {
    for ((factor, name) in parts) {
        if (factor == 0) continue
        if (isEmpty()) {
            if (factor < 0) append('−')
        } else {
            append(if (factor < 0) " − " else " + ")
        }
        val size = abs(factor)
        if (size != 1 || name.isEmpty()) append(size)
        append(name)
    }
    if (isEmpty()) append('0')
}

internal fun signed(n: Int): String = if (n < 0) "−${-n}" else "$n"

object MathProblems {
    /**
     * Levels 1 and 2 answer with a number from 1 to 999. Level 3 answers are whole numbers of at
     * most four digits and may be negative or zero.
     */
    fun generate(difficulty: Int, random: Random): MathProblem = when {
        difficulty <= 1 -> easy(random)
        difficulty == 2 -> if (random.nextBoolean()) medium(random) else mixed(random)
        else -> legendary(random)
    }

    private fun easy(random: Random): MathProblem {
        val a = random.nextInt(11, 100)
        if (random.nextBoolean()) {
            val b = random.nextInt(10, 100)
            return MathProblem("$a + $b", a + b)
        }
        val b = random.nextInt(10, a)
        return MathProblem("$a − $b", a - b)
    }

    private fun medium(random: Random): MathProblem {
        if (random.nextBoolean()) {
            val a = random.nextInt(3, 10)
            val b = random.nextInt(3, 10)
            val c = random.nextInt(10, 50)
            return MathProblem("$a × $b + $c", a * b + c)
        }
        val a = random.nextInt(15, 70)
        val b = random.nextInt(15, 70)
        val c = random.nextInt(10, minOf(a + b, 60))
        return MathProblem("$a + $b − $c", a + b - c)
    }

    private fun mixed(random: Random): MathProblem {
        if (random.nextBoolean()) {
            // The second product is at most 35 and the first at least 36, so the answer stays positive.
            val a = random.nextInt(6, 13)
            val b = random.nextInt(6, 10)
            val c = random.nextInt(2, 6)
            val d = random.nextInt(3, 8)
            return MathProblem("$a × $b − $c × $d", a * b - c * d)
        }
        val a = random.nextInt(12, 40)
        val b = random.nextInt(3, 10)
        val c = random.nextInt(11, 100)
        return MathProblem("$a × $b + $c", a * b + c)
    }

    private fun legendary(random: Random): MathProblem = when (random.nextInt(7)) {
        0 -> integral(random)
        1 -> derivative(random)
        2 -> limit(random)
        3 -> determinant(random)
        4 -> linear(random)
        5 -> quadratic(random)
        else -> sum(random)
    }

    private fun Random.between(from: Int, to: Int) = nextInt(from, to + 1)

    private fun Random.nonZero(limit: Int): Int = between(1, limit) * if (nextBoolean()) 1 else -1

    private fun integral(random: Random): MathProblem {
        // ∫(3kx² + 2mx + c) = kx³ + mx² + cx, so whole bounds give a whole answer.
        val k = random.nonZero(3)
        val m = random.between(-4, 4)
        val c = random.between(-9, 9)
        val from = random.between(-1, 2)
        val to = from + random.between(1, 2)
        fun antiderivative(x: Int) = k * x * x * x + m * x * x + c * x
        val prompt = MathPrompt.Integral(listOf(c, 2 * m, 3 * k), from, to)
        return MathProblem(
            "∫[${signed(from)}, ${signed(to)}] (${polynomial(prompt.poly)}) dx",
            antiderivative(to) - antiderivative(from),
            prompt,
        )
    }

    private fun derivative(random: Random): MathProblem {
        val a = random.nonZero(4)
        val b = random.between(-6, 6)
        val c = random.between(-9, 9)
        val d = random.between(-9, 9)
        val at = random.nonZero(4)
        val prompt = MathPrompt.Derivative(listOf(d, c, b, a), at)
        return MathProblem(
            "f(x) = ${polynomial(prompt.poly)}, f′(${signed(at)})",
            3 * a * at * at + 2 * b * at + c,
            prompt,
        )
    }

    private fun limit(random: Random): MathProblem {
        // (x − at)(px + q), multiplied out.
        val p = random.between(1, 5)
        val q = random.between(-9, 9)
        val at = random.nonZero(6)
        val prompt = MathPrompt.Limit(listOf(-q * at, q - p * at, p), at)
        return MathProblem(
            "lim x→${signed(at)} (${polynomial(prompt.poly)}) / (${polynomial(listOf(-at, 1))})",
            p * at + q,
            prompt,
        )
    }

    private fun determinant(random: Random): MathProblem {
        val size = if (random.nextInt(3) == 0) 2 else 3
        val rows = List(size) { List(size) { if (size == 2) random.between(-12, 19) else random.between(-4, 5) } }
        val value = if (size == 2) {
            rows[0][0] * rows[1][1] - rows[0][1] * rows[1][0]
        } else {
            val (a, b, c) = rows[0]
            val (d, e, f) = rows[1]
            val (g, h, i) = rows[2]
            a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
        }
        return MathProblem("det $rows", value, MathPrompt.Determinant(rows))
    }

    private fun linear(random: Random): MathProblem {
        val x = random.between(-9, 9)
        val y = random.between(-9, 9)
        val a = random.nonZero(7)
        val b = random.nonZero(7)
        val c = random.nonZero(7)
        var d = random.nonZero(7)
        // A system without a single solution: at most one other d can be singular.
        while (a * d == b * c) d = random.nonZero(7)
        val prompt = MathPrompt.Linear(a, b, a * x + b * y, c, d, c * x + d * y)
        return MathProblem(
            "${linearSide(a, b)} = ${signed(prompt.e)}, ${linearSide(c, d)} = ${signed(prompt.f)}, x + y",
            x + y,
            prompt,
        )
    }

    private fun quadratic(random: Random): MathProblem {
        val first = random.between(-12, 12)
        var second = random.between(-12, 11)
        if (second >= first) second++
        val prompt = MathPrompt.Quadratic(-(first + second), first * second)
        return MathProblem("${polynomial(listOf(prompt.c, prompt.b, 1))} = 0", maxOf(first, second), prompt)
    }

    private fun sum(random: Random): MathProblem {
        val square = random.nextBoolean()
        val b = random.between(-9, 9)
        val poly = if (square) listOf(b, 0, 1) else listOf(b, random.between(2, 7))
        val to = if (square) random.between(4, 8) else random.between(8, 20)
        val value = (1..to).sumOf { k -> poly[0] + if (square) k * k else poly[1] * k }
        return MathProblem("Σ[k = 1..$to] (${polynomial(poly, "k")})", value, MathPrompt.Sum(poly, 1, to))
    }
}

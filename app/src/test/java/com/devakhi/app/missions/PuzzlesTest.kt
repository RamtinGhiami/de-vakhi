package com.devakhi.app.missions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class PuzzlesTest {
    @Test
    fun `math problems are right and have a positive answer`() {
        for (difficulty in 1..2) for (seed in 0L until 2000L) {
            val problem = MathProblems.generate(difficulty, Random(seed))
            assertEquals(problem.expression, evaluate(problem.expression), problem.answer)
            assertTrue(problem.expression, problem.answer in 1..999)
        }
    }

    @Test
    fun `the same seed gives the same problem`() {
        assertEquals(MathProblems.generate(3, Random(7)), MathProblems.generate(3, Random(7)))
    }

    @Test
    fun `legendary answers hold up to an independent check`() {
        val kinds = mutableSetOf<String>()
        for (seed in 0L until 20_000L) {
            val problem = MathProblems.generate(3, Random(seed))
            val prompt = problem.prompt!!
            val answer = problem.answer.toDouble()
            val text = "$seed: ${problem.expression} = ${problem.answer}"
            kinds += prompt.javaClass.simpleName
            assertTrue(text, problem.answer in -9999..9999)
            when (prompt) {
                is MathPrompt.Integral -> {
                    val f = parse(polynomial(prompt.poly), "x")
                    // Simpson's rule is exact up to the third power.
                    val a = prompt.from.toDouble()
                    val b = prompt.to.toDouble()
                    assertEquals(text, (b - a) / 6 * (f(a) + 4 * f((a + b) / 2) + f(b)), answer, 1e-6)
                }
                is MathPrompt.Derivative -> {
                    val f = parse(polynomial(prompt.poly), "x")
                    val h = 1e-4
                    assertEquals(text, (f(prompt.at + h) - f(prompt.at - h)) / (2 * h), answer, 1e-3)
                }
                is MathPrompt.Limit -> {
                    val f = parse(polynomial(prompt.poly), "x")
                    for (h in listOf(1e-6, -1e-6)) assertEquals(text, f(prompt.at + h) / h, answer, 1e-3)
                }
                is MathPrompt.Determinant -> assertEquals(text, eliminate(prompt.rows), answer, 1e-6)
                is MathPrompt.Linear -> with(prompt) {
                    val y = (f - c.toDouble() / a * e) / (d - c.toDouble() / a * b)
                    val x = (e - b * y) / a
                    assertEquals(text, x + y, answer, 1e-6)
                }
                is MathPrompt.Quadratic -> {
                    val roots = (-200..200).filter { it * it + prompt.b * it + prompt.c == 0 }
                    assertEquals(text, 2, roots.size)
                    assertEquals(text, roots.max(), problem.answer)
                }
                is MathPrompt.Sum -> {
                    val f = parse(polynomial(prompt.poly, "k"), "k")
                    var total = 0.0
                    for (k in prompt.from..prompt.to) total += f(k.toDouble())
                    assertEquals(text, total, answer, 1e-6)
                }
            }
        }
        assertEquals(7, kinds.size)
    }

    @Test
    fun `polynomials are written the way people write them`() {
        assertEquals("3x^2 − x + 5", polynomial(listOf(5, -1, 3)))
        assertEquals("−x^3 + 1", polynomial(listOf(1, 0, 0, -1)))
        assertEquals("0", polynomial(listOf(0, 0)))
        assertEquals("−2x + y", linearSide(-2, 1))
    }

    @Test
    fun `colour sequences have the length of their level`() {
        for (difficulty in 1..3) for (seed in 0L until 500L) {
            val sequence = Boards.sequence(difficulty, Random(seed))
            assertEquals(listOf(4, 6, 8)[difficulty - 1], sequence.size)
            assertTrue(sequence.all { it in 0..3 })
        }
    }

    @Test
    fun `memory patterns fit their board`() {
        for (difficulty in 1..3) for (seed in 0L until 500L) {
            val side = Boards.side(difficulty)
            val pattern = Boards.memory(difficulty, Random(seed))
            assertEquals(listOf(4, 6, 8)[difficulty - 1], pattern.size)
            assertTrue(pattern.all { it in 0 until side * side })
        }
        assertTrue((0L until 20L).map { Boards.memory(2, Random(it)) }.distinct().size > 10)
    }

    @Test
    fun `order boards hold every number once`() {
        for (difficulty in 1..3) for (seed in 0L until 500L) {
            val count = listOf(9, 16, 25)[difficulty - 1]
            assertEquals((1..count).toList(), Boards.order(difficulty, Random(seed)).sorted())
        }
        assertFalse(Boards.order(2, Random(1)) == (1..16).toList())
    }

    /** Reads back what is shown on the screen. */
    private fun parse(written: String, variable: String): (Double) -> Double {
        val terms = written.replace(" ", "").replace("−", "+-").split('+').filter { it.isNotEmpty() }.map { term ->
            if (variable !in term) {
                term.toDouble() to 0
            } else {
                val factor = when (val head = term.substringBefore(variable)) {
                    "" -> 1.0
                    "-" -> -1.0
                    else -> head.toDouble()
                }
                factor to term.substringAfter(variable).removePrefix("^").ifEmpty { "1" }.toInt()
            }
        }
        return { x -> terms.sumOf { (factor, power) -> factor * Math.pow(x, power.toDouble()) } }
    }

    /** Determinant by Gaussian elimination. */
    private fun eliminate(rows: List<List<Int>>): Double {
        val m = rows.map { row -> row.map { it.toDouble() }.toDoubleArray() }.toTypedArray()
        var result = 1.0
        for (column in m.indices) {
            val pivot = (column until m.size).firstOrNull { abs(m[it][column]) > 1e-9 } ?: return 0.0
            if (pivot != column) {
                m[pivot] = m[column].also { m[column] = m[pivot] }
                result = -result
            }
            result *= m[column][column]
            for (row in column + 1 until m.size) {
                val factor = m[row][column] / m[column][column]
                for (i in column until m.size) m[row][i] -= factor * m[column][i]
            }
        }
        return result
    }

    /** Products first, then from left to right. */
    private fun evaluate(expression: String): Int {
        val tokens = expression.split(' ').toMutableList()
        while ("×" in tokens) {
            val i = tokens.indexOf("×")
            val product = tokens[i - 1].toInt() * tokens[i + 1].toInt()
            repeat(3) { tokens.removeAt(i - 1) }
            tokens.add(i - 1, product.toString())
        }
        var result = tokens[0].toInt()
        for (i in 1 until tokens.size step 2) {
            val value = tokens[i + 1].toInt()
            result = when (tokens[i]) {
                "+" -> result + value
                "−" -> result - value
                else -> error("unknown sign in $expression")
            }
        }
        return result
    }
}

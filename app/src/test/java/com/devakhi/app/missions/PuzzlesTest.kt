package com.devakhi.app.missions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PuzzlesTest {
    @Test
    fun `math problems are right and have a positive answer`() {
        for (difficulty in 1..3) for (seed in 0L until 2000L) {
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

package com.devakhi.app.missions

import kotlin.random.Random

/** [expression] uses Latin digits and the signs `+`, `−` and `×`, with spaces around the signs. */
data class MathProblem(val expression: String, val answer: Int)

object MathProblems {
    /** The answer is always a whole number of at least 1 and has at most three digits. */
    fun generate(difficulty: Int, random: Random): MathProblem = when {
        difficulty <= 1 -> easy(random)
        difficulty == 2 -> medium(random)
        else -> hard(random)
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

    private fun hard(random: Random): MathProblem {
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
}

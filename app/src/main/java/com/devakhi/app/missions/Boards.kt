package com.devakhi.app.missions

import kotlin.random.Random

/** Boards of the memory and the order mission: 3×3, 4×4 or 5×5. */
object Boards {
    fun side(difficulty: Int): Int = difficulty.coerceIn(1, 3) + 2

    /** Indices of the tiles that light up. */
    fun memory(difficulty: Int, random: Random): Set<Int> {
        val side = side(difficulty)
        val lit = when (side) {
            3 -> 4
            4 -> 6
            else -> 8
        }
        return (0 until side * side).shuffled(random).take(lit).toSet()
    }

    /** The numbers from 1 up, one for every tile. */
    fun order(difficulty: Int, random: Random): List<Int> {
        val side = side(difficulty)
        return (1..side * side).shuffled(random)
    }

    /** How many colours the sequence mission shows. */
    fun sequenceLength(difficulty: Int): Int = difficulty.coerceIn(1, 3) * 2 + 2

    /** Colours 0..3, repeats allowed. */
    fun sequence(difficulty: Int, random: Random): List<Int> =
        List(sequenceLength(difficulty)) { random.nextInt(4) }
}

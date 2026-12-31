package com.devakhi.app.missions

/**
 * The rule of the light mission: the light has to stay above a threshold for [seconds]. If the room
 * is already bright at the start, the sensor has to be covered once first. A light sensor only
 * speaks when the light changes, so [tick] moves the time and [reading] only remembers the value.
 */
class LightGate(private val seconds: Int, difficulty: Int) {
    enum class Step { SETTLE, COVER, SHINE, DONE }

    /** In lux: a lamp, a well lit room, a very bright one or daylight. */
    val threshold: Float = when {
        difficulty <= 1 -> 40f
        difficulty == 2 -> 100f
        else -> 250f
    }

    var step = Step.SETTLE
        private set
    private var lux: Float? = null
    private var brightest = 0f
    private var elapsed = 0L

    /** How long the light has been bright enough, in whole seconds. */
    val heldSeconds: Int get() = if (step == Step.SHINE || step == Step.DONE) (elapsed / 1000).toInt() else 0

    fun reading(value: Float) {
        lux = value
        if (step == Step.SETTLE) brightest = maxOf(brightest, value)
    }

    fun tick(millis: Long) {
        val now = lux ?: return
        when (step) {
            Step.SETTLE -> {
                elapsed += millis
                if (elapsed >= SETTLE_MILLIS) move(if (brightest >= threshold) Step.COVER else Step.SHINE)
            }
            Step.COVER -> {
                // Relative to the start: the screen's own light can reach a covered sensor.
                val dark = minOf(maxOf(5f, brightest * 0.25f), threshold * 0.75f)
                elapsed = if (now <= dark) elapsed + millis else 0
                if (elapsed >= COVER_MILLIS) move(Step.SHINE)
            }
            Step.SHINE -> {
                elapsed = if (now >= threshold) elapsed + millis else 0
                if (elapsed >= seconds * 1000L) step = Step.DONE
            }
            Step.DONE -> Unit
        }
    }

    private fun move(next: Step) {
        step = next
        elapsed = 0
    }

    private companion object {
        const val SETTLE_MILLIS = 1500L
        const val COVER_MILLIS = 800L
    }
}

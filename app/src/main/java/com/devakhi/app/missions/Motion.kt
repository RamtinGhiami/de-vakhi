package com.devakhi.app.missions

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/*
 * Detectors fed with raw accelerometer samples (gravity included, m/s²) and their timestamps in
 * nanoseconds. All filters work in real time instead of samples, since phones deliver "game" rate
 * anywhere between 50 and 200 Hz.
 */

private const val SECOND = 1_000_000_000L
private const val MILLI = 1_000_000L

private fun length(x: Float, y: Float, z: Float): Float = sqrt(x * x + y * y + z * z)

/** First-order low-pass filter that starts at its first value. */
private class LowPass(private val tauSeconds: Float) {
    var value = 0f
        private set
    private var last: Long? = null

    fun add(timeNanos: Long, input: Float): Float {
        val before = last
        value = if (before == null) {
            input
        } else {
            val dt = (timeNanos - before).coerceAtLeast(0) / SECOND.toFloat()
            value + (input - value) * (1 - exp(-dt / tauSeconds))
        }
        last = timeNanos
        return value
    }
}

/** Smooths each axis by itself; the length of a vibrating vector is larger than its true one. */
private class VectorFilter(tauSeconds: Float) {
    private val fx = LowPass(tauSeconds)
    private val fy = LowPass(tauSeconds)
    private val fz = LowPass(tauSeconds)
    val x get() = fx.value
    val y get() = fy.value
    val z get() = fz.value
    val size get() = length(x, y, z)

    fun add(timeNanos: Long, x: Float, y: Float, z: Float) {
        fx.add(timeNanos, x)
        fy.add(timeNanos, y)
        fz.add(timeNanos, z)
    }
}

/** Strength of the movement: the length of the acceleration vector without gravity. */
private class Movement {
    // The alarm's own vibration would otherwise count as shaking.
    private val body = VectorFilter(0.02f)
    private val gravity = VectorFilter(0.6f)

    fun add(timeNanos: Long, x: Float, y: Float, z: Float): Float {
        body.add(timeNanos, x, y, z)
        gravity.add(timeNanos, body.x, body.y, body.z)
        return length(body.x - gravity.x, body.y - gravity.y, body.z - gravity.z)
    }
}

/** Tells violent shaking from walking. One bump is not shaking; several within a second are. */
class ShakeGuard {
    private val movement = Movement()
    private val bursts = ArrayDeque<Long>()
    private var high = false
    private var activeUntil = Long.MIN_VALUE

    /** Stays true for a while after the shaking, because step sensors report late. */
    var active = false
        private set

    fun add(timeNanos: Long, x: Float, y: Float, z: Float): Boolean {
        val strength = movement.add(timeNanos, x, y, z)
        if (!high && strength > HIGH) {
            high = true
            bursts.addLast(timeNanos)
        } else if (high && strength < LOW) {
            high = false
        }
        while (bursts.isNotEmpty() && timeNanos - bursts.first() > SECOND) bursts.removeFirst()
        if (bursts.size >= BURSTS) activeUntil = timeNanos + HOLD
        active = timeNanos < activeUntil
        return active
    }

    private companion object {
        const val HIGH = 14f
        const val LOW = 8f
        const val BURSTS = 4
        const val HOLD = 2500 * MILLI
    }
}

/**
 * Counts steps of a natural walking rhythm in the accelerometer signal. With [hardware] the phone's
 * own step sensor has to agree. The accelerometer also watches for shaking.
 */
class StepDetector(private val hardware: Boolean = false) {
    private val guard = ShakeGuard()
    private val slow = LowPass(0.6f)
    // Three filters in a row keep the vibration motor and the second bump of a step out.
    private val body = VectorFilter(0.04f)
    private val smooth1 = LowPass(0.04f)
    private val smooth2 = LowPass(0.04f)

    private var high = false
    private var lastPeak = 0L
    private var lastStep = 0L
    private var lastInterval = 0L
    private var streak = 0
    private var fastPeaks = 0

    private var rhythmSteps = 0
    private var sensorSteps = 0
    /** [rhythmSteps] when the step sensor last spoke. */
    private var sensorMark = 0
    private var sensorDead = false

    val steps: Int
        get() = if (!hardware || sensorDead) rhythmSteps else minOf(rhythmSteps, sensorSteps)
    val shaking: Boolean get() = guard.active

    fun add(timeNanos: Long, x: Float, y: Float, z: Float) {
        if (guard.add(timeNanos, x, y, z)) streak = 0
        body.add(timeNanos, x, y, z)
        val size = body.size
        val gravity = slow.add(timeNanos, size)
        val signal = smooth2.add(timeNanos, smooth1.add(timeNanos, size - gravity))
        if (high) {
            if (signal < REARM) high = false
        } else if (signal > PEAK) {
            high = true
            if (!guard.active) onPeak(timeNanos)
        }
    }

    /** A step reported by the phone's step sensor. */
    fun addHardwareStep() {
        if (guard.active) return
        sensorSteps++
        sensorMark = rhythmSteps
    }

    fun reset() {
        rhythmSteps = 0
        sensorSteps = 0
        sensorMark = 0
        streak = 0
    }

    private fun onPeak(time: Long) {
        val sincePeak = time - lastPeak
        lastPeak = time
        if (streak > 0 && sincePeak < FASTEST) {
            // One quick peak is the second bump of a step. A row of them is shaking, and ignoring
            // only every other one would make steps out of it.
            if (++fastPeaks >= 2) streak = 0
            return
        }
        val interval = time - lastStep
        lastStep = time
        val regular = interval in FASTEST..SLOWEST &&
            (streak < 2 || abs(interval - lastInterval) < lastInterval * 0.6)
        fastPeaks = 0
        lastInterval = interval
        if (streak == 0 || !regular) {
            streak = 1
            return
        }
        streak++
        if (streak == WARM_UP) rhythmSteps += WARM_UP else if (streak > WARM_UP) rhythmSteps++
        // A step sensor that stays silent through this much walking is broken, for good.
        if (rhythmSteps - sensorMark >= DEAD_AFTER) sensorDead = true
    }

    private companion object {
        const val PEAK = 0.9f
        const val REARM = -0.2f
        const val WARM_UP = 4
        const val FASTEST = 280 * MILLI
        const val SLOWEST = 1500 * MILLI
        const val DEAD_AFTER = 20
    }
}

/** Counts strong movements; one back-and-forth shake is two of them. */
class ShakeCounter(difficulty: Int) {
    private val movement = Movement()
    private val threshold = when {
        difficulty <= 1 -> 8f
        difficulty == 2 -> 11f
        else -> 14f
    }
    private var high = false
    private var lastShake: Long? = null

    var shakes = 0
        private set

    fun add(timeNanos: Long, x: Float, y: Float, z: Float) {
        val strength = movement.add(timeNanos, x, y, z)
        if (high) {
            if (strength < threshold / 2) high = false
            return
        }
        if (strength <= threshold) return
        high = true
        val last = lastShake
        if (last == null || timeNanos - last >= 80 * MILLI) {
            shakes++
            lastShake = timeNanos
        }
    }
}

/**
 * Counts squats of a phone held against the chest. Going down starts with a loss of weight and
 * braking and rising press the body down, so every squat is a dip followed by a bulge. The length
 * of the acceleration vector is used as the vertical part, since the chest leans forward on the way
 * down and any fixed "up" direction would be wrong by more than the squat itself.
 */
class SquatCounter {
    private enum class State { STANDING, DOWN, UP }

    private val body = VectorFilter(0.04f)
    private val slow = LowPass(3f)
    private val smooth = LowPass(0.12f)
    private var state = State.STANDING
    private var dipping = false
    private var downAt = 0L
    private var lastEnd: Long? = null

    var squats = 0
        private set

    fun add(timeNanos: Long, x: Float, y: Float, z: Float) {
        body.add(timeNanos, x, y, z)
        val size = body.size
        val signal = smooth.add(timeNanos, size - slow.add(timeNanos, size))
        if (dipping) {
            if (signal > -RELEASE) dipping = false
        } else if (signal < -THRESHOLD) {
            // The dip at the end of the last squat is followed by a new one after a rest.
            dipping = true
            state = State.DOWN
            downAt = timeNanos
        }
        if (state == State.DOWN && signal > THRESHOLD) state = State.UP
        if (state == State.UP && signal < RELEASE) {
            state = State.STANDING
            val last = lastEnd
            lastEnd = timeNanos
            val paced = last == null || timeNanos - last >= SHORTEST
            if (paced && timeNanos - downAt in SHORTEST_CYCLE..LONGEST) squats++
        }
    }

    private companion object {
        const val THRESHOLD = 0.55f
        const val RELEASE = 0.2f
        const val SHORTEST = 800 * MILLI
        const val SHORTEST_CYCLE = 600 * MILLI
        const val LONGEST = 5 * SECOND
    }
}

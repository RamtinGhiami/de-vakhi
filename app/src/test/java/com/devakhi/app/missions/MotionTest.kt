package com.devakhi.app.missions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MotionTest {
    private class Sample(val x: Double, val y: Double, val z: Double)

    private val rates = listOf(50, 100, 200)

    /** Feeds [seconds] of [motion], which gives the acceleration at a time in seconds. */
    private fun play(
        seconds: Int,
        rate: Int,
        sink: (Long, Float, Float, Float) -> Unit,
        motion: (Double) -> Sample,
    ) {
        val noise = Random(1)
        for (i in 0 until seconds * rate) {
            val sample = motion(i.toDouble() / rate)
            fun noisy(value: Double) = (value + noise.nextDouble(-0.2, 0.2)).toFloat()
            sink(1_000L + i * 1_000_000_000L / rate, noisy(sample.x), noisy(sample.y), noisy(sample.z))
        }
    }

    /** Movement along gravity for a phone held at an angle. */
    private fun vertical(acceleration: Double): Sample {
        val size = G + acceleration
        return Sample(size * 0.2673, size * 0.5345, size * 0.8018)
    }

    private fun wave(amplitude: Double, hertz: Double, time: Double) = amplitude * sin(2 * PI * hertz * time)

    @Test
    fun `walking is counted`() {
        for (rate in rates) {
            val detector = StepDetector()
            play(30, rate, detector::add) { vertical(wave(2.5, 2.0, it)) }
            assertTrue("${detector.steps} steps at $rate Hz", detector.steps in 51..69)
            assertFalse(detector.shaking)
        }
    }

    @Test
    fun `the double bump of a step counts once`() {
        for (rate in rates) {
            val detector = StepDetector()
            play(30, rate, detector::add) { vertical(wave(3.0, 2.0, it) + 2 * sin(2 * PI * 4 * it + 1)) }
            assertTrue("${detector.steps} steps at $rate Hz", detector.steps in 51..69)
        }
    }

    @Test
    fun `violent shaking is no walking`() {
        for (rate in rates) {
            val sideways = StepDetector()
            play(20, rate, sideways::add) { Sample(wave(25.0, 5.0, it), 0.0, G) }
            assertEquals(0, sideways.steps)
            assertTrue(sideways.shaking)

            val upAndDown = StepDetector()
            play(20, rate, upAndDown::add) { vertical(wave(25.0, 5.0, it)) }
            assertEquals(0, upAndDown.steps)
        }
    }

    @Test
    fun `gentle fast shaking is no walking either`() {
        for (rate in rates) {
            val detector = StepDetector()
            play(20, rate, detector::add) { vertical(wave(5.0, 5.0, it)) }
            assertEquals(0, detector.steps)
        }
    }

    @Test
    fun `a still phone does not walk`() {
        val detector = StepDetector()
        play(30, 50, detector::add) { vertical(0.0) }
        assertEquals(0, detector.steps)
    }

    @Test
    fun `three steps are not enough to start counting`() {
        val detector = StepDetector()
        play(6, 50, detector::add) { vertical(if (it in 2.0..3.5) wave(2.5, 2.0, it) else 0.0) }
        assertEquals(0, detector.steps)
    }

    @Test
    fun `hardware steps are ignored while shaking`() {
        val detector = StepDetector(hardware = true)
        play(3, 50, detector::add) { vertical(wave(2.5, 2.0, it)) }
        assertEquals(0, detector.steps)
        detector.addHardwareStep()
        assertEquals(1, detector.steps)

        val shaken = StepDetector(hardware = true)
        play(3, 50, shaken::add) { Sample(wave(25.0, 5.0, it), 0.0, G) }
        shaken.addHardwareStep()
        assertEquals(0, shaken.steps)
    }

    @Test
    fun `the step sensor alone is not enough`() {
        val detector = StepDetector(hardware = true)
        play(10, 50, detector::add) { vertical(0.0) }
        repeat(20) { detector.addHardwareStep() }
        assertEquals(0, detector.steps)
    }

    @Test
    fun `a silent step sensor is given up`() {
        val detector = StepDetector(hardware = true)
        play(30, 50, detector::add) { vertical(wave(2.5, 2.0, it)) }
        assertTrue("${detector.steps}", detector.steps in 51..69)
    }

    @Test
    fun `a step sensor that stops after one step is given up`() {
        val detector = StepDetector(hardware = true)
        detector.addHardwareStep()
        play(30, 50, detector::add) { vertical(wave(2.5, 2.0, it)) }
        assertTrue("${detector.steps}", detector.steps in 51..69)
    }

    @Test
    fun `a late step sensor does not take counted steps away`() {
        val detector = StepDetector(hardware = true)
        play(20, 50, detector::add) { vertical(wave(2.5, 2.0, it)) }
        val before = detector.steps
        assertTrue("$before", before > 20)
        detector.addHardwareStep()
        assertEquals(before, detector.steps)
    }

    @Test
    fun `an uneven rhythm is no walking`() {
        val detector = StepDetector()
        play(30, 50, detector::add) { time ->
            val phase = time % 1.8
            val start = if (phase < 0.4) 0.0 else 0.4
            vertical(if (phase - start < 0.25) 3.0 * sin(PI * (phase - start) / 0.25) else 0.0)
        }
        assertEquals(0, detector.steps)
    }

    @Test
    fun `shakes are counted twice per cycle`() {
        for (rate in rates) for (difficulty in 1..3) {
            val counter = ShakeCounter(difficulty)
            play(10, rate, counter::add) { Sample(wave(20.0, 3.0, it), 0.0, G) }
            assertTrue("${counter.shakes} shakes", counter.shakes in 54..66)
        }
    }

    @Test
    fun `harder shaking is needed for a higher difficulty`() {
        fun shakes(difficulty: Int) = ShakeCounter(difficulty).also { counter ->
            play(10, 50, counter::add) { Sample(wave(10.0, 3.0, it), 0.0, G) }
        }.shakes
        assertTrue(shakes(1) > 40)
        assertEquals(0, shakes(3))
    }

    @Test
    fun `walking and lying still are no shaking`() {
        val counter = ShakeCounter(1)
        play(20, 50, counter::add) { vertical(if (it < 10) wave(2.5, 2.0, it) else 0.0) }
        assertEquals(0, counter.shakes)
    }

    @Test
    fun `the vibration of the alarm is no movement`() {
        for (rate in rates) for (motor in listOf(120.0, 163.7, 175.0, 235.0)) {
            val counter = ShakeCounter(1)
            val steps = StepDetector()
            val squats = SquatCounter()
            play(30, rate, { t, x, y, z ->
                counter.add(t, x, y, z)
                steps.add(t, x, y, z)
                squats.add(t, x, y, z)
            }) { time ->
                // The same pattern as in RingPlayer.
                val pulse = time % 2.7
                val on = pulse < 0.7 || pulse in 1.1..1.8
                val buzz = if (on) wave(8.4, motor, time) else 0.0
                Sample(buzz, 0.0, G + buzz)
            }
            assertEquals("$motor Hz motor, $rate Hz sensor", 0, counter.shakes)
            assertEquals("$motor Hz motor, $rate Hz sensor", 0, steps.steps)
            assertEquals("$motor Hz motor, $rate Hz sensor", 0, squats.squats)
        }
    }

    @Test
    fun `squats are counted`() {
        val kinds = listOf(Triple(2.0, 0.4, 0.0), Triple(2.0, 0.4, 1.0), Triple(3.0, 0.45, 0.5), Triple(1.2, 0.3, 0.3))
        for ((duration, depth, rest) in kinds) {
            val counter = SquatCounter()
            play(((duration + rest) * 10).toInt() + 5, 50, counter::add) { time ->
                vertical(squat(time - 3, duration, depth, rest))
            }
            assertTrue("${counter.squats} squats of $duration s", counter.squats in 9..11)
        }
    }

    @Test
    fun `standing, walking and shaking are no squats`() {
        val motions = listOf<(Double) -> Sample>(
            { vertical(0.0) },
            { vertical(wave(2.5, 2.0, it)) },
            { Sample(wave(20.0, 3.0, it), 0.0, G) },
        )
        for (motion in motions) {
            val counter = SquatCounter()
            play(20, 50, counter::add, motion)
            assertTrue("${counter.squats}", counter.squats <= 1)
        }
    }

    /** Acceleration of ten smooth squats, each [depth] metres deep, that start at time 0. */
    private fun squat(time: Double, duration: Double, depth: Double, rest: Double): Double {
        val period = duration + rest
        if (time < 0 || time >= 10 * period) return 0.0
        val phase = time % period
        if (phase >= duration) return 0.0
        val speed = 2 * PI / duration
        return -depth / 2 * speed * speed * cos(speed * phase)
    }

    private companion object {
        const val G = 9.81
    }
}

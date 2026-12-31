package com.devakhi.app.missions

import org.junit.Assert.assertEquals
import org.junit.Test

class LightGateTest {
    private fun LightGate.run(seconds: Int, lux: Float) {
        reading(lux)
        repeat(seconds * 5) { tick(200) }
    }

    @Test
    fun `a dark room has to be lit and stay lit`() {
        val gate = LightGate(5, 2)
        gate.run(2, 3f)
        assertEquals(LightGate.Step.SHINE, gate.step)
        gate.run(3, 200f)
        gate.run(1, 3f)
        assertEquals(0, gate.heldSeconds)
        gate.run(5, 200f)
        assertEquals(LightGate.Step.DONE, gate.step)
    }

    @Test
    fun `a bright room asks for covering first`() {
        val gate = LightGate(3, 2)
        gate.run(10, 400f)
        assertEquals(LightGate.Step.COVER, gate.step)
        gate.run(2, 8f)
        assertEquals(LightGate.Step.SHINE, gate.step)
        gate.run(3, 400f)
        assertEquals(LightGate.Step.DONE, gate.step)
    }

    @Test
    fun `without a reading nothing happens`() {
        val gate = LightGate(3, 1)
        repeat(100) { gate.tick(200) }
        assertEquals(LightGate.Step.SETTLE, gate.step)
    }
}

package com.devakhi.app.missions

import org.junit.Assert.*
import org.junit.Test

class RepCounterTest {
    @Test fun requiresStableFullCycles() {
        val counter = RepCounter()
        var t = 0L
        fun sample(a: Double?) = counter.sample(a, t.also { t += 90 })
        for (a in listOf(170.0,170.0,130.0,170.0,100.0,100.0,160.0)) assertFalse(sample(a))
        assertTrue(sample(170.0))
        repeat(5) { assertFalse(sample(170.0)) }
        sample(90.0)
        sample(90.0)
        t += 2000
        assertFalse(sample(null))
        repeat(3) { assertFalse(sample(170.0)) }
    }
}

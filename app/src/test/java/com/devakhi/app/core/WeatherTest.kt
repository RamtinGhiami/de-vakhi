package com.devakhi.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherTest {
    @Test fun codesBecomeSkies() {
        assertEquals(
            listOf(Sky.CLEAR, Sky.CLOUDY, Sky.FOG, Sky.RAIN, Sky.SNOW, Sky.STORM),
            listOf(0, 3, 45, 61, 75, 95).map(Weather::sky),
        )
    }

    @Test fun readsTheService() {
        assertEquals(61, Weather.parseCode("""{"current":{"time":"x","weather_code":61}}"""))
        assertNull(Weather.parseCode("<html>"))
        val city = Weather.parseCities("""{"results":[{"name":"اصفهان","latitude":32.6,"longitude":51.6,"country":"ایران"}]}""")
        assertEquals("اصفهان", city.single().name)
        assertEquals(emptyList<City>(), Weather.parseCities("{}"))
    }
}

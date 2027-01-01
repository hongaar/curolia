package com.curolia.app.ui.pin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PinWeatherTest {
    private val today = LocalDate.parse("2026-03-10")

    @Test
    fun `a pin asks for the weather of its days, up to today`() {
        assertEquals(WeatherRequest(false, "2026-03-04", "2026-03-04"), weatherRequest("2026-03-04", null, today))
        assertEquals(WeatherRequest(false, "2026-03-04", "2026-03-06"), weatherRequest("2026-03-04", "2026-03-06", today))
        assertEquals(WeatherRequest(false, "2026-03-04", "2026-03-10"), weatherRequest("2026-03-04", "2026-03-20", today))
        assertEquals(WeatherRequest(false, "2026-03-04", "2026-03-04"), weatherRequest("2026-03-04", "2026-03-01", today))
    }

    @Test
    fun `a pin without a day asks for the weather now, and one in the future for none`() {
        assertEquals(WeatherRequest(true, "2026-03-10", "2026-03-10"), weatherRequest(null, null, today))
        assertEquals(WeatherRequest(true, "2026-03-10", "2026-03-10"), weatherRequest(" ", null, today))
        assertNull(weatherRequest("2026-04-01", null, today))
    }

    private fun stored(fields: String) = """[{"data":{"schemaVersion":1,"lat":41.9,"lng":12.5,$fields}}]"""
    private val days = WeatherRequest(false, "2026-03-04", "2026-03-06")
    private val past = stored(""""weatherKind":"historical","periodStart":"2026-03-04","periodEnd":"2026-03-06","weatherCode":2,"maxTempC":17.6""")

    @Test
    fun `stored weather of the pin's days is shown`() {
        assertEquals(PinWeather("⛅", "Cloudy", "18°C"), storedWeather(past, days, 41.9, 12.5))
    }

    @Test
    fun `stored weather of other days or another place is not`() {
        assertNull(storedWeather(past, days.copy(end = "2026-03-07"), 41.9, 12.5))
        assertNull(storedWeather(past, days, 41.95, 12.5))
        assertNull(storedWeather(past, WeatherRequest(true, "2026-03-04", "2026-03-06"), 41.9, 12.5))
        assertNull(storedWeather("[]", days, 41.9, 12.5))
        assertNull(storedWeather("""[{"data":{"schemaVersion":2}}]""", days, 41.9, 12.5))
    }

    @Test
    fun `the weather now is shown for half an hour`() {
        val now = WeatherRequest(true, "2026-03-10", "2026-03-10")
        val json = stored(""""weatherKind":"current","periodStart":"2026-03-10","periodEnd":"2026-03-10","fetchedAt":"2026-03-10T10:00:00Z","weatherCode":61,"tempC":9.2""")
        assertEquals(PinWeather("🌧️", "Rain", "9°C"), storedWeather(json, now, 41.9, 12.5, Instant.parse("2026-03-10T10:20:00Z")))
        assertNull(storedWeather(json, now, 41.9, 12.5, Instant.parse("2026-03-10T10:40:00Z")))
    }

    @Test
    fun `weather codes have the web's names`() {
        assertEquals(listOf("Clear", "Cloudy", "Fog", "Drizzle", "Rain", "Snow", "Showers", "Snow showers", "Thunderstorm", "Mixed"),
            listOf(0, 3, 45, 55, 63, 73, 81, 86, 96, 10).map(::weatherLabel))
    }

    @Test
    fun `a map shows weather unless it is turned off`() {
        assertTrue(weatherIsOn("[]"))
        assertTrue(weatherIsOn("""[{"enabled":true}]"""))
        assertFalse(weatherIsOn("""[{"enabled":false}]"""))
    }
}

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

    @Test
    fun `old days are asked of the archive, recent ones of the forecast, and today of the weather now`() {
        val old = weatherAddress(WeatherRequest(false, "2026-03-01", "2026-03-05"), 41.9, 12.5, today)
        assertTrue(old.startsWith("https://archive-api.open-meteo.com/v1/archive?latitude=41.9&longitude=12.5&"))
        assertTrue(old.contains("&start_date=2026-03-01&end_date=2026-03-05&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,weather_code"))
        val recent = weatherAddress(WeatherRequest(false, "2026-03-01", "2026-03-06"), 41.9, 12.5, today)
        assertTrue(recent.startsWith("https://api.open-meteo.com/v1/forecast?"))
        val now = weatherAddress(WeatherRequest(true, "2026-03-10", "2026-03-10"), 41.9, 12.5, today)
        assertTrue(now.startsWith("https://api.open-meteo.com/v1/forecast?"))
        assertTrue(now.endsWith("&current=temperature_2m,weather_code"))
    }

    @Test
    fun `a pin of more than a year asks for its last year`() {
        val long = weatherAddress(WeatherRequest(false, "2020-01-01", "2026-03-01"), 41.9, 12.5, today)
        assertTrue(long.contains("&start_date=2025-03-01&end_date=2026-03-01&"))
    }

    @Test
    fun `the answer for a pin's days is stored as its warmest day and most common weather`() {
        val answer = """{"daily":{"time":["2026-03-04","2026-03-05","2026-03-06"],
            "temperature_2m_max":[15.2,17.64,null],"temperature_2m_min":[8.0,9.1,7.0],
            "precipitation_sum":[0,1.2,0],"weather_code":[61,2,2]}}"""
        val stored = weatherToStore(answer, days, 41.9, 12.5, Instant.parse("2026-03-10T12:00:00Z"))!!
        assertEquals("historical", stored.getString("weatherKind"))
        assertEquals(2, stored.getInt("weatherCode"))
        assertEquals(17.6, stored.getDouble("maxTempC"), 0.0001)
        assertEquals("2026-03-10T12:00:00Z", stored.getString("fetchedAt"))
        // What is stored is what the badge then reads.
        assertEquals(PinWeather("⛅", "Cloudy", "18°C"), storedWeather("""[{"data":$stored}]""", days, 41.9, 12.5))
    }

    @Test
    fun `the answer for the weather now is stored with its temperature`() {
        val request = WeatherRequest(true, "2026-03-10", "2026-03-10")
        val at = Instant.parse("2026-03-10T12:00:00Z")
        val stored = weatherToStore("""{"current":{"temperature_2m":21.4,"weather_code":0}}""", request, 41.9, 12.5, at)!!
        assertEquals(PinWeather("☀️", "Clear", "21°C"), storedWeather("""[{"data":$stored}]""", request, 41.9, 12.5, at.plusSeconds(60)))
    }

    @Test
    fun `an answer without weather stores nothing`() {
        assertNull(weatherToStore("{}", days, 41.9, 12.5))
        assertNull(weatherToStore("""{"daily":{"time":[],"temperature_2m_max":[],"temperature_2m_min":[]}}""", days, 41.9, 12.5))
        assertNull(weatherToStore("""{"current":{"weather_code":0}}""", WeatherRequest(true, "2026-03-10", "2026-03-10"), 41.9, 12.5))
    }

    @Test
    fun `of two kinds of weather as common, the lower code wins`() {
        assertEquals(2, commonWeatherCode(listOf(61, 2, 61, 2)))
        assertEquals(0, commonWeatherCode(emptyList()))
    }
}

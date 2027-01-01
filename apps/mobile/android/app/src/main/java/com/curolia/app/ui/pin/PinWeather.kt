package com.curolia.app.ui.pin

import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** The weather at a pin as its badge shows it: "⛅", "Cloudy", "18°C". */
data class PinWeather(val emoji: String, val label: String, val temperature: String)

/** Which weather a pin asks for: that of its days, or today's when it has no day. */
data class WeatherRequest(val current: Boolean, val start: String, val end: String)

/**
 * The weather a pin shows (`resolveOpenMeteoWeatherRequest` in the Open-Meteo plugin): the
 * weather of its days up to today, or the weather now when it has no day. A pin in the future
 * has none.
 */
fun weatherRequest(date: String?, endDate: String?, today: LocalDate): WeatherRequest? {
    val now = today.toString()
    val start = date?.trim().orEmpty()
    if (start.isEmpty()) return WeatherRequest(current = true, now, now)
    if (start > now) return null
    val end = endDate?.trim()?.takeIf { it >= start } ?: start
    return WeatherRequest(current = false, start, minOf(end, now))
}

/** The weather now is kept for half an hour (`OPEN_METEO_CURRENT_WEATHER_MAX_AGE_MS`). */
private val CURRENT_WEATHER_KEPT = Duration.ofMinutes(30)
private const val SAME_PLACE = 0.0001

/** A short name for a WMO weather code (`weatherCodeLabel`). */
fun weatherLabel(code: Int): String = when {
    code == 0 -> "Clear"
    code <= 3 -> "Cloudy"
    code == 45 || code == 48 -> "Fog"
    code in 51..57 -> "Drizzle"
    code in 61..67 -> "Rain"
    code in 71..77 -> "Snow"
    code in 80..82 -> "Showers"
    code in 85..86 -> "Snow showers"
    code >= 95 -> "Thunderstorm"
    else -> "Mixed"
}

/** A picture for a WMO weather code (`weatherCodeEmoji`). */
fun weatherEmoji(code: Int): String = when {
    code == 0 -> "☀️"
    code <= 3 -> "⛅"
    code == 45 || code == 48 -> "🌫️"
    code in 51..67 -> "🌧️"
    code in 71..77 -> "❄️"
    code in 80..86 -> "🌦️"
    code >= 95 -> "⛈️"
    else -> "🌤️"
}

/**
 * The weather the web app stored for a pin, when it is the weather [request] asks for at this
 * place (`parseOpenMeteoPinPayload`, `openMeteoPayloadMatches` and
 * `openMeteoPinSubtitleFromPayload`). [json] is rows of `plugin_entity_data` with `data`.
 */
fun storedWeather(json: String, request: WeatherRequest, lat: Double, lng: Double, now: Instant = Instant.now()): PinWeather? {
    val data = JSONArray(json).optJSONObject(0)?.optJSONObject("data") ?: return null
    if (data.optInt("schemaVersion") != 1) return null
    fun number(name: String) = (data.opt(name) as? Number)?.toDouble()
    val code = number("weatherCode")?.toInt() ?: return null
    val current = data.optString("weatherKind") == "current"
    if (current != request.current) return null
    if (data.optString("periodStart") != request.start || data.optString("periodEnd") != request.end) return null
    val storedLat = number("lat") ?: return null
    val storedLng = number("lng") ?: return null
    if (abs(storedLat - lat) >= SAME_PLACE || abs(storedLng - lng) >= SAME_PLACE) return null
    if (current) {
        val fetched = runCatching { Instant.parse(data.optString("fetchedAt")) }.getOrNull() ?: return null
        val age = Duration.between(fetched, now)
        if (age.isNegative || age > CURRENT_WEATHER_KEPT) return null
    }
    val degrees = number(if (current) "tempC" else "maxTempC")?.takeUnless { it.isNaN() } ?: return null
    return PinWeather(weatherEmoji(code), weatherLabel(code), "${degrees.roundToInt()}°C")
}

/** Whether a map shows weather: yes, unless its row in `map_plugins` turns it off. */
fun weatherIsOn(json: String): Boolean = JSONArray(json).optJSONObject(0)?.let { it.optBoolean("enabled", true) } ?: true

internal fun JSONObject.coordinate(name: String): Double? = (opt(name) as? Number)?.toDouble()

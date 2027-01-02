package com.curolia.app.data

import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import org.json.JSONObject

/**
 * Names the place at a spot on the map, as the web does (`packages/services/src/geocoding`,
 * `photon.ts` and `pin-geocode.ts`), so change them together.
 */
class PlaceNames {
    /** What Photon knows about the place at a spot, or null when it knows nothing or does not answer. */
    fun at(lat: Double, lng: Double): JSONObject? {
        val connection = URL("https://photon.komoot.io/reverse?lat=$lat&lon=$lng&lang=en").openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            if (connection.responseCode !in 200..299) return null
            placeProperties(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (error: java.io.IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000
    }
}

/** The first place in Photon's answer that has a position. */
fun placeProperties(answer: String): JSONObject? {
    val feature = runCatching { JSONObject(answer).optJSONArray("features")?.optJSONObject(0) }.getOrNull() ?: return null
    if (feature.optJSONObject("geometry")?.optJSONArray("coordinates") == null) return null
    return feature.optJSONObject("properties")
}

/** What a pin keeps about its place (`PinGeocode` on the web). */
fun storedPlace(properties: JSONObject, lat: Double, lng: Double, now: Instant = Instant.now()): JSONObject =
    JSONObject().put("source", "photon").put("lat", lat).put("lng", lng).put("fetchedAt", now.toString()).put("properties", properties)

private fun JSONObject.word(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

private fun JSONObject.first(vararg names: String): String? = names.firstNotNullOfOrNull { word(it) }

/** The place in one line (`photonLabel`). */
fun placeLine(about: JSONObject): String {
    val primary = about.first("name", "street")
    val locality = about.first("city", "town", "village", "state")
    return listOfNotNull(primary, locality.takeIf { it != primary }, about.word("country")).joinToString(", ").ifEmpty { "Place" }
}

/**
 * The title a new pin gets at a map zoom (`photonDefaultTitleForZoom`): a country from far
 * away, a town from closer, and the street or the place's own name once the streets show.
 */
fun placeTitle(about: JSONObject, zoom: Double): String {
    val line = placeLine(about)
    val parts = line.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    fun fallback() = about.first("country", "state", "city", "town", "village", "name", "street") ?: parts.firstOrNull() ?: "Place"
    return when {
        zoom.isNaN() || zoom >= TITLE_ZOOM_TOWN -> about.first("name", "street") ?: parts.firstOrNull() ?: "Place"
        zoom < TITLE_ZOOM_COUNTRY -> about.first("country", "state") ?: parts.lastOrNull() ?: fallback()
        else -> about.first("city", "town", "village", "state", "country") ?: fallback()
    }
}

private const val TITLE_ZOOM_COUNTRY = 6.0
private const val TITLE_ZOOM_TOWN = 12.0

/** The ways to write out a place, from long to short, as `LOCATION_LABEL_PATTERNS` on the web names them. */
val PLACE_PATTERNS = listOf("street_city_region_country", "street_city_country", "city_region_country", "city_country", "region_country", "country")

/** The way that is used when a pin names none it can fill (`DEFAULT_LOCATION_LABEL_DETAIL`). */
const val DEFAULT_PLACE_PATTERN = "street_city_country"

/**
 * The patterns a place can fill, each with the place written out that way
 * (`locationLabelDetailPreviewItems`). A pattern cannot be used when a level is missing or
 * repeats the one before.
 */
fun placeNames(about: JSONObject?): Map<String, String> {
    about ?: return emptyMap()
    val levels = mapOf(
        "street" to about.first("street", "name"),
        "city" to about.first("city", "town", "village"),
        "region" to about.first("state"),
        "country" to about.first("country"),
    )
    fun write(pattern: String): String? {
        val parts = pattern.split("_").map { levels[it] ?: return null }
        return if (parts.zipWithNext().any { (a, b) -> a == b }) null else parts.joinToString(", ")
    }
    return PLACE_PATTERNS.mapNotNull { pattern -> write(pattern)?.let { pattern to it } }.toMap()
}

/** How a new place is written out (`defaultLocationLabelDetail`): street, town and country when the place has them, else the first pattern it can fill. */
fun defaultPlacePattern(about: JSONObject?): String {
    val names = placeNames(about)
    return if (DEFAULT_PLACE_PATTERN in names) DEFAULT_PLACE_PATTERN else names.keys.firstOrNull() ?: DEFAULT_PLACE_PATTERN
}

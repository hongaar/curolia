package com.curolia.app.ui.map

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/** A place found by name, as the web app's search lists them (`searchPhotonPlaces`). */
data class Place(
    val name: String,
    /** The name with its town and country, or null when that says nothing more. */
    val detail: String?,
    val lat: Double,
    val lng: Double,
    /** Two opposite corners of the place when it is an area, such as a town or a country. */
    val corners: List<LngLat> = emptyList(),
)

/** What the open search shows: what was typed, and the pins and places that match it. */
data class SearchState(
    val query: String = "",
    val pins: List<MapPin> = emptyList(),
    val places: List<Place> = emptyList(),
    /** Places are still being looked up, so it is too early to say that nothing was found. */
    val looking: Boolean = false,
)

/** Searching starts at this many letters, as on the web. */
const val SEARCH_MIN_LETTERS = 2

/** The most pins a search lists. */
private const val SEARCH_PIN_LIMIT = 20

/**
 * The map's pins whose title, text or tags hold every word of [query]. Pins whose title matches
 * come first. The web app asks the database and searches all maps; this only looks at the open map.
 */
fun searchPins(pins: List<MapPin>, query: String): List<MapPin> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.sumOf { it.length } < SEARCH_MIN_LETTERS) return emptyList()
    fun MapPin.inTitle() = words.all { title.orEmpty().lowercase().contains(it) }
    fun MapPin.anywhere(): Boolean {
        val text = listOfNotNull(title, description).plus(tags.map { it.name }).joinToString(" ").lowercase()
        return words.all { text.contains(it) }
    }
    return pins.filter { it.anywhere() }.sortedByDescending { it.inTitle() }.take(SEARCH_PIN_LIMIT)
}

/** Photon's answer to a search as places, named like the web app names them (`photonLabel`). */
fun parsePlaces(json: String): List<Place> {
    val features = JSONObject(json).optJSONArray("features") ?: return emptyList()
    return (0 until features.length()).mapNotNull { index ->
        val feature = features.getJSONObject(index)
        val at = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
        if (at.length() < 2) return@mapNotNull null
        val about = feature.optJSONObject("properties") ?: JSONObject()
        fun text(name: String) = about.optString(name).trim().ifEmpty { null }
        val primary = text("name") ?: text("street")
        val locality = text("city") ?: text("town") ?: text("village") ?: text("state")
        val parts = listOfNotNull(primary, locality.takeIf { it != primary }, text("country"))
        val extent = about.optJSONArray("extent")
        Place(
            name = parts.firstOrNull() ?: "Place",
            detail = parts.drop(1).joinToString(", ").ifEmpty { null },
            lat = at.getDouble(1),
            lng = at.getDouble(0),
            corners = if (extent != null && extent.length() == 4) {
                listOf(LngLat(extent.getDouble(0), extent.getDouble(1)), LngLat(extent.getDouble(2), extent.getDouble(3)))
            } else {
                emptyList()
            },
        )
    }
}

/** Finds places by name with Photon, the service the web app uses. Calls block. */
class PlaceSource {
    fun search(query: String): List<Place> {
        val asked = query.trim()
        if (asked.length < SEARCH_MIN_LETTERS) return emptyList()
        val url = "https://photon.komoot.io/api/?limit=8&q=" + URLEncoder.encode(asked, "UTF-8")
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("The place search answered $status")
            return parsePlaces(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000
    }
}

/** How far in the map goes for a place that is a single point. */
internal const val PLACE_ZOOM = 14.0

/** Where the map should go: bring [spots] into view, no closer than [maxZoom]. */
data class Framing(val spots: List<Spot>, val maxZoom: Double, /** Tells one request from the next. */ val serial: Int)

fun Place.framing(serial: Int): Framing =
    if (corners.size == 2) {
        Framing(corners.mapIndexed { index, corner -> Spot("corner-$index", corner.lng, corner.lat) }, GROUP_MAX_ZOOM, serial)
    } else {
        Framing(listOf(Spot("place", lng, lat)), PLACE_ZOOM, serial)
    }

package com.curolia.app.ui.pin

import java.math.BigDecimal
import java.net.URLEncoder
import org.json.JSONObject

/** Where the Directions button of a pin leads: an address of the navigation app the person chose, and that app's name. */
data class PinDirections(val url: String, val app: String)

/** The navigation apps of the Directions plugin with their names (`DIRECTIONS_PROVIDER_LABELS`); the first is used until the person chooses. */
val DIRECTIONS_APPS = linkedMapOf(
    "google_maps" to "Google Maps",
    "apple_maps" to "Apple Maps",
    "waze" to "Waze",
    "citymapper" to "Citymapper",
    "here_wego" to "HERE WeGo",
)

/** The app the person chose in the plugin's settings (`parseDirectionsUserConfig`). */
fun directionsApp(config: JSONObject?): String =
    config?.optJSONObject("directions")?.optString("provider")?.takeIf { it in DIRECTIONS_APPS } ?: DIRECTIONS_APPS.keys.first()

/** A number as JavaScript writes it in an address: without an exponent or needless zeros. */
private fun plain(number: Double): String = BigDecimal.valueOf(number).stripTrailingZeros().toPlainString()

/** The address that asks a navigation app for the way to a spot (`buildDirectionsUrl`). */
fun directionsUrl(app: String, lat: Double, lng: Double): String {
    val spot = "${plain(lat)},${plain(lng)}"
    val inQuery = URLEncoder.encode(spot, "UTF-8")
    return when (app) {
        "apple_maps" -> "https://maps.apple.com/?daddr=$inQuery&dirflg=d"
        "waze" -> "https://www.waze.com/ul?ll=$spot&navigate=yes"
        "citymapper" -> "https://citymapper.com/directions?endcoord=$spot"
        "here_wego" -> "https://wego.here.com/directions/mix//:$spot"
        else -> "https://www.google.com/maps/dir/?api=1&destination=$inQuery"
    }
}

/**
 * The Directions button for a pin, for people who have the Directions plugin on (`DirectionsPinDetailAction`).
 * [plugins] are the person's own plugins that are on, with their settings.
 */
fun pinDirections(plugins: Map<String, JSONObject>, lat: Double?, lng: Double?): PinDirections? {
    val config = plugins["directions"] ?: return null
    if (lat == null || lng == null || !lat.isFinite() || !lng.isFinite()) return null
    val app = directionsApp(config)
    return PinDirections(directionsUrl(app, lat, lng), DIRECTIONS_APPS.getValue(app))
}

/** The rows of `user_plugins` for the plugins a person has on, as their settings by the plugin's id. */
fun pluginsThatAreOn(json: String): Map<String, JSONObject> {
    val rows = org.json.JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }
        .filter { it.optBoolean("enabled") }
        .associate { it.getString("plugin_type_id") to (it.optJSONObject("config") ?: JSONObject()) }
}

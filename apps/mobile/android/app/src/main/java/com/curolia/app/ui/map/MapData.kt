package com.curolia.app.ui.map

import com.curolia.app.data.SupabaseRest
import org.json.JSONArray
import org.json.JSONObject

/** What the web app tells the native map about the map that is open. */
data class OpenMap(
    val id: String,
    val name: String,
    val emoji: String?,
    /** The map's `style` in the database: auto, street or satellite. */
    val style: String,
    /** The map's address in the app, such as `/anna/italy`. */
    val path: String,
)

data class MapPin(
    val id: String,
    val slug: String,
    val title: String?,
    val lat: Double,
    val lng: Double,
    /** The first tag's emoji and color, which the marker shows. */
    val emoji: String? = null,
    val color: Int? = null,
) {
    val look: MarkerLook get() = MarkerLook(emoji, color)
    val spot: Spot get() = Spot(id, lng, lat)
    val name: String get() = title ?: "Untitled place"
}

/** The columns and tags the map needs of each pin. */
const val PIN_COLUMNS = "id,slug,title,lat,lng,pin_tags(tags(color,icon_emoji))"

/** The rows of the `pins` table, as the REST API returns them for [PIN_COLUMNS]. */
fun parsePins(json: String): List<MapPin> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        val tag = row.optJSONArray("pin_tags")?.optJSONObject(0)?.optJSONObject("tags")
        MapPin(
            id = row.getString("id"),
            slug = row.getString("slug"),
            title = if (row.isNull("title")) null else row.getString("title").trim().ifEmpty { null },
            lat = row.getDouble("lat"),
            lng = row.getDouble("lng"),
            emoji = tag?.takeUnless { it.isNull("icon_emoji") }?.getString("icon_emoji")?.trim()?.ifEmpty { null },
            color = tag?.optString("color")?.let(::parseHexColor),
        )
    }
}

/** `#rrggbb` as an ARGB number, or null for anything else. */
fun parseHexColor(text: String): Int? {
    val hex = text.trim().removePrefix("#")
    if (hex.length != 6) return null
    return hex.toIntOrNull(16)?.let { it or (0xFF shl 24) }
}

/** One marker on the map: a pin, or the pins whose markers would sit on top of each other. */
data class Marker(val pins: List<MapPin>, val lng: Double, val lat: Double) {
    /** A group shows its first pin's marker with the number of pins. */
    val look: MarkerLook get() = pins[0].look.copy(badge = pins.size.takeIf { it > 1 })
    val key: String get() = pins[0].id
}

/** The markers to draw at [zoom], in a stable order. */
fun markersAt(pins: List<MapPin>, zoom: Double): List<Marker> {
    val byId = pins.associateBy { it.id }
    return collisionGroups(pins.map { it.spot }, zoom).map { group ->
        val center = centroid(group)
        Marker(group.map { byId.getValue(it.id) }, center.lng, center.lat)
    }
}

/** The markers as the GeoJSON the map draws. */
fun markersGeoJson(markers: List<Marker>): String {
    val features = JSONArray()
    for (marker in markers) {
        features.put(
            JSONObject()
                .put("type", "Feature")
                .put("geometry", JSONObject().put("type", "Point").put("coordinates", JSONArray().put(marker.lng).put(marker.lat)))
                .put("properties", JSONObject().put("key", marker.key).put("image", marker.look.key)),
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

/** The style to draw a map with: an address of a style, or a whole style as JSON. */
sealed interface MapStyle {
    data class Address(val url: String) : MapStyle
    data class Json(val json: String) : MapStyle
}

/** The same choices as `apps/web/src/lib/map-style.ts`. Hillshades and satellite labels are not drawn yet. */
fun mapStyle(style: String, dark: Boolean): MapStyle = when (style) {
    "street" -> MapStyle.Address("https://tiles.openfreemap.org/styles/liberty")
    "satellite" -> MapStyle.Json(SATELLITE_STYLE)
    else -> MapStyle.Address(
        if (dark) "https://tiles.openfreemap.org/styles/dark" else "https://tiles.openfreemap.org/styles/positron",
    )
}

private const val SATELLITE_STYLE = """{
  "version": 8,
  "sources": {
    "satellite": {
      "type": "raster",
      "tiles": ["https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"],
      "tileSize": 256,
      "maxzoom": 19,
      "attribution": "© Esri"
    }
  },
  "layers": [{ "id": "satellite", "type": "raster", "source": "satellite" }]
}"""

/** Reads a map's pins as the signed-in person. Calls block. */
class MapPinsSource(private val rest: SupabaseRest) {
    fun pins(mapId: String): List<MapPin> =
        parsePins(rest.get("pins?select=$PIN_COLUMNS&map_id=eq.$mapId"))
}

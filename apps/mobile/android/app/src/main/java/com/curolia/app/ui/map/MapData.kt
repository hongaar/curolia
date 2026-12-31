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

data class MapPin(val slug: String, val title: String?, val lat: Double, val lng: Double)

/** The rows of the `pins` table, as the REST API returns them. */
fun parsePins(json: String): List<MapPin> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        MapPin(
            slug = row.getString("slug"),
            title = if (row.isNull("title")) null else row.getString("title").ifEmpty { null },
            lat = row.getDouble("lat"),
            lng = row.getDouble("lng"),
        )
    }
}

/** The pins as the GeoJSON the map draws. */
fun pinsGeoJson(pins: List<MapPin>): String {
    val features = JSONArray()
    for (pin in pins) {
        features.put(
            JSONObject()
                .put("type", "Feature")
                .put("geometry", JSONObject().put("type", "Point").put("coordinates", JSONArray().put(pin.lng).put(pin.lat)))
                .put("properties", JSONObject().put("slug", pin.slug).put("title", pin.title ?: "")),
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
        parsePins(rest.get("pins?select=slug,title,lat,lng&map_id=eq.$mapId"))
}

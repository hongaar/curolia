package com.curolia.app.ui.map

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.list.coverPhoto
import com.curolia.app.ui.list.photosByPin
import com.curolia.app.ui.pin.photosToShow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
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
    /** The views the map has turned on. */
    val views: Set<MapView> = MapView.entries.toSet(),
    /** How the line between the dated pins looks, on a map that shows it. */
    val route: RouteLook? = null,
    /** The hills drawn over a street map that has terrain turned on. */
    val terrain: Terrain? = null,
    /** The satellite style with place names and borders, on a satellite map that has them turned on. */
    val labelsStyle: String? = null,
)

/**
 * The look of the route's line: dots, which are the round ends of dashes without length
 * (`pinRoutePaint` on the web, which the app's `content.json` copies).
 */
data class RouteLook(val color: String, val colorOnDark: String, val dash: List<Float>, val width: Float)

fun parseRouteLook(json: String): RouteLook? = runCatching {
    val light = JSONObject(json).getJSONObject("light")
    val dash = light.getJSONArray("line-dasharray")
    RouteLook(
        color = light.getString("line-color"),
        colorOnDark = JSONObject(json).getJSONObject("dark").getString("line-color"),
        dash = (0 until dash.length()).map { dash.getDouble(it).toFloat() },
        width = light.getDouble("line-width").toFloat(),
    )
}.getOrNull()

/** Where the terrain's heights come from and how its shade looks (`HILLSHADE_SOURCE` and `HILLSHADE_PAINT` on the web). */
data class Terrain(
    val tiles: List<String>,
    val encoding: String,
    val tileSize: Int,
    val maxZoom: Float,
    val exaggeration: Float,
    val shadow: String,
    val highlight: String,
)

fun parseTerrain(json: String): Terrain? = runCatching {
    val source = JSONObject(json).getJSONObject("source")
    val paint = JSONObject(json).getJSONObject("paint")
    val tiles = source.getJSONArray("tiles")
    Terrain(
        tiles = (0 until tiles.length()).map(tiles::getString),
        encoding = source.getString("encoding"),
        tileSize = source.getInt("tileSize"),
        maxZoom = source.getDouble("maxzoom").toFloat(),
        exaggeration = paint.getDouble("hillshade-exaggeration").toFloat(),
        shadow = paint.getString("hillshade-shadow-color"),
        highlight = paint.getString("hillshade-highlight-color"),
    )
}.getOrNull()

data class PinTag(val id: String, val name: String, val emoji: String?, val color: Int?)

/** A map the person can switch to, as the web app lists them. */
data class MapChoice(val id: String, val name: String, val emoji: String, val path: String)

fun parseMapChoices(json: String): List<MapChoice> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map {
        MapChoice(it.getString("id"), it.getString("name"), it.getString("emoji"), it.getString("path"))
    }
}

data class MapPin(
    val id: String,
    val slug: String,
    val title: String?,
    val lat: Double,
    val lng: Double,
    val tags: List<PinTag> = emptyList(),
    /** The day, or the first day, as `2026-03-04`. */
    val date: String? = null,
    val endDate: String? = null,
    /** The pin's text, in Markdown. */
    val description: String? = null,
    val hasPhoto: Boolean = false,
    /** Names the cover photo as it is now, for a pin with photos whose marker may show it. */
    val photoKey: String? = null,
) {
    /** The marker shows the first tag's emoji and color, and the cover photo once it is loaded. */
    val look: MarkerLook get() = MarkerLook(tags.firstOrNull()?.emoji, tags.firstOrNull()?.color, photo = photoKey)
    val spot: Spot get() = Spot(id, lng, lat)
    val name: String get() = title ?: "Untitled place"
}

/**
 * The pins with a name for each cover photo. [version] changes when a pin changed, so that a new
 * cover is drawn in place of the old one.
 */
fun withPhotoKeys(pins: List<MapPin>, version: Int): List<MapPin> =
    pins.map { if (it.hasPhoto) it.copy(photoKey = "${it.id}@$version") else it }

/** The pin a [MapPin.photoKey] names. */
fun photoKeyPin(key: String): String = key.substringBefore('@')

/** The columns and tags the map needs of each pin, and whether it has photos. */
const val PIN_COLUMNS = "id,slug,title,lat,lng,date,end_date,description,pin_tags(tags(id,name,color,icon_emoji)),photos(id)"

private fun JSONObject.text(name: String): String? =
    if (isNull(name)) null else getString(name).trim().ifEmpty { null }

/** The rows of the `pins` table, as the REST API returns them for [PIN_COLUMNS]. */
fun parsePins(json: String): List<MapPin> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        val links = row.optJSONArray("pin_tags") ?: JSONArray()
        MapPin(
            id = row.getString("id"),
            slug = row.getString("slug"),
            title = row.text("title"),
            lat = row.getDouble("lat"),
            lng = row.getDouble("lng"),
            tags = (0 until links.length()).mapNotNull { links.getJSONObject(it).optJSONObject("tags") }.map { tag ->
                parseTag(tag)
            },
            date = row.text("date"),
            endDate = row.text("end_date"),
            description = row.text("description"),
            hasPhoto = (row.optJSONArray("photos")?.length() ?: 0) > 0,
        )
    }
}

internal fun parseTag(tag: JSONObject) =
    PinTag(tag.getString("id"), tag.optString("name"), tag.text("icon_emoji"), tag.optString("color").let(::parseHexColor))

/** The rows of the `tags` table. */
fun parseTags(json: String): List<PinTag> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { parseTag(rows.getJSONObject(it)) }
}

/** The pins that have any of the chosen tags, or every pin when none is chosen (`filterPinsByTags` on the web). */
fun filterByTags(pins: List<MapPin>, tagIds: Set<String>): List<MapPin> =
    if (tagIds.isEmpty()) pins else pins.filter { pin -> pin.tags.any { it.id in tagIds } }

/**
 * A pin's day or days as the web app words them (`formatPinDateRange`): "4 March 2026",
 * "4 – 9 March 2026", "28 March – 2 April 2026". With [shortMonth] the months are "Mar".
 */
fun pinDates(date: String?, endDate: String?, locale: Locale = Locale.getDefault(), shortMonth: Boolean = false): String? {
    val start = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val end = endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    fun format(pattern: String, day: LocalDate) =
        DateTimeFormatter.ofPattern(if (shortMonth) pattern.replace("MMMM", "MMM") else pattern, locale).format(day)
    return when {
        end == null || end == start -> format("d MMMM yyyy", start)
        start.year == end.year && start.month == end.month -> "${format("d", start)} – ${format("d MMMM yyyy", end)}"
        start.year == end.year -> "${format("d MMMM", start)} – ${format("d MMMM yyyy", end)}"
        else -> "${format("d MMMM yyyy", start)} – ${format("d MMMM yyyy", end)}"
    }
}

/** Markdown as plain reading text, for the short preview in the pin sheet. */
fun plainText(markdown: String): String =
    markdown
        .replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
        .replace(Regex("""\[([^\]]*)]\([^)]*\)"""), "$1")
        .replace(Regex("""(?m)^\s{0,3}(#{1,6}|>|[-*+]|\d+\.)\s+"""), "")
        .replace(Regex("""(\*\*|__|\*|_|`)"""), "")
        .replace(Regex("""\n{2,}"""), "\n")
        .trim()

/** Dark text on light colors and light text on dark ones, by the web's rule (`contrastingForeground`). */
fun needsDarkText(color: Int): Boolean {
    val red = color shr 16 and 0xFF
    val green = color shr 8 and 0xFF
    val blue = color and 0xFF
    return (0.2126 * red + 0.7152 * green + 0.0722 * blue) / 255 > 0.62
}

/** `#rrggbb` as an ARGB number, or null for anything else. */
fun parseHexColor(text: String): Int? {
    val hex = text.trim().removePrefix("#")
    if (hex.length != 6) return null
    return hex.toIntOrNull(16)?.let { it or (0xFF shl 24) }
}

/** One marker on the map: a pin, or the pins whose markers would sit on top of each other. */
data class Marker(val pins: List<MapPin>, val lng: Double, val lat: Double, val selected: Boolean = false) {
    /** A group shows its first pin's marker with the number of pins. */
    val look: MarkerLook get() = pins[0].look.copy(badge = pins.size.takeIf { it > 1 }, selected = selected)
    val key: String get() = pins[0].id
}

/** The markers to draw at [zoom], in a stable order. The open pin's marker stands for its group. */
fun markersAt(pins: List<MapPin>, zoom: Double, selectedId: String? = null): List<Marker> {
    val byId = pins.associateBy { it.id }
    return collisionGroups(pins.map { it.spot }, zoom).map { group ->
        val center = centroid(group)
        val members = group.map { byId.getValue(it.id) }
        val selected = members.any { it.id == selectedId }
        Marker(if (selected) members.sortedByDescending { it.id == selectedId } else members, center.lng, center.lat, selected)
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

/**
 * The same choices as `apps/web/src/lib/map-style.ts`. [labelsStyle] is the satellite style with
 * place names, for a map that has them on; terrain is added to the street map once it is loaded.
 */
fun mapStyle(style: String, dark: Boolean, labelsStyle: String? = null): MapStyle = when (style) {
    "street" -> MapStyle.Address("https://tiles.openfreemap.org/styles/liberty")
    "satellite" -> MapStyle.Json(labelsStyle ?: SATELLITE_STYLE)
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

/** Reads a map's pins and tags as the signed-in person. Calls block. */
/** Storage signs this many addresses in one request. */
private const val SIGN_COVERS_AT_ONCE = 100

class MapSource(private val rest: SupabaseRest) {
    fun pins(mapId: String): List<MapPin> =
        parsePins(rest.get("pins?select=$PIN_COLUMNS&map_id=eq.$mapId"))

    /** The address of each pin's cover photo, for the pins that have photos. */
    fun covers(mapId: String): Map<String, String> {
        val photos = photosByPin(
            rest.get("photos?select=id,pin_id,storage_path,external_ref,width,height,is_cover&map_id=eq.$mapId&order=sort_order"),
        ).mapValues { (_, own) -> coverPhoto(own) }
        val signed = photos.values.mapNotNull { it?.storagePath }.chunked(SIGN_COVERS_AT_ONCE)
            .fold(emptyMap<String, String>()) { all, paths -> all + rest.signedPhotoUrls(paths) }
        return photos.mapNotNull { (pinId, cover) ->
            cover?.let { photosToShow(listOf(it), signed).firstOrNull() }?.let { pinId to it.url }
        }.toMap()
    }

    /** Puts a tag on a pin or takes it off, as the web's marker menu does. */
    fun tagPin(pinId: String, tagId: String, on: Boolean) {
        if (on) {
            rest.insert("pin_tags", JSONArray().put(JSONObject().put("pin_id", pinId).put("tag_id", tagId)))
        } else {
            rest.delete("pin_tags?pin_id=eq.$pinId&tag_id=eq.$tagId")
        }
    }

    fun deletePin(pinId: String) {
        rest.delete("pins?id=eq.$pinId")
    }

    fun tags(mapId: String): List<PinTag> =
        parseTags(rest.get("tags?select=id,name,color,icon_emoji&map_id=eq.$mapId&order=name"))
}

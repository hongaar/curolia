package com.curolia.app.ui.map

import android.util.Log
import com.curolia.app.data.SupabaseRest
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/*
 * Explore: the chips of the experimental plugins (places and routes around the map's middle).
 * The categories, their filters, icons and the look of the results are the web's own, written
 * into `content.json` by `android-content.ts`. What is asked of the Edge Functions and how a
 * result becomes a pin follow `explore-edge.ts`, `explore-services.ts` and
 * `explore-detail-side-sheet.tsx` on the web, so change them together.
 */

/** One chip, as a plugin declares it in its `exploreCategories`. */
data class ExploreCategory(
    val id: String,
    val label: String,
    /** The color of its results on the map, as the plugin wrote it. */
    val color: String,
    val plugin: String,
    /** Whether it makes routes, which are asked for by hand as well. */
    val routes: Boolean,
    /** The icon's shapes as SVG paths on a 24 by 24 grid. */
    val icon: List<String>,
    val filters: List<ExploreFilter>,
)

sealed interface ExploreFilter {
    val id: String
    val label: String

    /** One of a few named options (the web's `single` and `ranking`). */
    data class Choice(override val id: String, override val label: String, val options: List<Pair<String, String>>, val default: String) : ExploreFilter

    /** A distance in meters, chosen on a slider. */
    data class Distance(override val id: String, override val label: String, val default: Double, val min: Double, val max: Double, val step: Double) : ExploreFilter
}

/** How the results are drawn on the map (`EXPLORE_LAYER_LOOK` on the web). */
data class ExploreLook(
    val fallbackColor: String,
    val poiRadius: Float,
    val poiSelectedRadius: Float,
    val poiStrokeWidth: Float,
    val poiStrokeColor: String,
    val poiOpacity: Float,
    val routeWidth: Float,
    val routeSelectedWidth: Float,
    val routeOpacity: Float,
    val clusterRadius: Float,
    val clusterColor: String,
    val clusterStrokeWidth: Float,
    val clusterStrokeColor: String,
    val clusterOpacity: Float,
    val clusterTextSize: Float,
    val clusterTextColor: String,
)

/** What `content.json` says about Explore, cut down to the plugins the person has on. */
data class ExploreSetup(val categories: List<ExploreCategory>, /** How many chips show before "more". */ val teaser: Int, val look: ExploreLook)

fun parseExplore(text: String): ExploreSetup {
    val all = JSONObject(text)
    val look = all.getJSONObject("look")
    val poi = look.getJSONObject("poi")
    val route = look.getJSONObject("route")
    val cluster = look.getJSONObject("cluster")
    val categories = all.getJSONArray("categories")
    return ExploreSetup(
        categories = (0 until categories.length()).map(categories::getJSONObject).map { category ->
            val filters = category.getJSONArray("filters")
            val icon = category.getJSONArray("icon")
            ExploreCategory(
                id = category.getString("id"),
                label = category.getString("label"),
                color = category.getString("color"),
                plugin = category.getString("plugin"),
                routes = category.getString("variant") == "route",
                icon = (0 until icon.length()).map(icon::getString),
                filters = (0 until filters.length()).map(filters::getJSONObject).mapNotNull(::parseFilter),
            )
        },
        teaser = all.optInt("teaser", 3),
        look = ExploreLook(
            fallbackColor = look.getString("fallbackColor"),
            poiRadius = poi.getDouble("radius").toFloat(),
            poiSelectedRadius = poi.getDouble("selectedRadius").toFloat(),
            poiStrokeWidth = poi.getDouble("strokeWidth").toFloat(),
            poiStrokeColor = poi.getString("strokeColor"),
            poiOpacity = poi.getDouble("opacity").toFloat(),
            routeWidth = route.getDouble("width").toFloat(),
            routeSelectedWidth = route.getDouble("selectedWidth").toFloat(),
            routeOpacity = route.getDouble("opacity").toFloat(),
            clusterRadius = cluster.getDouble("radius").toFloat(),
            clusterColor = cluster.getString("color"),
            clusterStrokeWidth = cluster.getDouble("strokeWidth").toFloat(),
            clusterStrokeColor = cluster.getString("strokeColor"),
            clusterOpacity = cluster.getDouble("opacity").toFloat(),
            clusterTextSize = cluster.getDouble("textSize").toFloat(),
            clusterTextColor = cluster.getString("textColor"),
        ),
    )
}

/** A filter of a kind the app does not draw (the web's `multi`, which no plugin uses yet) is left out. */
private fun parseFilter(filter: JSONObject): ExploreFilter? = when (filter.getString("kind")) {
    "single", "ranking" -> {
        val options = filter.getJSONArray("options")
        ExploreFilter.Choice(
            filter.getString("id"),
            filter.getString("label"),
            (0 until options.length()).map(options::getJSONObject).map { it.getString("id") to it.getString("label") },
            filter.getString("defaultValue"),
        )
    }
    "distance" -> ExploreFilter.Distance(
        filter.getString("id"),
        filter.getString("label"),
        filter.getDouble("defaultValue"),
        filter.getDouble("minMeters"),
        filter.getDouble("maxMeters"),
        filter.getDouble("stepMeters"),
    )
    else -> null
}

/** The values a category starts with: text for a choice, meters for a distance. */
fun ExploreCategory.defaults(): Map<String, Any> = filters.associate {
    it.id to when (it) {
        is ExploreFilter.Choice -> it.default
        is ExploreFilter.Distance -> it.default
    }
}

enum class ExploreKind { Place, Route, Cluster }

/** One result: a place, a route, or a number of places too close together to tell apart. */
data class ExploreEntry(
    val id: String,
    val categoryId: String,
    val title: String,
    val kind: ExploreKind,
    val subtitle: String? = null,
    /** How far from the middle of the map, when known. */
    val distanceMeters: Double? = null,
    /** Where a place or cluster is. */
    val at: LngLat? = null,
    /** The way a route goes. */
    val line: List<LngLat> = emptyList(),
    val placeId: String? = null,
    /** How many places a cluster stands for. */
    val count: Int = 0,
    val savedBy: Int? = null,
    val type: String? = null,
    val rating: Double? = null,
    /** Whether the result came with its details. */
    val detailed: Boolean = false,
    /** Whether the place comes from the shared set of places, which gets a line about it. */
    val shared: Boolean = false,
    val profile: String? = null,
    val routeMeters: Double? = null,
    val ascentMeters: Double? = null,
    val durationSeconds: Double? = null,
)

fun parseExploreEntries(rows: JSONArray): List<ExploreEntry> = (0 until rows.length()).map(rows::getJSONObject).mapNotNull { row ->
    val geometry = row.optJSONObject("geometry") ?: return@mapNotNull null
    val detail = row.optJSONObject("detail")
    val preview = row.optJSONObject("preview")
    val kind = when (row.optString("featureKind")) {
        "place" -> ExploreKind.Place
        "route" -> ExploreKind.Route
        "cluster" -> ExploreKind.Cluster
        else -> return@mapNotNull null
    }
    val line = geometry.optJSONArray("coordinates")?.let { points ->
        (0 until points.length()).map(points::getJSONArray).map { LngLat(it.getDouble(0), it.getDouble(1)) }
    }.orEmpty()
    fun JSONObject.number(name: String): Double? = if (has(name) && !isNull(name)) optDouble(name).takeIf { !it.isNaN() } else null
    fun JSONObject.word(name: String): String? = if (has(name) && !isNull(name)) optString(name).takeIf { it.isNotBlank() } else null
    ExploreEntry(
        id = row.getString("id"),
        categoryId = row.getString("categoryId"),
        title = row.optString("title"),
        kind = kind,
        subtitle = row.word("subtitle"),
        distanceMeters = row.number("distanceMeters"),
        at = if (kind == ExploreKind.Route) null else LngLat(geometry.getDouble("lng"), geometry.getDouble("lat")),
        line = line,
        placeId = row.word("placeId"),
        count = row.optInt("count"),
        savedBy = detail?.number("pinCount")?.toInt()?.takeIf { kind == ExploreKind.Place },
        type = preview?.word("categoryLabel"),
        rating = preview?.number("rating"),
        detailed = detail != null,
        shared = kind == ExploreKind.Place && detail?.optJSONObject("metadata") != null,
        profile = detail?.word("profile"),
        routeMeters = detail?.number("distanceMeters")?.takeIf { kind == ExploreKind.Route },
        ascentMeters = detail?.number("ascentMeters"),
        durationSeconds = detail?.number("durationSeconds"),
    )
}

/** A later page's entry replaces the one with the same id (`mergeExploreEntries` on the web). */
fun mergeExploreEntries(have: List<ExploreEntry>, more: List<ExploreEntry>): List<ExploreEntry> {
    val byId = LinkedHashMap<String, ExploreEntry>()
    for (entry in have) byId[entry.id] = entry
    for (entry in more) byId[entry.id] = entry
    return byId.values.toList()
}

/** `formatExploreDistanceMeters` on the web. */
fun exploreDistance(meters: Double): String =
    if (meters < 1000) "${meters.roundToInt()} m" else String.format(Locale.US, "%.1f km", meters / 1000)

/** The "Details" of a result, in the words and order of the web's sheet. */
fun exploreFacts(entry: ExploreEntry): List<Pair<String, String>> = buildList {
    if (entry.kind == ExploreKind.Place && entry.detailed) {
        if (entry.savedBy != null && entry.savedBy > 0) add("Saved by" to "${entry.savedBy} traveler${if (entry.savedBy == 1) "" else "s"}")
        if (entry.type != null) add("Type" to entry.type)
        if (entry.rating != null) add("Rating" to entry.rating.toString().removeSuffix(".0"))
    }
    if (entry.kind == ExploreKind.Route && entry.detailed) {
        add("Distance" to String.format(Locale.US, "%.1f km", (entry.routeMeters ?: 0.0) / 1000))
        if (entry.ascentMeters != null) add("Ascent" to "${entry.ascentMeters.roundToInt()} m")
    }
}

/** The part of the world the map shows, which the results are asked for. */
data class ExploreView(val center: LngLat, val zoom: Double, val west: Double, val south: Double, val east: Double, val north: Double) {
    /** The same for views that differ by less than a result would (`exploreViewportSyncKey` on the web). */
    fun key(): String = listOf(west, south, east, north).joinToString("|") { rounded(it, 3) } +
        "|${rounded(zoom, 2)}|${rounded(center.lng, 3)}|${rounded(center.lat, 3)}"

    fun bounds(): JSONObject = JSONObject().put("west", west).put("south", south).put("east", east).put("north", north)
}

private fun rounded(value: Double, decimals: Int): String = String.format(Locale.US, "%.${decimals}f", value)

/** What the map draws for the results: the places, the routes and the clusters, each as GeoJSON. */
data class ExploreGeoJson(val places: String, val routes: String, val clusters: String)

fun exploreGeoJson(entries: List<ExploreEntry>, selectedId: String?, colorOf: (categoryId: String) -> String): ExploreGeoJson {
    fun collection(features: List<JSONObject>) = JSONObject().put("type", "FeatureCollection").put("features", JSONArray(features)).toString()
    fun feature(entry: ExploreEntry, geometry: JSONObject) = JSONObject()
        .put("type", "Feature")
        .put(
            "properties",
            JSONObject()
                .put("entryId", entry.id)
                .put("color", colorOf(entry.categoryId))
                .put("selected", entry.id == selectedId)
                .put("count", entry.count),
        )
        .put("geometry", geometry)
    fun point(at: LngLat) = JSONObject().put("type", "Point").put("coordinates", JSONArray(listOf(at.lng, at.lat)))
    return ExploreGeoJson(
        places = collection(entries.filter { it.kind == ExploreKind.Place && it.at != null }.map { feature(it, point(it.at!!)) }),
        routes = collection(
            entries.filter { it.kind == ExploreKind.Route && it.line.size > 1 }.map { entry ->
                feature(entry, JSONObject().put("type", "LineString").put("coordinates", JSONArray(entry.line.map { JSONArray(listOf(it.lng, it.lat)) })))
            },
        ),
        clusters = collection(entries.filter { it.kind == ExploreKind.Cluster && it.at != null }.map { feature(it, point(it.at!!)) }),
    )
}

/** The pin a saved place becomes (`ExploreDetailSideSheet` on the web). */
fun explorePinRow(mapId: String, entry: ExploreEntry): JSONObject? {
    val at = when (entry.kind) {
        ExploreKind.Place -> entry.at?.takeIf { entry.placeId != null }
        ExploreKind.Route -> entry.line.firstOrNull()
        ExploreKind.Cluster -> null
    } ?: return null
    val row = JSONObject().put("map_id", mapId).put("title", entry.title).put("lat", at.lat).put("lng", at.lng)
    if (entry.kind == ExploreKind.Place) row.put("place_id", entry.placeId)
    return row
}

/** What the Route plugin keeps with the pin of a saved route. */
fun exploreRouteData(entry: ExploreEntry, savedAt: String): JSONObject = JSONObject()
    .put("schemaVersion", 1)
    .put("profile", entry.profile ?: "hiking")
    .put("distanceMeters", entry.routeMeters ?: 0.0)
    .apply {
        if (entry.ascentMeters != null) put("ascentMeters", entry.ascentMeters)
        if (entry.durationSeconds != null) put("durationSeconds", entry.durationSeconds)
    }
    .put("coordinates", JSONArray(entry.line.map { JSONArray(listOf(it.lng, it.lat)) }))
    .put("savedAt", savedAt)

/** The longest route that may be asked for, and the shortest (`resolveMaxDistanceMeters` on the web). */
fun exploreMaxDistance(values: Map<String, Any>): Double =
    ((values["maxDistance"] as? Number)?.toDouble() ?: 5000.0).coerceIn(1000.0, 50_000.0)

/** Asks the Edge Functions for results and saves one as a pin. */
class ExploreSource(private val rest: SupabaseRest) {
    /**
     * The results of [category] for [view]. Places come a page at a time, and [onPage] hears what
     * is there so far; a page that fails keeps the ones before it.
     */
    fun results(category: ExploreCategory, values: Map<String, Any>, view: ExploreView, onPage: (List<ExploreEntry>) -> Boolean = { true }): List<ExploreEntry> {
        val center = JSONObject().put("lng", view.center.lng).put("lat", view.center.lat)
        if (category.routes) {
            val answer = JSONObject(
                rest.callFunction(
                    "route",
                    JSONObject()
                        .put("action", "generate")
                        .put("bounds", view.bounds())
                        .put("categoryId", category.id)
                        .put("profile", if (category.id == "route:cycling") "cycling" else "hiking")
                        .put("maxDistanceMeters", exploreMaxDistance(values))
                        .put("mapCenter", center),
                ),
            )
            return parseExploreEntries(answer.optJSONArray("entries") ?: JSONArray())
        }
        var found = emptyList<ExploreEntry>()
        var ask: JSONObject? = JSONObject()
            .put("bounds", view.bounds())
            .put("zoom", view.zoom)
            .put("categoryId", category.id)
            .put("mapCenter", center)
            .put("hiddenGems", values["hiddenGems"] == "gems")
        while (ask != null) {
            val page = runCatching { JSONObject(rest.callFunction("places", ask!!.put("action", "explore_static"))) }
                .getOrElse { JSONObject().put("error", "$it") }
            if (page.has("error")) {
                Log.w("CuroliaMap", "Explore's places not loaded: ${page.optString("error")}")
                break
            }
            found = mergeExploreEntries(found, parseExploreEntries(page.optJSONArray("entries") ?: JSONArray()))
            // Nobody waits for the rest once the map has moved on.
            if (!onPage(found)) break
            val next = page.optString("continuation").takeIf { page.optBoolean("hasMore") && it.isNotEmpty() }
            ask = next?.let { JSONObject().put("continuation", it) }
        }
        return found
    }

    /** Makes the pin of a place or route and gives the new pin's id. */
    fun save(mapId: String, entry: ExploreEntry): String {
        val row = explorePinRow(mapId, entry) ?: error("Nothing to save")
        val pin = JSONArray(rest.insertReturning("pins", row)).getJSONObject(0).getString("id")
        if (entry.kind == ExploreKind.Route) {
            rest.insert(
                "plugin_entity_data",
                JSONArray().put(
                    JSONObject()
                        .put("map_id", mapId)
                        .put("entity_type", "pin")
                        .put("entity_id", pin)
                        .put("plugin_type_id", "route")
                        .put("data", exploreRouteData(entry, Instant.now().toString())),
                ),
            )
        }
        return pin
    }
}

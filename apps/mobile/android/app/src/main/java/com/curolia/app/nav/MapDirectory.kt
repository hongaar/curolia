package com.curolia.app.nav

import com.curolia.app.ui.mapsettings.DEFAULT_MAP_ICON
import com.curolia.app.ui.mapsettings.ViewChoices
import com.curolia.app.ui.mapsettings.viewChoices
import org.json.JSONArray
import org.json.JSONObject

/** A map as the router knows it: enough to open it and to name it in a list. */
data class KnownMap(
    val id: String,
    val name: String,
    val slug: String,
    val ownerId: String,
    /** The first part of the map's address: the profile URL of who made it. */
    val ownerSlug: String,
    val emoji: String?,
    val style: String,
    val description: String?,
    val views: ViewChoices,
    /** Whether the signed-in person is a member of it; false for someone else's public map. */
    val member: Boolean,
    /** The map's own choices for what is drawn over its tiles, from its settings. */
    val route: Boolean = false,
    val terrain: Boolean = false,
    val satelliteLabels: Boolean = false,
) {
    val path: String get() = "/$ownerSlug/$slug"

    /** The address a switch to this map leads to: the look it opens with (`mapSwitchHref` on the web). */
    val homePath: String get() = "$path/${views.default.id}"
}

/** Where the app remembers the map the person had open last, as the web app does in the browser. */
interface LastMap {
    fun read(): String?
    fun write(id: String)
}

/** What the database is asked, so tests can answer for it. */
interface MapRows {
    /** The signed-in person's id, or null. */
    fun userId(): String?

    /** Their email address, or null. */
    fun userEmail(): String?
    fun get(pathAndQuery: String): String
    fun rpc(name: String, arguments: JSONObject): String
}

private const val MAP_COLUMNS = "id,name,slug,created_by_user_id,icon_emoji,style,description,default_map_view,enabled_map_views,visibility,show_pin_route,style_hillshades,style_satellite_labels"

/**
 * Works out which map an address means, by the rules of the web app's `MapProvider`
 * (`apps/web/src/providers/map-provider.tsx`), so change both together: the person's own maps
 * first, then someone else's public or unlisted map, also under an address it had before.
 */
class MapDirectory(private val rows: MapRows, private val lastMap: LastMap) {
    private var members: List<KnownMap>? = null
    private var roles: Map<String, String> = emptyMap()

    /** The maps the signed-in person is a member of; empty when signed out. Read once, until [forget]. */
    @Synchronized
    fun memberMaps(): List<KnownMap> {
        members?.let { return it }
        val userId = rows.userId() ?: return emptyList()
        val found = JSONArray(rows.get("map_members?select=map_id,role,maps($MAP_COLUMNS)&user_id=eq.$userId"))
        val rows = (0 until found.length()).map(found::getJSONObject)
        val maps = rows.mapNotNull { it.optJSONObject("maps") }
        roles = rows.mapNotNull { row -> row.text("role")?.let { row.getString("map_id") to it } }.toMap()
        val slugs = ownerSlugs(maps.map { it.getString("created_by_user_id") })
        return maps.map { parseMap(it, slugs[it.getString("created_by_user_id")] ?: "", member = true) }.also { members = it }
    }

    /** Has the maps read again, after one was added, renamed, shared or deleted. */
    @Synchronized
    fun forget() {
        members = null
        roles = emptyMap()
    }

    /** The map at `/profile/map`, or null when there is none the person may see. */
    fun find(profile: String, map: String): KnownMap? {
        val mine = memberMaps()
        mine.firstOrNull { it.ownerSlug.equals(profile.trim(), ignoreCase = true) && it.slug.equals(map.trim(), ignoreCase = true) }?.let { return remember(it) }
        val owner = resolveProfile(profile) ?: return null
        val mapId = resolveMap(owner.first, map) ?: return null
        mine.firstOrNull { it.id == mapId }?.let { return remember(it) }
        val public = JSONArray(rows.get("maps?select=$MAP_COLUMNS&id=eq.$mapId&visibility=in.(public,unlisted)"))
        return public.optJSONObject(0)?.let { parseMap(it, owner.second, member = false) }
    }

    /** The map that opens for a signed-in person at `/`: the last one, else their default, else their first. */
    fun home(): KnownMap? {
        val mine = memberMaps()
        if (mine.isEmpty()) return null
        lastMap.read()?.let { last -> mine.firstOrNull { it.id == last } }?.let { return it }
        val default = runCatching {
            JSONArray(rows.get("profiles?select=default_map_id&id=eq.${rows.userId()}")).optJSONObject(0)?.text("default_map_id")
        }.getOrNull()
        return remember(mine.firstOrNull { it.id == default } ?: mine.first())
    }

    /** The signed-in person's role on a map: "owner", "editor", "viewer", or null. Read with the maps, so it costs no request. */
    @Synchronized
    fun role(mapId: String): String? {
        memberMaps()
        return roles[mapId]
    }

    private fun remember(map: KnownMap): KnownMap = map.also { if (it.member) lastMap.write(it.id) }

    /** A profile's id and current URL, also for a URL it had before. */
    fun resolveProfile(slug: String): Pair<String, String>? {
        val needle = slug.trim().lowercase().ifEmpty { return null }
        val row = JSONArray(rows.rpc("resolve_profile_slug", JSONObject().put("p_slug", needle))).optJSONObject(0) ?: return null
        return row.getString("profile_id") to row.getString("canonical_slug")
    }

    private fun resolveMap(ownerId: String, slug: String): String? {
        val needle = enc(slug.trim().lowercase().ifEmpty { return null })
        JSONArray(rows.get("maps?select=id&created_by_user_id=eq.$ownerId&slug=eq.$needle")).optJSONObject(0)?.let { return it.getString("id") }
        return JSONArray(rows.get("map_slug_redirects?select=map_id&owner_id=eq.$ownerId&slug=eq.$needle")).optJSONObject(0)?.getString("map_id")
    }

    private fun ownerSlugs(ownerIds: List<String>): Map<String, String> {
        val ids = ownerIds.distinct()
        if (ids.isEmpty()) return emptyMap()
        val found = JSONArray(rows.rpc("profile_slugs", JSONObject().put("p_ids", JSONArray(ids))))
        return (0 until found.length()).map { found.getJSONObject(it) }.associate { it.getString("id") to it.getString("slug") }
    }
}

private fun enc(text: String) = java.net.URLEncoder.encode(text, "UTF-8")

private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

internal fun parseMap(row: JSONObject, ownerSlug: String, member: Boolean) = KnownMap(
    id = row.getString("id"),
    name = row.getString("name"),
    slug = row.getString("slug"),
    ownerId = row.getString("created_by_user_id"),
    ownerSlug = ownerSlug,
    emoji = row.text("icon_emoji"),
    style = row.text("style") ?: "street",
    description = row.text("description"),
    views = viewChoices(row.text("default_map_view"), row.optJSONObject("enabled_map_views")),
    member = member,
    route = row.optBoolean("show_pin_route", false),
    terrain = row.optBoolean("style_hillshades", false),
    satelliteLabels = row.optBoolean("style_satellite_labels", false),
)

/** The maps to switch to, as the screens read them (`nativeMapChoices` on the web). */
fun mapChoices(maps: List<KnownMap>): String = JSONArray(
    maps.map { JSONObject().put("id", it.id).put("name", it.name).put("emoji", it.emoji ?: DEFAULT_MAP_ICON).put("path", it.homePath) },
).toString()

/** The looks a map has turned on, such as `map,gallery` (`nativeMapViews` on the web). */
fun mapViews(map: KnownMap): String = com.curolia.app.ui.mapsettings.ViewKind.entries.filter { it in map.views.enabled }.joinToString(",") { it.id }

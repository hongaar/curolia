package com.curolia.app.ui.mapsettings

import com.curolia.app.data.SupabaseRest
import java.time.Instant
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** A plugin the person has on and that has settings for a map, as the web app names it. */
data class MapPlugin(val id: String, val title: String, val description: String)

/** The list the web app passes, as JSON. */
fun parseMapPlugins(json: String): List<MapPlugin> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }
        .map { MapPlugin(it.getString("id"), it.getString("title"), it.getString("description")) }
}

/** What a map keeps about a plugin: its row in `map_plugins`. */
class MapPluginRow(val enabled: Boolean, val config: JSONObject)

/** Something about a plugin that a map's owner turns on or off. */
enum class PluginSwitch { OnMap, Anonymous, Feed, AutoLookup }

/** @param open Whether it can be changed now. */
data class SwitchLook(val switch: PluginSwitch, val title: String, val hint: String, val on: Boolean, val open: Boolean = true)

/** Asks the POI plugin to look for a place whenever a pin is put down or moved (`sync-jobs.ts`). */
private const val PIN_COORDINATES_CHANGED = "pin_coordinates_changed"

private val FEED_TOKEN = Regex("[0-9a-f-]{36}", RegexOption.IGNORE_CASE)

/** The key in the plugin's settings for letting visitors take part who are not signed in. */
private fun anonymousKey(plugin: String) = if (plugin == "comments") "allowAnonymousComments" else "allowAnonymousReactions"

/**
 * The switches of a plugin on a map, by the rules and in the words of each plugin's
 * `map-settings-panel.tsx`, so change them together. Null for a plugin whose settings are more
 * than switches, which the web's page shows. A map without a [row] has never changed anything.
 */
fun pluginSwitches(plugin: String, row: MapPluginRow?): List<SwitchLook>? {
    val config = row?.config ?: JSONObject()
    val onMap = row?.enabled ?: true
    return when (plugin) {
        "comments" -> listOf(
            SwitchLook(
                PluginSwitch.OnMap,
                "Comments on this map",
                "When off, pins on this map do not show comments or the comment form.",
                onMap,
            ),
            SwitchLook(
                PluginSwitch.Anonymous,
                "Allow signed-out visitors to comment",
                "When enabled on a public map, visitors who are not signed in can leave comments. They must enter a " +
                    "display name (remembered on this device).",
                config.opt(anonymousKey(plugin)) == true,
                open = onMap,
            ),
        )
        "reactions" -> listOf(
            SwitchLook(
                PluginSwitch.OnMap,
                "Reactions on this map",
                "When off, pins on this map do not show reactions or the reaction picker.",
                onMap,
            ),
            SwitchLook(
                PluginSwitch.Anonymous,
                "Allow signed-out visitors to react",
                "When enabled on a public map, visitors who are not signed in can add emoji reactions to pins.",
                config.opt(anonymousKey(plugin)) == true,
                open = onMap,
            ),
        )
        "open-meteo" -> listOf(
            SwitchLook(
                PluginSwitch.OnMap,
                "Show weather on pins",
                "Pins show Open-Meteo weather: current conditions when no date is set, historical averages when dates are set.",
                onMap,
            ),
        )
        "lastfm" -> listOf(
            SwitchLook(
                PluginSwitch.OnMap,
                "Show Last.fm on pins",
                "When enabled, pin pages on this map load your most-scrobbled tracks for each pin's date range.",
                onMap,
            ),
        )
        "ical" -> listOf(
            SwitchLook(
                PluginSwitch.Feed,
                "Publish as iCalendar file",
                "Anyone with the secret link can subscribe in Apple Calendar, Google Calendar, etc. The URL is not guessable.",
                config.opt("publishFeed") == true,
            ),
        )
        "poi" -> listOf(
            SwitchLook(
                PluginSwitch.AutoLookup,
                "Auto-lookup nearby places",
                "When a new pin is placed on this map, automatically look up and attach nearby place information. The " +
                    "closest matching place within range is linked.",
                PIN_COORDINATES_CHANGED in texts(config.optJSONArray("syncEvents")),
            ),
        )
        else -> null
    }
}

private fun texts(array: JSONArray?): List<String> = (0 until (array?.length() ?: 0)).map { array!!.optString(it) }

/** The map's row after a switch was turned; whatever else the plugin keeps there stays. */
fun turned(plugin: String, switch: PluginSwitch, on: Boolean, row: MapPluginRow?, newToken: () -> String): MapPluginRow {
    val config = JSONObject((row?.config ?: JSONObject()).toString())
    val onMap = row?.enabled ?: true
    return when (switch) {
        PluginSwitch.OnMap -> MapPluginRow(on, config)
        PluginSwitch.Anonymous -> MapPluginRow(onMap, config.put(anonymousKey(plugin), on))
        PluginSwitch.Feed -> {
            config.put("publishFeed", on)
            // A feed that was published before keeps its address.
            if (on && storedToken(config) == null) config.put("feedToken", newToken())
            MapPluginRow(true, config)
        }
        PluginSwitch.AutoLookup ->
            MapPluginRow(true, config.put("syncEvents", JSONArray(if (on) listOf(PIN_COORDINATES_CHANGED) else emptyList<String>())))
    }
}

private fun storedToken(config: JSONObject): String? = config.optString("feedToken").takeIf { FEED_TOKEN.matches(it) }

/** The secret of the map's calendar feed while it is published (the plugin's `ical-feed-url.ts`). */
fun feedToken(row: MapPluginRow?): String? =
    row?.config?.takeIf { it.opt("publishFeed") == true }?.let { storedToken(it) }

fun parseMapPluginRows(json: String): Map<String, MapPluginRow> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.associate {
        it.getString("plugin_type_id") to MapPluginRow(it.optBoolean("enabled", true), it.optJSONObject("config") ?: JSONObject())
    }
}

/** Reads and changes what a map keeps about its plugins. Calls block. */
class MapPluginsSource(private val rest: SupabaseRest) {
    /** Where the map's calendar feed can be read, while it is published. */
    fun feedAddress(row: MapPluginRow?): String? = feedToken(row)?.let { rest.functionUrl("ical-feed") + "?token=" + it }

    fun rows(mapId: String): Map<String, MapPluginRow> =
        parseMapPluginRows(rest.get("map_plugins?select=plugin_type_id,enabled,config&map_id=eq.$mapId"))

    /** Turns a switch on what the map keeps now, which a plugin may have changed by itself meanwhile. */
    fun turn(mapId: String, plugin: String, switch: PluginSwitch, on: Boolean): MapPluginRow {
        val next = turned(plugin, switch, on, rows(mapId)[plugin]) { UUID.randomUUID().toString() }
        rest.upsert(
            "map_plugins",
            "map_id,plugin_type_id",
            JSONObject()
                .put("map_id", mapId)
                .put("plugin_type_id", plugin)
                .put("enabled", next.enabled)
                .put("config", next.config)
                .put("status", "connected")
                .put("updated_at", Instant.now().toString()),
        )
        return next
    }
}

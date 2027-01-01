package com.curolia.app.ui.mapsettings

import com.curolia.app.data.SupabaseRest
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

const val MAX_MAP_DESCRIPTION_LENGTH = 500

/** Shown for a map without an icon of its own (`defaultMapIcon` on the web). */
const val DEFAULT_MAP_ICON = "📔"

/** The look of a map's tiles, with the web's names (`MAP_STYLE_PRESET_LABELS`). */
enum class MapStyle(val id: String, val label: String, val hint: String) {
    Street("street", "Street", "Detailed streets"),
    Minimal("auto", "Minimal", "Light or dark"),
    Satellite("satellite", "Satellite", "Aerial imagery"),
}

/** Anything but street and satellite is the minimal look (`normalizeMapStylePreset`). */
fun mapStyle(id: String?): MapStyle = when (id) {
    "street" -> MapStyle.Street
    "satellite" -> MapStyle.Satellite
    else -> MapStyle.Minimal
}

/** The ways to look at a map, in the web's order and words (`map-views-settings-field.tsx`). */
enum class ViewKind(val id: String, val label: String, val hint: String) {
    Map("map", "Map", "Interactive map with pins"),
    Blog("blog", "Blog", "Chronological pin stories"),
    Gallery("gallery", "Gallery", "Photo grid of pins"),
}

/**
 * Which views a map offers and which one opens first. The rules and test cases are those of
 * `apps/web/src/lib/map-view-settings.ts`, so change both together.
 */
data class ViewChoices(val default: ViewKind = ViewKind.Map, val enabled: Set<ViewKind> = ViewKind.entries.toSet())

private fun firstEnabled(enabled: Set<ViewKind>): ViewKind = ViewKind.entries.firstOrNull { it in enabled } ?: ViewKind.Map

/** A view is on unless the saved value says `false`; a default that is off gives way to the first that is on. */
fun viewChoices(defaultId: String?, enabledViews: JSONObject?): ViewChoices {
    val enabled = ViewKind.entries.filter { enabledViews == null || enabledViews.opt(it.id) != false }.toSet()
    val default = ViewKind.entries.firstOrNull { it.id == defaultId } ?: ViewKind.Map
    return ViewChoices(if (default in enabled) default else firstEnabled(enabled), enabled)
}

/** The default view is always on. */
fun ViewChoices.withDefault(view: ViewKind) = ViewChoices(view, enabled + view)

/** Turns a view on or off; the last view stays on, and the default moves when its view goes. */
fun ViewChoices.toggled(view: ViewKind, on: Boolean): ViewChoices {
    if (on) return copy(enabled = enabled + view)
    if (view !in enabled || enabled.size <= 1) return this
    val next = enabled - view
    return ViewChoices(if (default == view) firstEnabled(next) else default, next)
}

/** What the form changes about a map. */
data class MapSettings(
    val name: String,
    val icon: String,
    val style: MapStyle,
    val terrain: Boolean,
    val satelliteLabels: Boolean,
    val description: String,
    val views: ViewChoices,
    val route: Boolean,
) {
    /** As the form would save it, to tell whether anything changed. */
    fun tidy() = copy(name = name.trim(), icon = icon.trim().ifEmpty { DEFAULT_MAP_ICON }, description = description.trim())
}

/** The first row of an answer to [MapSettingsSource.SELECT], or null when the map is not there. */
fun parseMapSettings(json: String): MapSettings? {
    val rows = JSONArray(json)
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    fun text(name: String) = if (row.isNull(name)) null else row.optString(name)
    return MapSettings(
        name = text("name") ?: "",
        icon = text("icon_emoji") ?: DEFAULT_MAP_ICON,
        style = mapStyle(text("style")),
        terrain = row.optBoolean("style_hillshades", false),
        satelliteLabels = row.optBoolean("style_satellite_labels", false),
        description = text("description") ?: "",
        views = viewChoices(text("default_map_view"), row.optJSONObject("enabled_map_views")),
        route = row.optBoolean("show_pin_route", false),
    )
}

/** The fields to save, as the web form sends them: no icon when it is the default one. */
fun mapSettingsRow(settings: MapSettings, now: Instant): JSONObject {
    val tidy = settings.tidy()
    val views = JSONObject()
    for (view in ViewKind.entries) views.put(view.id, view in tidy.views.enabled)
    return JSONObject()
        .put("name", tidy.name)
        .put("icon_emoji", if (tidy.icon == DEFAULT_MAP_ICON) JSONObject.NULL else tidy.icon)
        .put("style", tidy.style.id)
        .put("style_hillshades", tidy.terrain)
        .put("style_satellite_labels", tidy.satelliteLabels)
        .put("show_pin_route", tidy.route)
        .put("default_map_view", tidy.views.default.id)
        .put("enabled_map_views", views)
        .put("description", tidy.description.ifEmpty { JSONObject.NULL })
        .put("updated_at", now.toString())
}

/** Reads and saves a map's settings. Calls block. */
class MapSettingsSource(private val rest: SupabaseRest) {
    fun settings(mapId: String): MapSettings? = parseMapSettings(rest.get("maps?select=$SELECT&id=eq.$mapId"))

    fun save(mapId: String, settings: MapSettings) {
        rest.patch("maps?id=eq.$mapId", mapSettingsRow(settings, Instant.now()))
    }

    companion object {
        const val SELECT =
            "name,icon_emoji,style,style_hillshades,style_satellite_labels,description,default_map_view,enabled_map_views,show_pin_route"
    }
}

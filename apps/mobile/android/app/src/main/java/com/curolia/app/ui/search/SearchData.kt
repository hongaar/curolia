package com.curolia.app.ui.search

import com.curolia.app.data.SupabaseRest
import com.curolia.app.nav.gravatarOfHash
import com.curolia.app.ui.map.ExploreCategory
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.MarkerLook
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.Place
import com.curolia.app.ui.map.parseHexColor
import com.curolia.app.ui.map.searchPins
import com.curolia.app.ui.pin.placeLabel
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/** Something the search can do or open, as the web's search lists them (`GLOBAL_SEARCH_COMMANDS`). */
data class SearchCommand(
    val id: String,
    val title: String,
    /** Words that find it besides its title. */
    val keywords: List<String>,
    /** A page to read, listed under "Pages"; the others are under "Actions". */
    val page: Boolean = false,
    /** Listed before anything is typed. */
    val atStart: Boolean = true,
    /** Only for people who are signed in. */
    val account: Boolean = true,
    /** The Explore category this turns on, for the commands of [exploreCommands]. */
    val explore: ExploreCategory? = null,
)

/**
 * The web's commands that the app has a screen for, in the web's order and with its words
 * (`apps/web/src/lib/global-search-commands.ts`), so change both together. The web's keyboard
 * shortcuts and the commands for the open pin are not here; Explore's are [exploreCommands].
 */
val SEARCH_COMMANDS = listOf(
    SearchCommand("view-map", "View map", listOf("map", "switch", "view"), account = false),
    SearchCommand("view-blog", "View blog", listOf("blog", "list", "switch", "view"), account = false),
    SearchCommand("view-gallery", "View gallery", listOf("gallery", "cards", "grid", "photos", "switch", "view"), account = false),
    SearchCommand("new-map", "New map", listOf("create", "map", "add")),
    SearchCommand("map-settings", "Map settings", listOf("map", "settings", "configure")),
    SearchCommand("profile", "Profile", listOf("account", "user", "avatar")),
    SearchCommand("settings", "Settings", listOf("preferences", "options", "app")),
    SearchCommand("plugins", "Plugins", listOf("extensions", "connectors", "integrations")),
    SearchCommand("notifications", "Notifications", listOf("alerts", "inbox", "bell")),
    SearchCommand("about", "About Curolia", listOf("help", "info", "version"), account = false),
    SearchCommand("sign-out", "Sign out", listOf("logout", "log out", "exit"), atStart = false),
    SearchCommand("contact", "Contact", listOf("email", "support", "hello"), page = true, account = false),
    SearchCommand("privacy", "Privacy Policy", listOf("legal", "data", "gdpr"), page = true, account = false),
    SearchCommand("terms", "Terms and Conditions", listOf("legal", "tos", "agreement"), page = true, account = false),
    SearchCommand("open-source", "Open source at Curolia", listOf("oss", "github", "community"), page = true, account = false),
    SearchCommand("licenses", "Open source licenses", listOf("npm", "third party", "attribution"), page = true, account = false),
)

/** One command for each Explore category, after the others (`buildExploreSearchCommands` on the web). */
fun exploreCommands(categories: List<ExploreCategory>): List<SearchCommand> = categories.map {
    val label = it.label.lowercase()
    SearchCommand("explore:${it.id}", "Explore $label", listOf("explore", "category", label, it.id, if (it.routes) "route" else "place", it.plugin), account = false, explore = it)
}

/** Where the search was opened, which decides what it offers. */
data class SearchPlace(
    /** The look of the map the person is on. */
    val view: MapView,
    /** The looks that map has turned on. */
    val views: Set<MapView>,
    /** The open map's address, such as `/anna/italy`. */
    val path: String,
    /** The person is a member of the open map, so it has settings to open. */
    val member: Boolean,
    val signedIn: Boolean,
)

/** The address a command leads to, or null for one the screen does itself ("new-map", "about", "sign-out" and Explore's). */
fun SearchCommand.address(place: SearchPlace): String? = when (id) {
    "view-map" -> "${place.path}/map"
    "view-blog" -> "${place.path}/blog"
    "view-gallery" -> "${place.path}/gallery"
    "map-settings" -> "${place.path}/settings"
    "profile" -> "/profile"
    "settings" -> "/settings"
    "plugins" -> "/plugins"
    "notifications" -> "/notifications"
    "contact" -> "/contact"
    "privacy" -> "/privacy"
    "terms" -> "/terms"
    "open-source" -> "/open-source"
    "licenses" -> "/licenses"
    else -> null
}

private fun SearchCommand.available(place: SearchPlace): Boolean = when (id) {
    "view-map" -> place.view != MapView.Map && MapView.Map in place.views
    "view-blog" -> place.view != MapView.Blog && MapView.Blog in place.views
    "view-gallery" -> place.view != MapView.Gallery && MapView.Gallery in place.views
    "map-settings" -> place.member
    else -> true
} && (place.signedIn || !account)

/** The web's `matchesGlobalSearchCommand`: the whole of what was typed, or each of its words, is in the title or keywords. */
private fun SearchCommand.matches(query: String): Boolean {
    val asked = query.trim().lowercase()
    if (asked.isEmpty()) return true
    val text = (listOf(title) + keywords).joinToString(" ").lowercase()
    return asked in text || asked.split(Regex("\\s+")).all { it in text }
}

/** The commands to list for what was typed (`filterGlobalSearchCommands` on the web). */
fun searchCommands(place: SearchPlace, query: String, commands: List<SearchCommand> = SEARCH_COMMANDS): List<SearchCommand> {
    val empty = query.trim().isEmpty()
    return commands.filter { it.available(place) && it.matches(query) && !(empty && (it.page || !it.atStart)) }
}

/** The most maps a search lists, as on the web. */
private const val MAP_LIMIT = 12

/** The person's maps whose name holds what was typed, the open one first, then by name. */
fun searchMaps(maps: List<MapChoice>, query: String, openId: String?): List<MapChoice> {
    val asked = query.trim().lowercase()
    if (asked.isEmpty()) return emptyList()
    return maps.filter { asked in it.name.lowercase() }
        .sortedWith(compareBy<MapChoice> { it.id != openId }.thenBy { it.name.lowercase() })
        .take(MAP_LIMIT)
}

/**
 * What was typed without the characters that break the database's search, as the web's
 * `sanitizeSearchFragment`. Brackets and quotes go too: the app writes the request's address itself.
 */
fun searchFragment(raw: String): String =
    raw.trim().replace(Regex("""[%_,\\()"*]"""), " ").replace(Regex("\\s+"), " ").trim().take(120)

/** A pin the search found, in any of the person's maps. */
data class FoundPin(
    val id: String,
    val slug: String,
    val mapId: String,
    /** The pin's title, else its place, else the start of its text (`pinPrimaryLabel` on the web). */
    val name: String,
    /** The name of its map, as the second line. */
    val map: String,
    /** The map's address, or null for a map the app does not know. */
    val mapPath: String?,
    val look: MarkerLook,
    val date: String? = null,
)

/** The open map's [pins] that match, which are found on the phone. */
fun pinsHere(pins: List<PinText>, query: String, mapId: String, mapName: String, mapPath: String): List<FoundPin> = searchPins(pins, query).map {
    val tag = it.tags.firstOrNull()
    FoundPin(it.id, it.slug, mapId, it.name, mapName, mapPath, MarkerLook(tag?.emoji, tag?.color))
}

/** What the search on the phone knows of a pin. */
data class PinText(val id: String, val slug: String, val name: String, val title: String?, val description: String?, val tags: List<PinTag>)

/** The fields of a pin's place that the web's search looks through (`GEOCODE_SEARCH_FIELDS`). */
private val PLACE_FIELDS = listOf("city", "country", "street", "name", "state", "town", "village")

private const val FOUND_PIN_COLUMNS = "id,map_id,slug,title,description,geocode,location_label_detail,date,pin_tags(tags(color,icon_emoji))"

private fun enc(text: String) = URLEncoder.encode(text, "UTF-8")

/** The request for pins in [mapIds] whose title, text or place holds [fragment] (`searchPinsInMaps` on the web). */
fun foundPinsRequest(mapIds: List<String>, fragment: String): String {
    val pattern = "*$fragment*"
    val any = (listOf("title", "description").map { "$it.ilike.$pattern" } + PLACE_FIELDS.map { "geocode->properties->>$it.ilike.$pattern" }).joinToString(",")
    return "pins?select=$FOUND_PIN_COLUMNS&map_id=in.(${mapIds.joinToString(",")})&or=${enc("($any)")}&order=date.desc.nullslast&limit=40"
}

private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** The rows of [foundPinsRequest], with the pins of the open map first and then the newest (`sortPinsByPreferredMap`). */
fun parseFoundPins(json: String, maps: List<MapChoice>, openId: String?): List<FoundPin> {
    val rows = JSONArray(json)
    val byId = maps.associateBy { it.id }
    return (0 until rows.length()).map(rows::getJSONObject).map { row ->
        val tag = row.optJSONArray("pin_tags")?.optJSONObject(0)?.optJSONObject("tags")
        val text = row.text("description")
        val map = byId[row.getString("map_id")]
        FoundPin(
            id = row.getString("id"),
            slug = row.text("slug") ?: row.getString("id"),
            mapId = row.getString("map_id"),
            name = row.text("title")
                ?: placeLabel(row.optJSONObject("geocode"), row.text("location_label_detail"))
                ?: text?.let { if (it.length > 72) it.take(72) + "…" else it }
                ?: "Untitled pin",
            map = map?.name ?: "Map",
            mapPath = map?.path?.substringBeforeLast('/'),
            look = MarkerLook(tag?.text("icon_emoji"), tag?.optString("color")?.let(::parseHexColor)),
            date = row.text("date"),
        )
    }.sortedWith(compareBy<FoundPin> { it.mapId != openId }.thenByDescending { it.date.orEmpty() })
}

/** A person the search found. */
data class FoundPerson(
    /** Their name, or their profile URL when they gave none. */
    val name: String,
    /** `@anna`, when that says more than the name. */
    val handle: String?,
    /** The address of their page, such as `/anna`. */
    val path: String,
    /** The address of their picture: the stored one, else Gravatar's. */
    val avatar: String?,
)

/** What was typed as a name to look for: a leading @ does not count (`normalizeProfileSearchQuery`). */
fun personFragment(raw: String): String = searchFragment(raw).removePrefix("@").trim()

/** The request for public profiles whose name or URL holds [fragment] (`searchProfiles` on the web). */
fun foundPeopleRequest(fragment: String): String {
    val pattern = "*$fragment*"
    val any = enc("(display_name.ilike.$pattern,slug.ilike.$pattern)")
    return "profiles?select=id,slug,display_name,avatar_url,gravatar_hash&visibility=eq.public&or=$any&order=display_name.asc.nullslast&limit=12"
}

fun parseFoundPeople(json: String): List<FoundPerson> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map(rows::getJSONObject).mapNotNull { row ->
        val slug = row.text("slug") ?: return@mapNotNull null
        val name = row.text("display_name")
        FoundPerson(
            name = name ?: slug,
            handle = "@$slug".takeIf { name != null && name != slug },
            path = "/$slug",
            avatar = row.text("avatar_url") ?: row.text("gravatar_hash")?.let { gravatarOfHash(it, 64) },
        )
    }
}

/** Asks the database for pins and people. Calls block. */
class SearchSource(private val rest: SupabaseRest) {
    /** Pins in the person's [maps], from two letters on. */
    fun pins(maps: List<MapChoice>, query: String, openId: String?): List<FoundPin> {
        val fragment = searchFragment(query)
        if (fragment.length < 2 || maps.isEmpty()) return emptyList()
        return parseFoundPins(rest.get(foundPinsRequest(maps.map { it.id }, fragment)), maps, openId)
    }

    /** People with a public profile, from one letter on. */
    fun people(query: String): List<FoundPerson> {
        val fragment = personFragment(query)
        if (fragment.isEmpty()) return emptyList()
        return parseFoundPeople(rest.get(foundPeopleRequest(fragment)))
    }
}

/** What the open search shows: what was typed and everything that matches it, in the web's order. */
data class SearchState(
    val query: String = "",
    val commands: List<SearchCommand> = emptyList(),
    val maps: List<MapChoice> = emptyList(),
    val people: List<FoundPerson> = emptyList(),
    val pins: List<FoundPin> = emptyList(),
    val places: List<Place> = emptyList(),
    /** Pins, people or places are still being looked up, so it is too early to say that nothing was found. */
    val looking: Boolean = false,
    /** Places are part of this search: the map is there to show them on. */
    val withPlaces: Boolean = true,
) {
    val empty: Boolean get() = commands.isEmpty() && maps.isEmpty() && people.isEmpty() && pins.isEmpty() && places.isEmpty()

    /** The line under the search when there is nothing to list, in the web's words; null when there is nothing to say. */
    val status: String?
        get() {
            val asked = query.trim()
            return when {
                asked.isEmpty() -> "Search for maps${if (withPlaces) ", places" else ""}, pins and people"
                !empty -> null
                looking -> "Searching…"
                asked.length < 2 -> "No maps or people match. Add another letter to search pins${if (withPlaces) " and places" else ""}."
                else -> "No results match your search."
            }
        }
}

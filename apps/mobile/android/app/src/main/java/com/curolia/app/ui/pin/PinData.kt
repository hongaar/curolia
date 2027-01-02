package com.curolia.app.ui.pin

import com.curolia.app.data.Changes
import com.curolia.app.data.PLACE_PATTERNS
import com.curolia.app.data.defaultPlacePattern
import com.curolia.app.data.placeNames
import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseTag
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.CompletableFuture
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import com.curolia.app.ui.map.parseHexColor
import com.curolia.app.ui.moderation.Person
import com.curolia.app.ui.moderation.reportablePerson
import org.json.JSONArray
import org.json.JSONObject

/** A photo of a pin, with the address it can be loaded from. */
data class PinPhoto(val id: String, val url: String, val width: Int? = null, val height: Int? = null) {
    /** Width over height, for the room the photo takes before it has loaded. */
    val shape: Float get() = if (width != null && height != null && width > 0 && height > 0) width.toFloat() / height else 4f / 3f
}

/** Everything the pin's page shows. */
data class PinDetail(
    val id: String,
    val slug: String,
    val title: String?,
    /** The day, or the first day, as `2026-03-04`. */
    val date: String? = null,
    val endDate: String? = null,
    /** The pin's text, in Markdown. */
    val description: String? = null,
    /** Where the pin is, in words, such as "Trastevere, Rome, Italy". */
    val place: String? = null,
    val tags: List<PinTag> = emptyList(),
    val photos: List<PinPhoto> = emptyList(),
    val links: List<PinLink> = emptyList(),
    /** The pins before and after this one in order of their days, when the map has such an order. */
    val trip: TripPlace? = null,
    /** Who made or last changed the pin and when, such as "Created 4 Mar 2026, 14:05 by Anna". */
    val footer: String? = null,
    /** Who made the pin, when that is someone else, to block them with a report. */
    val maker: Person? = null,
    val mapId: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    /** The weather at the pin, when the map shows weather and it is known. */
    val weather: PinWeather? = null,
    /** The photo chosen as the pin's cover, when one is. */
    val coverId: String? = null,
    /** The pin's reactions, when its map has the Reactions plugin on. */
    val reactions: PinReactions? = null,
    /** The pin's comments, when its map has the Comments plugin on. */
    val comments: PinComments? = null,
    /** The Wikipedia article the map's Wikidata plugin stored for the pin. */
    val article: PinArticle? = null,
    /** The route the map's Route plugin stored for the pin. */
    val route: PinRoute? = null,
    /** The track or playlist the map's Spotify plugin stored for the pin. */
    val music: PinMusic? = null,
    /** The known place the pin is linked to, when it is. */
    val placeId: String? = null,
    /** What is known about that place. */
    val linkedPlace: LinkedPlace? = null,
    /** Where the Directions button leads, for people who have the Directions plugin on. */
    val directions: PinDirections? = null,
    /** What is stored about the pin's place: its kind, opening hours, phone number, website. */
    val placeDetails: PlaceDetails? = null,
) {
    val name: String get() = title ?: "Untitled place"

    /** The chosen cover, else the first photo (`pinCoverPhoto` on the web). */
    val cover: PinPhoto? get() = photos.firstOrNull { it.id == coverId } ?: photos.firstOrNull()
}

/** The columns the pin's page needs. */
const val PIN_DETAIL_COLUMNS =
    "id,slug,map_id,place_id,title,lat,lng,date,end_date,description,geocode,location_label_detail,created_at,updated_at," +
        "pin_tags(tags(id,name,color,icon_emoji))," +
        "creator:profiles!pins_created_by_user_id_fkey(id,display_name)," +
        "modifier:profiles!pins_modified_by_user_id_fkey(display_name)"

private fun JSONObject.text(name: String): String? =
    if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** A pin's place in words, by the web's rules (`pinLocationLabel`): written out the way the pin says. */
fun placeLabel(geocode: JSONObject?, pattern: String?): String? {
    val about = geocode?.optJSONObject("properties") ?: return null
    return placeNames(about)[if (pattern in PLACE_PATTERNS) pattern else defaultPlacePattern(about)]
}

/** A link kept with a pin. */
data class PinLink(
    val id: String,
    val url: String,
    val title: String,
    val domain: String,
    val description: String? = null,
    /** The address of the picture the linked page gives for itself, when it has one. */
    val image: String? = null,
) {
    /** The link's picture in the shape the screens draw photos in. */
    val picture: PinPhoto? get() = image?.let { PinPhoto(LINK_PICTURE + id, it) }
}

/** How the id of a link's picture starts, which tells it from the pin's own photos. */
const val LINK_PICTURE = "link-"

/** A link's host without "www.", as the web shows it (`linkDisplayDomain`). */
fun linkDomain(url: String): String =
    runCatching { URI(url).host }.getOrNull()?.replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "") ?: url

private val GENERIC_TITLES = listOf("google maps", "apple maps", "maps").map { Regex("^$it$", RegexOption.IGNORE_CASE) } +
    Regex("""^maps\s*[-–—]?\s*google$""", RegexOption.IGNORE_CASE)
private val COORDINATES = Regex("""^-?\d+(?:\.\d+)?\s*,\s*-?\d+(?:\.\d+)?$""")

private fun decoded(part: String): String =
    runCatching { URLDecoder.decode(part, "UTF-8") }.getOrDefault(part.replace("+", " ")).trim()

private fun queryValues(uri: URI): Map<String, String> =
    (uri.rawQuery ?: "").split("&").mapNotNull { pair ->
        val at = pair.indexOf('=')
        if (at <= 0) null else decoded(pair.substring(0, at)) to decoded(pair.substring(at + 1))
    }.toMap()

/** The place a map link names in its address (`linkTitleFromUrl` on the web). */
fun linkTitleFromUrl(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val host = uri.host?.replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "") ?: return null
    val path = uri.rawPath ?: ""
    fun fromQuery(vararg keys: String) =
        queryValues(uri).let { values -> keys.firstNotNullOfOrNull { key -> values[key]?.takeIf { it.isNotEmpty() && !COORDINATES.matches(it) } } }
    if (host == "maps.google.com" || host == "maps.app.goo.gl" || path.startsWith("/maps")) {
        Regex("""/maps/place/([^/@]+)""", RegexOption.IGNORE_CASE).find(path)?.let { return decoded(it.groupValues[1]).ifEmpty { null } }
        Regex("""/maps/search/([^/@?]+)""", RegexOption.IGNORE_CASE).find(path)?.let { return decoded(it.groupValues[1]).ifEmpty { null } }
        fromQuery("q", "query", "place")?.let { return it }
    }
    if (host.contains("maps.apple.com")) return fromQuery("q", "address", "name")
    return null
}

/** The best name for a link: its own title unless that only names a map service (`linkDisplayTitle`). */
fun linkTitle(title: String?, url: String): String {
    val stored = title?.trim().orEmpty()
    if (stored.isNotEmpty() && GENERIC_TITLES.none { it.matches(stored) }) return stored
    return linkTitleFromUrl(url) ?: stored.ifEmpty { linkDomain(url) }
}

/** The rows of the `pin_links` table. */
fun parseLinks(json: String): List<PinLink> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.mapNotNull { row ->
        val url = row.text("url") ?: return@mapNotNull null
        PinLink(row.getString("id"), url, linkTitle(row.text("title"), url), linkDomain(url), row.text("description"), row.text("image_url"))
    }
}

/** A pin's neighbor in the order of days. */
data class TripStop(val slug: String, val name: String)

/** Where a pin stands among the map's pins with a day: "3 of 12", with the pins before and after. */
data class TripPlace(
    val number: Int,
    val count: Int,
    val previous: TripStop?,
    val next: TripStop?,
    /** Every pin with a day, in order, for the line of dots. */
    val stops: List<TimelineStop> = emptyList(),
)

/**
 * What the trip of this pin knows of another of its pins, to show while that one is still being
 * read: its name, its day and its own place in the trip.
 */
fun PinDetail.ahead(slug: String): PinDetail? {
    val stops = trip?.stops ?: return null
    val at = stops.indexOfFirst { it.slug == slug }
    if (at < 0) return null
    fun stop(index: Int) = stops.getOrNull(index)?.let { TripStop(it.slug, it.name) }
    return PinDetail("", slug, stops[at].name, stops[at].date, mapId = mapId, trip = TripPlace(at + 1, stops.size, stop(at - 1), stop(at + 1), stops))
}

/**
 * The pin's place in the map's order of days (`orderedPinTravelSequence` on the web): pins with a
 * day, oldest first. Null when fewer than two pins have a day or this pin has none.
 * [json] is rows of `pins` with [TRIP_COLUMNS].
 */
fun tripPlace(json: String, pinId: String): TripPlace? {
    val rows = JSONArray(json)
    val dated = (0 until rows.length()).map { rows.getJSONObject(it) }
        .filter { it.text("date") != null }
        .sortedWith(compareBy({ it.getString("date") }, { it.getString("id") }))
    val at = dated.indexOfFirst { it.getString("id") == pinId }
    if (dated.size < 2 || at < 0) return null
    fun stop(index: Int) = dated.getOrNull(index)?.let { TripStop(it.getString("slug"), it.text("title") ?: "Untitled place") }
    val stops = dated.map { row ->
        // The first tag gives the dot its color, as on the web (`pinSequenceTagColor`).
        val color = row.optJSONArray("pin_tags")?.optJSONObject(0)?.optJSONObject("tags")?.optString("color")?.let(::parseHexColor)
        TimelineStop(row.getString("slug"), row.text("title") ?: "Untitled place", color, row.getString("date"))
    }
    return TripPlace(at + 1, dated.size, stop(at - 1), stop(at + 1), stops)
}

/** The columns [tripPlace] needs of the map's pins. */
const val TRIP_COLUMNS = "id,slug,title,date,pin_tags(tags(color))"

/**
 * "Created 4 Mar 2026, 14:05 by Anna", or "Modified …" once the pin was changed after it was made
 * (`PinMetadataFooter` on the web).
 */
fun pinFooter(row: JSONObject, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String? {
    val created = row.text("created_at")?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() } ?: return null
    val updated = row.text("updated_at")?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
    val modified = updated != null && updated.isAfter(created)
    val who = row.optJSONObject(if (modified) "modifier" else "creator")?.text("display_name")
    val format = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale).withZone(zone)
    val time = format.format(if (modified) updated else created)
    return (if (modified) "Modified " else "Created ") + time + (who?.let { " by $it" } ?: "")
}

/** A row of the `pins` table for [PIN_DETAIL_COLUMNS], without its photos. */
fun parsePinDetail(json: String, viewerId: String? = null): PinDetail? {
    val rows = JSONArray(json)
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    val links = row.optJSONArray("pin_tags") ?: JSONArray()
    return PinDetail(
        id = row.getString("id"),
        slug = row.getString("slug"),
        title = row.text("title"),
        date = row.text("date"),
        endDate = row.text("end_date"),
        description = row.text("description"),
        place = placeLabel(row.optJSONObject("geocode"), row.text("location_label_detail")),
        footer = pinFooter(row),
        maker = row.optJSONObject("creator")?.let { reportablePerson(it.text("id"), it.text("display_name"), viewerId) },
        mapId = row.text("map_id"),
        placeId = row.text("place_id"),
        lat = row.coordinate("lat"),
        lng = row.coordinate("lng"),
        tags = (0 until links.length()).mapNotNull { links.getJSONObject(it).optJSONObject("tags") }.map(::parseTag),
    )
}

/** A photo as the `photos` table has it: kept in our storage, or at another service. */
data class StoredPhoto(val id: String, val storagePath: String?, val externalUrl: String?, val width: Int?, val height: Int?, val cover: Boolean)

fun parsePhotos(json: String): List<StoredPhoto> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map { row ->
        StoredPhoto(
            id = row.getString("id"),
            storagePath = row.text("storage_path"),
            externalUrl = row.optJSONObject("external_ref")?.text("displayUrl"),
            width = if (row.isNull("width")) null else row.getInt("width"),
            height = if (row.isNull("height")) null else row.getInt("height"),
            cover = row.optBoolean("is_cover"),
        )
    }
}

/** The photos that can be shown: a signed address for a stored photo, else the other service's. */
fun photosToShow(photos: List<StoredPhoto>, signed: Map<String, String>): List<PinPhoto> =
    photos.mapNotNull { photo ->
        val url = photo.storagePath?.let { signed[it] } ?: photo.externalUrl ?: return@mapNotNull null
        PinPhoto(photo.id, url, photo.width, photo.height)
    }

/** Reads a pin and its photos as the signed-in person. Calls block. */
class PinSource(
    private val rest: SupabaseRest,
    /** Asks the weather service at an address; tests answer for it. */
    private val weatherService: (address: String) -> String = ::askWeatherService,
) {
    /** The pin as it was read last, to show at once while [pin] reads it again. */
    fun remembered(id: String): PinDetail? = ReadPins.of(id)

    /** The pin before or after [pin] as it was read last, by its slug. */
    fun remembered(pin: PinDetail, slug: String): PinDetail? = pin.mapId?.let { ReadPins.idOf(it, slug) }?.let(ReadPins::of)

    fun pin(id: String): PinDetail? {
        val version = Changes.pins
        return read(id)?.also { ReadPins.keep(it, version) }
    }

    /**
     * Reads the pins before and after [pin] in its trip ahead, so that previous and next show
     * them at once. Nothing is read for a neighbor that was read before.
     */
    fun readNeighbors(pin: PinDetail) {
        val mapId = pin.mapId ?: return
        for (slug in listOfNotNull(pin.trip?.previous?.slug, pin.trip?.next?.slug)) {
            if (ReadPins.has(mapId, slug)) continue
            runCatching {
                val rows = JSONArray(rest.get("pins?select=id&map_id=eq.$mapId&slug=eq.${URLEncoder.encode(slug, "UTF-8")}"))
                rows.optJSONObject(0)?.optString("id")?.takeIf { it.isNotEmpty() }?.let { pin(it) }
            }
        }
    }

    private fun read(id: String): PinDetail? {
        val pin = parsePinDetail(rest.get("pins?select=$PIN_DETAIL_COLUMNS&id=eq.$id"), rest.userId()) ?: return null
        // Beside the rest, so that a pin with reactions is not shown later than one without.
        val reactions = CompletableFuture.supplyAsync { runCatching { reactions(pin) }.getOrNull() }
        val comments = CompletableFuture.supplyAsync { runCatching { comments(pin) }.getOrNull() }
        val sections = CompletableFuture.supplyAsync { runCatching { sections(pin) }.getOrDefault(emptyMap()) }
        val linkedPlace = CompletableFuture.supplyAsync { runCatching { linkedPlace(pin) }.getOrNull() }
        val directions = CompletableFuture.supplyAsync { runCatching { pinDirections(ownPlugins(), pin.lat, pin.lng) }.getOrNull() }
        val placeDetails = CompletableFuture.supplyAsync { runCatching { placeDetails(pin.id) }.getOrNull() }
        val photos = parsePhotos(
            rest.get("photos?select=id,storage_path,external_ref,width,height,is_cover&pin_id=eq.$id&order=sort_order"),
        )
        val signed = rest.signedPhotoUrls(photos.mapNotNull { it.storagePath })
        val links = parseLinks(rest.get("pin_links?select=id,url,title,description,image_url&pin_id=eq.$id&order=sort_order,created_at"))
        val trip = pin.mapId?.let { mapId ->
            tripPlace(rest.get("pins?select=$TRIP_COLUMNS&map_id=eq.$mapId&date=not.is.null"), id)
        }
        return pin.copy(
            photos = photosToShow(photos, signed),
            links = links,
            trip = trip,
            coverId = photos.firstOrNull { it.cover }?.id,
            // The pin is worth showing without its weather.
            weather = runCatching { weather(pin) }.getOrNull(),
            reactions = reactions.join(),
            comments = comments.join(),
            article = parseArticle(sections.join()["wikidata"]),
            route = parseRoute(sections.join()["route"]),
            music = parseMusic(sections.join()["spotify"]),
            linkedPlace = linkedPlace.join(),
            directions = directions.join(),
            placeDetails = placeDetails.join(),
        )
    }

    /** The plugins the signed-in person has on, with their settings; none for a visitor. */
    private fun ownPlugins(): Map<String, JSONObject> {
        val me = rest.userId() ?: return emptyMap()
        return pluginsThatAreOn(rest.get("user_plugins?select=plugin_type_id,enabled,config&user_id=eq.$me"))
    }

    /** What is stored about the pin's place (`usePinMetadata`). */
    private fun placeDetails(pinId: String): PlaceDetails? =
        placeDetails(parsePlaceFacts(rest.get("pin_metadata?select=field_key,source_plugin_id,value,updated_at&pin_id=eq.$pinId&order=updated_at.desc")))

    /**
     * For people who have the Points of interest plugin on, on a map that looks places up by
     * itself: asks the plugin's Edge Function what stands at a pin it has not looked at yet, and
     * answers with the pin's place details as they are stored then (`usePoiPinSync`,
     * `shouldTriggerPoiAutoLookup`). Null when nothing was asked.
     */
    fun freshPlaceDetails(pin: PinDetail, now: Instant = Instant.now()): PlaceDetails? {
        val mapId = pin.mapId ?: return null
        val lat = pin.lat ?: return null
        val lng = pin.lng ?: return null
        if (POI !in ownPlugins()) return null
        val onMap = JSONArray(rest.get("map_plugins?select=enabled,config&map_id=eq.$mapId&plugin_type_id=eq.$POI")).optJSONObject(0)
        if (!looksPlacesUp(onMap)) return null
        val looked = JSONArray(rest.get("plugin_entity_data?select=data&entity_type=eq.pin&entity_id=eq.${pin.id}&plugin_type_id=eq.$POI"))
            .optJSONObject(0)?.optJSONObject("data")
        if (lookedAt(looked, lat, lng, now)) return null
        val job = JSONArray(
            rest.get(
                "plugin_sync_jobs?select=status&plugin_type_id=eq.$POI&entity_type=eq.pin&entity_id=eq.${pin.id}" +
                    "&event=eq.$PLACE_MOVED&order=created_at.desc&limit=1",
            ),
        ).optJSONObject(0)
        if (job?.optString("status") == "failed") return null
        rest.callFunction(POI, JSONObject().put("action", "run_pin_auto_lookup").put("pinId", pin.id))
        return placeDetails(pin.id)?.also { details -> ReadPins.of(pin.id)?.let { ReadPins.keep(it.copy(placeDetails = details), Changes.pins) } }
    }

    /** What the `places` Edge Function knows about the place the pin is linked to, as the web asks it. */
    private fun linkedPlace(pin: PinDetail): LinkedPlace? {
        val placeId = pin.placeId ?: return null
        return parseLinkedPlace(rest.callFunction("places", JSONObject().put("action", "get_place").put("placeId", placeId)))
    }

    /**
     * What the plugins with a section of their own stored for the pin, for the plugins the map
     * has on (`usePinOutputPlugins`): a map that turned a plugin off no longer shows its data.
     */
    private fun sections(pin: PinDetail): Map<String, JSONObject> {
        val mapId = pin.mapId ?: return emptyMap()
        val stored = storedPluginData(
            rest.get(
                "plugin_entity_data?select=plugin_type_id,data&entity_type=eq.pin&entity_id=eq.${pin.id}" +
                    "&plugin_type_id=in.(${SECTION_PLUGINS.joinToString(",")})",
            ),
        )
        return stored.filterKeys { rest.pinPluginIsOn(mapId, it) }
    }

    /** The person's role on the map, or null when they are not a member. */
    private fun role(mapId: String, me: String): String? =
        JSONArray(rest.get("map_members?select=role&map_id=eq.$mapId&user_id=eq.$me")).optJSONObject(0)?.optString("role")

    /** Whether a map that is not private lets people who are not members use a plugin, by its setting [allows]. */
    private fun openToAll(mapId: String, plugin: String, allows: String): Boolean {
        val visibility = JSONArray(rest.get("maps?select=visibility&id=eq.$mapId")).optJSONObject(0)?.optString("visibility")
        if (visibility == null || visibility == "private") return false
        val row = JSONArray(rest.get("map_plugins?select=config&map_id=eq.$mapId&plugin_type_id=eq.$plugin")).optJSONObject(0)
        return row?.optJSONObject("config")?.opt(allows) == true
    }

    /**
     * The pin's reactions, or null when its map has the Reactions plugin off. Members of the map
     * may react, and anyone on a map that is not private and allows it (`useReactionPolicy`).
     */
    private fun reactions(pin: PinDetail): PinReactions? {
        val mapId = pin.mapId ?: return null
        if (!rest.pinPluginIsOn(mapId, "reactions")) return null
        val me = rest.userId()
        val rows = rest.get("pin_reactions?select=id,user_id,emoji&pin_id=eq.${pin.id}")
        val may = me != null && (role(mapId, me) != null || openToAll(mapId, "reactions", "allowAnonymousReactions"))
        return PinReactions(groupReactions(rows, me), may)
    }

    /**
     * The pin's comments, or null when its map has the Comments plugin off. Members of the map
     * may write, and anyone on a map that is not private and allows it (`useCommentPolicy`);
     * the map's owner and editors may remove other people's comments.
     */
    private fun comments(pin: PinDetail): PinComments? {
        val mapId = pin.mapId ?: return null
        if (!rest.pinPluginIsOn(mapId, "comments")) return null
        val me = rest.userId()
        val rows = rest.get("pin_comments?select=id,author_user_id,author_display_name,body,created_at&pin_id=eq.${pin.id}&order=created_at")
        // The writers' pictures and profiles, for those who wrote with an account (`usePinComments`).
        val ids = JSONArray(rows).let { list -> (0 until list.length()).map { list.getJSONObject(it) } }
            .filter { !it.isNull("author_user_id") }.map { it.getString("author_user_id") }.distinct()
        val writers = if (ids.isEmpty()) emptyMap() else runCatching {
            parseCommentWriters(rest.get("profiles?select=id,avatar_url,gravatar_hash,slug&id=in.(${ids.joinToString(",")})"))
        }.getOrDefault(emptyMap())
        val role = me?.let { role(mapId, it) }
        val may = me != null && (role != null || openToAll(mapId, "comments", "allowAnonymousComments"))
        return PinComments(parseComments(rows, me, writers), may, canModerate = role == "owner" || role == "editor")
    }

    /** Writes the person's comment on the pin and answers with the pin's comments as they are stored then. */
    fun comment(pin: PinDetail, body: String): PinComments? {
        val me = rest.userId() ?: return pin.comments
        val name = JSONArray(rest.get("profiles?select=display_name&id=eq.$me")).optJSONObject(0)
            ?.takeIf { !it.isNull("display_name") }?.optString("display_name")?.trim()?.ifEmpty { null } ?: "Traveler"
        val row = JSONObject()
            .put("pin_id", pin.id)
            .put("map_id", pin.mapId)
            .put("body", body.trim())
            .put("author_display_name", name)
            .put("author_user_id", me)
        rest.insert("pin_comments", JSONArray().put(row))
        return storedComments(pin)
    }

    /** Removes a comment and answers with the pin's comments as they are stored then. */
    fun removeComment(pin: PinDetail, commentId: String): PinComments? {
        rest.delete("pin_comments?id=eq.$commentId")
        return storedComments(pin)
    }

    private fun storedComments(pin: PinDetail): PinComments? =
        comments(pin)?.also { stored -> ReadPins.of(pin.id)?.let { ReadPins.keep(it.copy(comments = stored), Changes.pins) } }

    /**
     * Adds the person's reaction with [emoji] to the pin, or takes it back when they chose it
     * before, and answers with the pin's reactions as they are stored then.
     */
    fun react(pin: PinDetail, emoji: String): PinReactions? {
        val me = rest.userId() ?: return pin.reactions
        val chosen = pin.reactions?.shown?.firstOrNull { it.emoji == emoji && it.mine }
        if (chosen != null) {
            val which = chosen.id?.let { "id=eq.$it" } ?: "emoji=eq.${URLEncoder.encode(emoji, "UTF-8")}&user_id=eq.$me"
            rest.delete("pin_reactions?pin_id=eq.${pin.id}&$which")
        } else {
            val row = JSONObject().put("pin_id", pin.id).put("map_id", pin.mapId).put("emoji", emoji).put("user_id", me)
            rest.insert("pin_reactions", JSONArray().put(row))
        }
        return reactions(pin)?.also { stored -> ReadPins.of(pin.id)?.let { ReadPins.keep(it.copy(reactions = stored), Changes.pins) } }
    }

    /** The weather the web app or this app stored for the pin. */
    private fun weather(pin: PinDetail): PinWeather? {
        val asked = weatherAsked(pin) ?: return null
        val stored = rest.get("plugin_entity_data?select=data&entity_type=eq.pin&entity_id=eq.${pin.id}&plugin_type_id=eq.open-meteo")
        return storedWeather(stored, asked, pin.lat!!, pin.lng!!)
    }

    /** Which weather the pin shows, or null when it has no place or day for it or its map shows none. */
    private fun weatherAsked(pin: PinDetail): WeatherRequest? {
        val mapId = pin.mapId ?: return null
        if (pin.lat == null || pin.lng == null) return null
        val request = weatherRequest(pin.date, pin.endDate, LocalDate.now()) ?: return null
        if (!weatherIsOn(rest.get("map_plugins?select=enabled&map_id=eq.$mapId&plugin_type_id=eq.open-meteo"))) return null
        return request
    }

    /**
     * Asks the weather service for a pin without stored weather and stores the answer, so the
     * next reader has it (`syncOpenMeteoPinWeather`). Only for people who may change the pin, as
     * on the web: others cannot store it.
     */
    fun freshWeather(pin: PinDetail): PinWeather? {
        val asked = weatherAsked(pin) ?: return null
        val lat = pin.lat!!
        val lng = pin.lng!!
        val data = weatherToStore(weatherService(weatherAddress(asked, lat, lng, LocalDate.now())), asked, lat, lng) ?: return null
        val row = JSONObject()
            .put("map_id", pin.mapId)
            .put("entity_type", "pin")
            .put("entity_id", pin.id)
            .put("plugin_type_id", "open-meteo")
            .put("data", data)
        rest.upsert("plugin_entity_data", "entity_type,entity_id,plugin_type_id", row)
        return storedWeather(JSONArray().put(JSONObject().put("data", data)).toString(), asked, lat, lng)
            ?.also { weather -> ReadPins.of(pin.id)?.let { ReadPins.keep(it.copy(weather = weather), Changes.pins) } }
    }
}

/** The Points of interest plugin, which looks up what stands at a pin. */
private const val POI = "poi"

/** The event a map names to have places looked up by themselves (`PLUGIN_SYNC_EVENT_PIN_COORDINATES_CHANGED`). */
private const val PLACE_MOVED = "pin_coordinates_changed"

/** Whether a map has the plugin on and lets it look places up by itself (`isMapPoiAutoLookupEnabled`). */
fun looksPlacesUp(mapPlugin: JSONObject?): Boolean {
    if (mapPlugin?.optBoolean("enabled") != true) return false
    val events = mapPlugin.optJSONObject("config")?.optJSONArray("syncEvents") ?: return false
    return (0 until events.length()).any { events.opt(it) == PLACE_MOVED }
}

/**
 * Whether what the plugin stored for a pin still counts: it was looked up at this spot, at most
 * a week ago (`parsePoiPinPayload`, `poiPayloadMatches`).
 */
fun lookedAt(stored: JSONObject?, lat: Double, lng: Double, now: Instant): Boolean {
    if (stored == null || stored.opt("schemaVersion") != 1) return false
    val at = (stored.opt("lat") as? Number)?.toDouble() ?: return false
    val on = (stored.opt("lng") as? Number)?.toDouble() ?: return false
    val fetched = (stored.opt("fetchedAt") as? String)?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() } ?: return false
    if (stored.opt("noPoi") != true && (stored.opt("osmId") !is Number || stored.optString("osmType") !in setOf("node", "way", "relation") || stored.optJSONObject("tags") == null)) return false
    if (abs(at - lat) >= 0.0001 || abs(on - lng) >= 0.0001) return false
    val age = now.toEpochMilli() - fetched.toEpochMilli()
    return age in 0..7L * 24 * 60 * 60 * 1000
}

/** The most pins kept as they were read. */
private const val PINS_KEPT = 50

/**
 * The pins as they were last read, for as long as the app runs and until a pin changes on this
 * phone. The sheet and the page show a pin from here at once, so opening a pin a second time
 * does not draw it empty first, and then read it again for what changed elsewhere.
 */
internal object ReadPins {
    private var version = -1
    private val pins = object : LinkedHashMap<String, PinDetail>(PINS_KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PinDetail>?) = size > PINS_KEPT
    }

    @Synchronized
    fun of(id: String, now: Int = Changes.pins): PinDetail? = if (version == now) pins[id] else null

    @Synchronized
    fun has(mapId: String, slug: String, now: Int = Changes.pins): Boolean =
        version == now && pins.values.any { it.mapId == mapId && it.slug == slug }

    @Synchronized
    fun idOf(mapId: String, slug: String, now: Int = Changes.pins): String? =
        if (version == now) pins.values.firstOrNull { it.mapId == mapId && it.slug == slug }?.id else null

    @Synchronized
    fun keep(pin: PinDetail, readAt: Int) {
        if (version != readAt) {
            pins.clear()
            version = readAt
        }
        pins[pin.id] = pin
    }
}

/** Whether the map has a plugin for reacting to pins on (`isMapScopedPluginEnabledOnMap`). */
internal fun SupabaseRest.pinPluginIsOn(mapId: String, plugin: String): Boolean =
    rpc("is_pin_interaction_plugin_enabled", JSONObject().put("p_map_id", mapId).put("p_plugin_type_id", plugin)).trim() == "true"

/** The id of a pin the sheet or the page has read, by its map and the last part of its address, or null. */
internal fun readPinId(mapId: String, slug: String): String? = ReadPins.idOf(mapId, slug)

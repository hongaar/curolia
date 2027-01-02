package com.curolia.app.ui.list

import com.curolia.app.data.Changes
import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseTag
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.pin.Reaction
import com.curolia.app.ui.pin.StoredPhoto
import com.curolia.app.ui.pin.groupReactions
import com.curolia.app.ui.pin.parsePhotos
import com.curolia.app.ui.pin.photosToShow
import com.curolia.app.ui.pin.pinPluginIsOn
import org.json.JSONArray
import org.json.JSONObject

/** What the web app tells the blog and the gallery about the map that is open. */
data class ListMap(
    val id: String,
    val name: String,
    val description: String?,
    /** The map's address in the app, such as `/anna/italy`. */
    val path: String,
    /** The views the map has turned on. */
    val views: Set<MapView> = MapView.entries.toSet(),
    /** Who made the map, or null on the person's own map. */
    val owner: ListOwner? = null,
    val emoji: String? = null,
)

/** Who looks at the list, for the account button: their name, the address of their picture and their unread notifications. */
data class ListAccount(
    val signedIn: Boolean = true,
    val person: String? = null,
    val avatar: String? = null,
    val unread: Int = 0,
)

/** The person whose map it is, as the web's `BlogAuthorCard` shows them. */
data class ListOwner(val name: String, val bio: String?, val avatar: String?, /** The address of their profile. */ val path: String, val id: String? = null)

fun parseOwner(json: String): ListOwner = JSONObject(json).let {
    ListOwner(it.getString("name"), it.text("bio"), it.text("avatar"), it.getString("path"), it.text("id"))
}

/** What the Reactions and Comments plugins add to a pin in the blog. */
data class PinSummary(val reactions: List<Reaction> = emptyList(), val comments: Int = 0) {
    /** "1 comment", "3 comments", or null for none. */
    val commentCount: String? get() = when (comments) {
        0 -> null
        1 -> "1 comment"
        else -> "$comments comments"
    }
}

/** The blog names this many of a pin's reactions, as on the web. */
private const val REACTIONS_NAMED = 4

private fun rowsByPin(json: String): Map<String, JSONArray> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.groupBy { it.getString("pin_id") }.mapValues { JSONArray(it.value) }
}

/** The rows of `pin_reactions` and `pin_comments` for a whole map, counted by pin. */
fun pinSummaries(reactions: String, comments: String): Map<String, PinSummary> {
    val reacted = rowsByPin(reactions).mapValues { groupReactions(it.value.toString(), userId = null).take(REACTIONS_NAMED) }
    val commented = rowsByPin(comments).mapValues { it.value.length() }
    return (reacted.keys + commented.keys).associateWith { PinSummary(reacted[it].orEmpty(), commented[it] ?: 0) }
}

/** A pin as the blog and the gallery show it. */
data class ListPin(
    val id: String,
    val slug: String,
    val title: String?,
    val date: String? = null,
    val endDate: String? = null,
    val description: String? = null,
    val createdAt: String = "",
    val tags: List<PinTag> = emptyList(),
    /** The pin's photos in their order; the cover is [cover]. */
    val photos: List<PinPhoto> = emptyList(),
    val cover: PinPhoto? = null,
) {
    val name: String get() = title ?: "Untitled pin"
}

const val LIST_PIN_COLUMNS = "id,slug,title,date,end_date,description,created_at,pin_tags(tags(id,name,color,icon_emoji))"

private fun JSONObject.text(name: String): String? =
    if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** The rows of the `pins` table for [LIST_PIN_COLUMNS], without their photos. */
fun parseListPins(json: String): List<ListPin> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map { row ->
        val links = row.optJSONArray("pin_tags") ?: JSONArray()
        ListPin(
            id = row.getString("id"),
            slug = row.getString("slug"),
            title = row.text("title"),
            date = row.text("date"),
            endDate = row.text("end_date"),
            description = row.text("description"),
            createdAt = row.optString("created_at"),
            tags = (0 until links.length()).mapNotNull { links.getJSONObject(it).optJSONObject("tags") }.map(::parseTag),
        )
    }
}

/** A pin's cover: the photo marked as cover, else its first (`pinCoverPhoto` on the web). */
fun coverPhoto(photos: List<StoredPhoto>): StoredPhoto? = photos.firstOrNull { it.cover } ?: photos.firstOrNull()

/** The ways to order the list, as on the web (`BlogPinListOrder`), with the web's words for them. */
enum class ListOrder(val label: String, val newestFirstByDefault: Boolean = false) {
    Chronological("Chronological"),
    Alphabetical("Alphabetical"),
    Created("Created", newestFirstByDefault = true),
}

data class ListSort(val order: ListOrder = ListOrder.Chronological, val newestFirst: Boolean = false) {
    /** The words for the direction, as on the web: "A–Z", "Newest first". */
    val directionLabel: String
        get() = when {
            order == ListOrder.Alphabetical -> if (newestFirst) "Z–A" else "A–Z"
            newestFirst -> "Newest first"
            else -> "Oldest first"
        }

    /** Another order starts in its usual direction, as on the web. */
    fun orderedBy(next: ListOrder) = ListSort(next, next.newestFirstByDefault)

    /** The sort as it is kept on the phone between visits, read back by [parseListSort]. */
    val stored: String get() = "${order.name}:${if (newestFirst) "desc" else "asc"}"
}

/** A kept sort, or the usual one when nothing (or nothing readable) was kept. */
fun parseListSort(stored: String?): ListSort {
    val (name, direction) = stored?.split(":")?.takeIf { it.size == 2 } ?: return ListSort()
    val order = ListOrder.entries.firstOrNull { it.name == name } ?: return ListSort()
    return ListSort(order, newestFirst = direction == "desc")
}

/** The tags the pins carry, each once, by name. */
fun tagsOf(pins: List<ListPin>): List<PinTag> =
    pins.flatMap { it.tags }.distinctBy { it.id }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

/** The pins that have any of the chosen tags, or every pin when none is chosen (`filterPinsByTags` on the web). */
fun pinsWithTags(pins: List<ListPin>, tagIds: Set<String>): List<ListPin> =
    if (tagIds.isEmpty()) pins else pins.filter { pin -> pin.tags.any { it.id in tagIds } }

/**
 * The pins in the chosen order (`orderedBlogPinList` on the web). By day, pins without a day
 * come last in either direction; equal pins keep the order of their ids.
 */
fun orderedPins(pins: List<ListPin>, sort: ListSort): List<ListPin> {
    val sign = if (sort.newestFirst) -1 else 1
    val byId = compareBy<ListPin> { it.id }
    return when (sort.order) {
        ListOrder.Chronological -> pins.sortedWith(
            Comparator<ListPin> { a, b ->
                when {
                    a.date == null && b.date == null -> 0
                    a.date == null -> 1
                    b.date == null -> -1
                    else -> a.date.compareTo(b.date) * sign
                }
            }.then(byId),
        )
        ListOrder.Alphabetical -> pins.sortedWith(
            Comparator<ListPin> { a, b -> String.CASE_INSENSITIVE_ORDER.compare(a.name, b.name) * sign }.then(byId),
        )
        ListOrder.Created -> pins.sortedWith(Comparator<ListPin> { a, b -> a.createdAt.compareTo(b.createdAt) * sign }.then(byId))
    }
}

/** "1 photo", "12 photos", or null for none. */
fun photoCount(count: Int): String? = when (count) {
    0 -> null
    1 -> "1 photo"
    else -> "$count photos"
}

/** The rows of the `photos` table for a whole map, by pin. */
fun photosByPin(json: String): Map<String, List<StoredPhoto>> {
    val rows = JSONArray(json)
    val pinIds = (0 until rows.length()).map { rows.getJSONObject(it).getString("pin_id") }
    return pinIds.zip(parsePhotos(json)).groupBy({ it.first }, { it.second })
}

/** Storage signs this many addresses in one request. */
private const val SIGN_AT_ONCE = 100

/** Reads a map's pins with their photos as the signed-in person. Calls block. */
class ListSource(private val rest: SupabaseRest) {
    /** The map's pins as they were read last, to show at once while [pins] reads them again. */
    fun remembered(mapId: String): List<ListPin>? = ReadLists.of(mapId)

    fun pins(mapId: String): List<ListPin> {
        val version = Changes.pins
        return read(mapId).also { ReadLists.keep(mapId, it, version) }
    }

    /** What people said about the map's pins, from the plugins the map has on, by pin. */
    fun summaries(mapId: String): Map<String, PinSummary> {
        fun rows(plugin: String, query: String) = if (rest.pinPluginIsOn(mapId, plugin)) rest.get("$query&map_id=eq.$mapId") else "[]"
        return pinSummaries(
            rows("reactions", "pin_reactions?select=id,pin_id,user_id,emoji"),
            rows("comments", "pin_comments?select=pin_id"),
        )
    }

    private fun read(mapId: String): List<ListPin> {
        val pins = parseListPins(rest.get("pins?select=$LIST_PIN_COLUMNS&map_id=eq.$mapId"))
        val photos = photosByPin(
            rest.get("photos?select=id,pin_id,storage_path,external_ref,width,height,is_cover&map_id=eq.$mapId&order=sort_order"),
        )
        val signed = photos.values.flatten().mapNotNull { it.storagePath }.chunked(SIGN_AT_ONCE)
            .fold(emptyMap<String, String>()) { all, paths -> all + rest.signedPhotoUrls(paths) }
        return pins.map { pin ->
            val own = photos[pin.id].orEmpty()
            val cover = coverPhoto(own)?.let { photosToShow(listOf(it), signed).firstOrNull() }
            pin.copy(photos = photosToShow(own, signed), cover = cover)
        }
    }
}

/**
 * Each map's pins as the blog and gallery last read them, until a pin changes on this phone.
 * The two are screens of their own, so without this every switch between them starts empty.
 */
internal object ReadLists {
    private const val MAPS_KEPT = 3
    private var version = -1
    private val lists = object : LinkedHashMap<String, List<ListPin>>(MAPS_KEPT, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<ListPin>>?) = size > MAPS_KEPT
    }

    @Synchronized
    fun of(mapId: String, now: Int = Changes.pins): List<ListPin>? = if (version == now) lists[mapId] else null

    @Synchronized
    fun idOf(mapId: String, slug: String, now: Int = Changes.pins): String? = of(mapId, now)?.firstOrNull { it.slug == slug }?.id

    @Synchronized
    fun keep(mapId: String, pins: List<ListPin>, readAt: Int) {
        if (version != readAt) {
            lists.clear()
            version = readAt
        }
        lists[mapId] = pins
    }
}

/** The id of a pin the app has read, by its map and the last part of its address, or null. */
fun readPinId(mapId: String, slug: String): String? = com.curolia.app.ui.pin.readPinId(mapId, slug) ?: ReadLists.idOf(mapId, slug)

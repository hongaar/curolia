package com.curolia.app.ui.edit

import com.curolia.app.data.DEFAULT_PLACE_PATTERN
import com.curolia.app.data.PlaceNames
import com.curolia.app.data.SupabaseRest
import com.curolia.app.data.defaultPlacePattern
import com.curolia.app.data.placeNames
import com.curolia.app.data.storedPlace
import com.curolia.app.ui.map.LngLat
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.mapsettings.CoverPhoto
import com.curolia.app.ui.mapsettings.MapCoverSource
import com.curolia.app.ui.pin.PinLink
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.pin.StoredPhoto
import com.curolia.app.ui.pin.parsePhotos
import com.curolia.app.ui.pin.photosToShow
import java.util.UUID
import com.curolia.app.ui.pin.parseLinks
import com.curolia.app.ui.map.parseTags
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject

/** What the person can change about a pin on the native screen. Days are `2026-03-04`. */
data class PinDraft(
    val title: String = "",
    val date: String? = null,
    val endDate: String? = null,
    val description: String = "",
    val tagIds: Set<String> = emptySet(),
)

/**
 * What is known about the pin's place ([geocode], the web's `PinGeocode`) and the way it is
 * written out ([pattern]). [looking] while the address is being asked for, and [fresh] when it
 * was, so that it is saved with the form.
 */
data class PinPlace(
    val geocode: JSONObject? = null,
    val pattern: String = DEFAULT_PLACE_PATTERN,
    val looking: Boolean = false,
    val fresh: Boolean = false,
) {
    /** The names to choose from, by their pattern. */
    val names: Map<String, String> = placeNames(geocode?.optJSONObject("properties"))

    val name: String? get() = names[pattern]
}

/** A place with the way the pin writes it out, or the web's default when the place cannot be written that way. */
fun pinPlace(geocode: JSONObject?, pattern: String?, fresh: Boolean = false): PinPlace {
    val about = geocode?.optJSONObject("properties")
    return PinPlace(geocode, pattern?.takeIf { it in placeNames(about) } ?: defaultPlacePattern(about), fresh = fresh)
}

/** Whether what is stored is about the spot the pin is at now (`geocodeMatchesCoords`). */
fun knowsPlace(geocode: JSONObject?, at: LngLat): Boolean =
    geocode != null && geocode.optString("source") == "photon" &&
        abs(geocode.optDouble("lat") - at.lat) < 1e-6 && abs(geocode.optDouble("lng") - at.lng) < 1e-6

/** A pin as it was loaded for changing, with the tags its map offers. */
data class EditablePin(
    val id: String,
    val mapId: String,
    val draft: PinDraft,
    val tags: List<PinTag>,
    val at: LngLat,
    val place: PinPlace,
    val links: PinLinks,
    val photos: PinPhotos,
)

/** A photo on the form: how to show it, where it is kept, and whether it was chosen as the cover. */
data class EditPhoto(val photo: PinPhoto, val storagePath: String?, val chosen: Boolean)

/** A pin's photos in their order, and the place in that order the next one gets. */
data class PinPhotos(
    val photos: List<EditPhoto> = emptyList(),
    val nextOrder: Int = 0,
    /** Photos that cannot be shown now, which keep a place after the others when those are reordered. */
    val hidden: List<String> = emptyList(),
    /** The photo the map's own cover was made from, which may be one of another pin. */
    val mapCoverId: String? = null,
) {
    /** The photo that stands for the pin: the chosen one, else the first (`pinCoverPhoto` on the web). */
    val coverId: String? get() = (photos.firstOrNull { it.chosen } ?: photos.firstOrNull())?.photo?.id

    /** The photos in the order of [ids] (`reorderPhotosByIds` on the web). */
    fun inOrder(ids: List<String>): PinPhotos = copy(photos = photos.sortedBy { ids.indexOf(it.photo.id) })
}

/** The photos that can be shown, as the form lists them; a new one goes after all that are saved. */
fun pinPhotos(rows: List<StoredPhoto>, signed: Map<String, String>): PinPhotos {
    val shown = photosToShow(rows, signed).associateBy { it.id }
    return PinPhotos(
        rows.mapNotNull { row -> shown[row.id]?.let { EditPhoto(it, row.storagePath, row.cover) } },
        nextOrder = rows.size,
        hidden = rows.map { it.id }.filter { it !in shown },
    )
}

/** A photo chosen on the phone, read into memory to be sent. Sizes are as the photo is seen. */
class PickedPhoto(val name: String, val type: String, val bytes: ByteArray, val width: Int?, val height: Int?)

/** Where a new photo is kept, as the web names it: the map, the pin, and a name no other photo has. */
fun photoPath(mapId: String, pinId: String, unique: String, name: String): String =
    "$mapId/$pinId/$unique-${name.replace(Regex("[^\\w.-]+"), "_")}"

/** The row of `photos` for a photo that was just stored. */
fun photoRow(mapId: String, pinId: String, path: String, order: Int, width: Int?, height: Int?): JSONObject {
    val row = JSONObject().put("map_id", mapId).put("pin_id", pinId).put("storage_path", path).put("sort_order", order)
    if (width != null && height != null && width > 0 && height > 0) row.put("width", width).put("height", height)
    return row
}

/** A pin's links and the place in their order that the next one gets. */
data class PinLinks(val links: List<PinLink> = emptyList(), val nextOrder: Int = 0)

const val LINK_EDIT_COLUMNS = "id,url,title,description,sort_order"

/** The rows of `pin_links` for [LINK_EDIT_COLUMNS]; a new link goes after the last, as on the web. */
fun parsePinLinks(json: String): PinLinks {
    val rows = JSONArray(json)
    val next = (0 until rows.length()).maxOfOrNull { rows.getJSONObject(it).optInt("sort_order", 0) + 1 } ?: 0
    return PinLinks(parseLinks(json), next)
}

/** A row of `pins` as the form reads it: its map, what can be typed, where it is, and how that place is named. */
data class PinRow(val mapId: String, val draft: PinDraft, val at: LngLat, val place: PinPlace)

private fun JSONObject.text(name: String): String? =
    if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** The row of `pins` for [PIN_EDIT_COLUMNS] as a draft, or null when there is no such pin. */
fun parsePinDraft(json: String): PinRow? {
    val row = JSONArray(json).optJSONObject(0) ?: return null
    val links = row.optJSONArray("pin_tags") ?: JSONArray()
    val draft = PinDraft(
        title = row.text("title").orEmpty(),
        date = row.text("date"),
        endDate = row.text("end_date"),
        // Not trimmed inside: the text is Markdown, where line breaks count.
        description = if (row.isNull("description")) "" else row.optString("description"),
        tagIds = (0 until links.length()).map { links.getJSONObject(it).getString("tag_id") }.toSet(),
    )
    val place = pinPlace(row.optJSONObject("geocode"), row.text("location_label_detail"))
    return PinRow(row.getString("map_id"), draft, LngLat(row.optDouble("lng", 0.0), row.optDouble("lat", 0.0)), place)
}

const val PHOTO_EDIT_COLUMNS = "id,storage_path,external_ref,width,height,is_cover"

const val PIN_EDIT_COLUMNS = "id,map_id,title,date,end_date,description,lat,lng,geocode,location_label_detail,pin_tags(tag_id)"

/**
 * What is wrong with the days, in the web form's words, or null when the draft can be saved.
 */
fun draftProblem(draft: PinDraft): String? = when {
    draft.endDate != null && draft.date == null -> "Clear the end date or set a start date."
    draft.date != null && draft.endDate != null && draft.endDate < draft.date -> "End date must be on or after the start date."
    else -> null
}

/**
 * The fields of `pins` a draft changes, as the web form saves them: nothing typed is null. The
 * place is left as it is while nothing is known about it.
 */
fun pinUpdate(draft: PinDraft, place: PinPlace, now: Instant): JSONObject = JSONObject()
    .put("title", draft.title.trim().ifEmpty { null } ?: JSONObject.NULL)
    .put("description", draft.description.ifBlank { null } ?: JSONObject.NULL)
    .put("date", draft.date ?: JSONObject.NULL)
    .put("end_date", draft.endDate ?: JSONObject.NULL)
    .put("updated_at", now.toString())
    .apply {
        if (place.name != null) put("location_label_detail", place.pattern)
        if (place.fresh && place.geocode != null) put("geocode", place.geocode)
    }

/** A day as the pickers give it (the start of the day in UTC) and back. */
fun dayToMillis(day: String?): Long? = day?.let { runCatching { LocalDate.parse(it).toEpochDay() * 86_400_000L }.getOrNull() }

fun millisToDay(millis: Long?): String? = millis?.let { LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L)).toString() }

/** A day short enough for half the screen's width: "4 Mar 2026". */
fun shortDay(day: String?, locale: Locale = Locale.getDefault()): String? =
    day?.let { runCatching { DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(LocalDate.parse(it)) }.getOrNull() }

/** Reads a pin for changing and saves it, as the signed-in person. Calls block. */
class PinEditSource(private val rest: SupabaseRest, private val places: PlaceNames = PlaceNames()) {
    /** The map's own cover, which can be made from a photo of the pin. */
    val mapCovers = MapCoverSource(rest)

    fun load(id: String): EditablePin? {
        val (mapId, draft, at, place) = parsePinDraft(rest.get("pins?select=$PIN_EDIT_COLUMNS&id=eq.$id")) ?: return null
        val tags = parseTags(rest.get("tags?select=id,name,color,icon_emoji&map_id=eq.$mapId&order=name"))
        return EditablePin(id, mapId, draft, tags, at, place, links(id), photos(mapId, id))
    }

    /** The pin's place as it is stored now, after the pin was moved. */
    fun place(id: String): PinPlace? = parsePinDraft(rest.get("pins?select=$PIN_EDIT_COLUMNS&id=eq.$id"))?.place

    /** Asks what is at a spot, for a pin that does not know it; keeps the way [now] writes it out when it can. */
    fun lookUp(at: LngLat, now: PinPlace): PinPlace {
        val about = places.at(at.lat, at.lng) ?: return now.copy(looking = false)
        return pinPlace(storedPlace(about, at.lat, at.lng), now.pattern, fresh = true)
    }

    /** Saves the pin's fields, then its tags, in the web form's order. */
    fun save(id: String, draft: PinDraft, place: PinPlace) {
        rest.patch("pins?id=eq.$id", pinUpdate(draft, place, Instant.now()))
        rest.delete("pin_tags?pin_id=eq.$id")
        if (draft.tagIds.isNotEmpty()) {
            rest.insert("pin_tags", JSONArray(draft.tagIds.map { JSONObject().put("pin_id", id).put("tag_id", it) }))
        }
    }

    fun links(id: String): PinLinks =
        parsePinLinks(rest.get("pin_links?select=$LINK_EDIT_COLUMNS&pin_id=eq.$id&order=sort_order,created_at"))

    fun removeLink(linkId: String) = rest.delete("pin_links?id=eq.$linkId")

    fun photos(mapId: String, id: String): PinPhotos {
        val rows = parsePhotos(rest.get("photos?select=$PHOTO_EDIT_COLUMNS&pin_id=eq.$id&order=sort_order"))
        val photos = pinPhotos(rows, rest.signedPhotoUrls(rows.mapNotNull { it.storagePath }))
        return if (rows.isEmpty()) photos else photos.copy(mapCoverId = mapCovers.cover(mapId).photoId)
    }

    /** Stores a photo and adds it to the pin, in the web's order: the file first, then its row. */
    fun addPhoto(mapId: String, pinId: String, picked: PickedPhoto, order: Int) {
        val path = photoPath(mapId, pinId, UUID.randomUUID().toString(), picked.name)
        rest.upload(path, picked.bytes, picked.type)
        rest.insert("photos", JSONArray().put(photoRow(mapId, pinId, path, order, picked.width, picked.height)))
    }

    /**
     * Takes a photo off the pin and out of the storage. Answers whether the map's own cover was
     * made from it, which the web app then has to clear.
     */
    fun removePhoto(mapId: String, photo: EditPhoto): Boolean {
        val wasMapCover = mapCovers.cover(mapId).photoId == photo.photo.id
        rest.delete("photos?id=eq.${photo.photo.id}")
        // The photo is off the pin by now; a file that stays behind is only lost room.
        photo.storagePath?.let { runCatching { rest.removeStored(it) } }
        return wasMapCover
    }

    /** Saves the chosen cover; null goes back to the first photo (`persistPinCover` on the web). */
    fun setCover(pinId: String, photoId: String?) {
        if (photoId != null) {
            rest.patch("photos?id=eq.$photoId", JSONObject().put("is_cover", true))
        } else {
            rest.patch("photos?pin_id=eq.$pinId&is_cover=eq.true", JSONObject().put("is_cover", false))
        }
    }

    /** Saves the order of the photos, all at the same time (`persistPinPhotoOrder` on the web). */
    suspend fun setOrder(ids: List<String>) = coroutineScope {
        ids.mapIndexed { index, id ->
            async(Dispatchers.IO) { rest.patch("photos?id=eq.$id", JSONObject().put("sort_order", index)) }
        }.awaitAll()
    }

    /** The photo itself, to make the map's cover of. */
    fun readPhoto(photo: EditPhoto): PickedPhoto =
        mapCovers.read(CoverPhoto(photo.photo.id, photo.storagePath ?: error("The photo is not kept by Curolia")))

    /** Deletes the pin; the database takes its tags, photos and links with it. */
    fun delete(id: String) = rest.delete("pins?id=eq.$id")
}

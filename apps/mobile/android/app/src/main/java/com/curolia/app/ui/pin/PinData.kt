package com.curolia.app.ui.pin

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseTag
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
) {
    val name: String get() = title ?: "Untitled place"
}

/** The columns the pin's page needs. */
const val PIN_DETAIL_COLUMNS =
    "id,slug,title,date,end_date,description,geocode,location_label_detail,pin_tags(tags(id,name,color,icon_emoji))"

private fun JSONObject.text(name: String): String? =
    if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** The levels a place label is built from, as `LOCATION_LABEL_PATTERNS` on the web names them. */
private val PLACE_PATTERNS = listOf(
    "street_city_region_country",
    "street_city_country",
    "city_region_country",
    "city_country",
    "region_country",
    "country",
)

/** The pattern the web app uses when the pin names none it can build (`DEFAULT_LOCATION_LABEL_DETAIL`). */
private const val DEFAULT_PLACE_PATTERN = "street_city_country"

/**
 * A pin's place in words, by the web's rules (`pinLocationLabel`): the levels of the pin's
 * pattern, joined. A pattern cannot be used when a level is missing or repeats the one before.
 */
fun placeLabel(geocode: JSONObject?, pattern: String?): String? {
    val about = geocode?.optJSONObject("properties") ?: return null
    fun first(vararg names: String) = names.firstNotNullOfOrNull { about.text(it) }
    val levels = mapOf(
        "street" to first("street", "name"),
        "city" to first("city", "town", "village"),
        "region" to first("state"),
        "country" to first("country"),
    )
    fun build(name: String): String? {
        val parts = name.split("_").map { levels[it] ?: return null }
        if (parts.zipWithNext().any { (a, b) -> a == b }) return null
        return parts.joinToString(", ")
    }
    val available = PLACE_PATTERNS.filter { build(it) != null }
    val chosen = when {
        pattern in PLACE_PATTERNS -> pattern!!
        DEFAULT_PLACE_PATTERN in available -> DEFAULT_PLACE_PATTERN
        else -> available.firstOrNull() ?: return null
    }
    return build(chosen)
}

/** A row of the `pins` table for [PIN_DETAIL_COLUMNS], without its photos. */
fun parsePinDetail(json: String): PinDetail? {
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
class PinSource(private val rest: SupabaseRest) {
    fun pin(id: String): PinDetail? {
        val pin = parsePinDetail(rest.get("pins?select=$PIN_DETAIL_COLUMNS&id=eq.$id")) ?: return null
        val photos = parsePhotos(
            rest.get("photos?select=id,storage_path,external_ref,width,height,is_cover&pin_id=eq.$id&order=sort_order"),
        )
        val signed = rest.signedPhotoUrls(photos.mapNotNull { it.storagePath })
        return pin.copy(photos = photosToShow(photos, signed))
    }
}

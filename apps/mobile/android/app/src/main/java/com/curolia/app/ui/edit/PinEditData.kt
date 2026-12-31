package com.curolia.app.ui.edit

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.map.LngLat
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.pin.PinLink
import com.curolia.app.ui.pin.parseLinks
import com.curolia.app.ui.map.parseTags
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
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

/** A pin as it was loaded for changing, with the tags its map offers. */
data class EditablePin(val id: String, val draft: PinDraft, val tags: List<PinTag>, val at: LngLat, val links: PinLinks)

/** A pin's links and the place in their order that the next one gets. */
data class PinLinks(val links: List<PinLink> = emptyList(), val nextOrder: Int = 0)

const val LINK_EDIT_COLUMNS = "id,url,title,description,sort_order"

/** The rows of `pin_links` for [LINK_EDIT_COLUMNS]; a new link goes after the last, as on the web. */
fun parsePinLinks(json: String): PinLinks {
    val rows = JSONArray(json)
    val next = (0 until rows.length()).maxOfOrNull { rows.getJSONObject(it).optInt("sort_order", 0) + 1 } ?: 0
    return PinLinks(parseLinks(json), next)
}

/** A row of `pins` as the form reads it: its map, what can be typed, and where it is. */
data class PinRow(val mapId: String, val draft: PinDraft, val at: LngLat)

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
    return PinRow(row.getString("map_id"), draft, LngLat(row.optDouble("lng", 0.0), row.optDouble("lat", 0.0)))
}

const val PIN_EDIT_COLUMNS = "id,map_id,title,date,end_date,description,lat,lng,pin_tags(tag_id)"

/**
 * What is wrong with the days, in the web form's words, or null when the draft can be saved.
 */
fun draftProblem(draft: PinDraft): String? = when {
    draft.endDate != null && draft.date == null -> "Clear the end date or set a start date."
    draft.date != null && draft.endDate != null && draft.endDate < draft.date -> "End date must be on or after the start date."
    else -> null
}

/** The fields of `pins` a draft changes, as the web form saves them: nothing typed is null. */
fun pinUpdate(draft: PinDraft, now: Instant): JSONObject = JSONObject()
    .put("title", draft.title.trim().ifEmpty { null } ?: JSONObject.NULL)
    .put("description", draft.description.ifBlank { null } ?: JSONObject.NULL)
    .put("date", draft.date ?: JSONObject.NULL)
    .put("end_date", draft.endDate ?: JSONObject.NULL)
    .put("updated_at", now.toString())

/** A day as the pickers give it (the start of the day in UTC) and back. */
fun dayToMillis(day: String?): Long? = day?.let { runCatching { LocalDate.parse(it).toEpochDay() * 86_400_000L }.getOrNull() }

fun millisToDay(millis: Long?): String? = millis?.let { LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L)).toString() }

/** A day short enough for half the screen's width: "4 Mar 2026". */
fun shortDay(day: String?, locale: Locale = Locale.getDefault()): String? =
    day?.let { runCatching { DateTimeFormatter.ofPattern("d MMM yyyy", locale).format(LocalDate.parse(it)) }.getOrNull() }

/** Reads a pin for changing and saves it, as the signed-in person. Calls block. */
class PinEditSource(private val rest: SupabaseRest) {
    fun load(id: String): EditablePin? {
        val (mapId, draft, at) = parsePinDraft(rest.get("pins?select=$PIN_EDIT_COLUMNS&id=eq.$id")) ?: return null
        val tags = parseTags(rest.get("tags?select=id,name,color,icon_emoji&map_id=eq.$mapId&order=name"))
        return EditablePin(id, draft, tags, at, links(id))
    }

    /** Saves the pin's fields, then its tags, in the web form's order. */
    fun save(id: String, draft: PinDraft) {
        rest.patch("pins?id=eq.$id", pinUpdate(draft, Instant.now()))
        rest.delete("pin_tags?pin_id=eq.$id")
        if (draft.tagIds.isNotEmpty()) {
            rest.insert("pin_tags", JSONArray(draft.tagIds.map { JSONObject().put("pin_id", id).put("tag_id", it) }))
        }
    }

    fun links(id: String): PinLinks =
        parsePinLinks(rest.get("pin_links?select=$LINK_EDIT_COLUMNS&pin_id=eq.$id&order=sort_order,created_at"))

    fun removeLink(linkId: String) = rest.delete("pin_links?id=eq.$linkId")

    /** Deletes the pin; the database takes its tags, photos and links with it. */
    fun delete(id: String) = rest.delete("pins?id=eq.$id")
}

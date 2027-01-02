package com.curolia.app.ui.tags

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.parseTag
import com.curolia.app.ui.map.parseTags
import java.time.Instant
import kotlin.math.abs
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

/** A tag as its form holds it: the name, the color as `#rrggbb` and the emoji, which may be empty. */
data class TagDraft(val name: String = "", val color: String = DEFAULT_TAG_COLOR, val emoji: String = "") {
    /** Whether the form can be sent: a tag needs a name. */
    val ready get() = name.isNotBlank()
}

/** The form's start for a tag that exists. */
fun draftOf(tag: PinTag) = TagDraft(tag.name, tag.color?.let(::hexOf) ?: DEFAULT_TAG_COLOR, tag.emoji.orEmpty())

/** The fields to save, as the web's tag dialog sends them: no emoji when the field is empty. */
fun tagFields(draft: TagDraft): JSONObject = JSONObject()
    .put("name", draft.name.trim())
    .put("color", draft.color)
    .put("icon_emoji", draft.emoji.trim().ifEmpty { null } ?: JSONObject.NULL)

/** A color as the database keeps it, such as `#2d6a5d`. */
fun hexOf(color: Int): String = "#%06x".format(color and 0xFFFFFF)

/** `hslToHex` on the web: a hue in degrees with saturation and lightness in percent, as `#rrggbb`. */
fun hslToHex(h: Double, s: Double, l: Double): String {
    val hue = ((h % 360) + 360) % 360
    val sat = s / 100
    val light = l / 100
    val c = (1 - abs(2 * light - 1)) * sat
    val x = c * (1 - abs((hue / 60) % 2 - 1))
    val m = light - c / 2
    val (r, g, b) = when {
        hue < 60 -> Triple(c, x, 0.0)
        hue < 120 -> Triple(x, c, 0.0)
        hue < 180 -> Triple(0.0, c, x)
        hue < 240 -> Triple(0.0, x, c)
        hue < 300 -> Triple(x, 0.0, c)
        else -> Triple(c, 0.0, x)
    }
    // JavaScript's Math.round, which rounds a half up.
    fun part(value: Double) = "%02x".format(Math.floor((value + m) * 255 + 0.5).toInt())
    return "#${part(r)}${part(g)}${part(b)}"
}

/** The color of a tag that has none, and one of the colors to choose from (`DEFAULT_PIN_TAG_COLOR` on the web). */
const val DEFAULT_TAG_COLOR = "#2d6a5d"

private const val HUES = 8
private val SHADES = listOf(62.0 to 92.0, 68.0 to 80.0, 74.0 to 64.0, 72.0 to 48.0, 58.0 to 32.0)

/**
 * The colors a tag can get: five rows of eight hues, from light to dark. The same rules and test
 * cases as `apps/web/src/lib/preset-pin-tag-colors.ts`, so change both together.
 */
val TAG_COLORS: List<List<String>> = SHADES.mapIndexed { row, (s, l) ->
    List(HUES) { column -> if (row == 4 && column == 3) DEFAULT_TAG_COLOR else hslToHex(column * 360.0 / HUES, s, l) }
}

/** The color a new tag starts with: any of [TAG_COLORS] (`randomPresetTagColor` on the web). */
fun randomTagColor(random: Random = Random.Default): String = TAG_COLORS.flatten().random(random)

/** Adds and changes a map's tags as the signed-in person, as the web's tag dialog does. Calls block. */
class TagSource(private val rest: SupabaseRest) {
    fun tags(mapId: String): List<PinTag> = parseTags(rest.get("tags?select=id,name,color,icon_emoji&map_id=eq.$mapId&order=name"))

    /** Adds a tag to the map and gives it back as the database keeps it. */
    fun add(mapId: String, draft: TagDraft): PinTag =
        parseTag(JSONArray(rest.insertReturning("tags", tagFields(draft).put("map_id", mapId))).getJSONObject(0))

    fun change(id: String, draft: TagDraft) {
        rest.patch("tags?id=eq.$id", tagFields(draft).put("updated_at", Instant.now().toString()))
    }
}

/**
 * Saves a tag's form: a new tag when [tag] is null. Gives the tag's id, or throws with why not.
 * A changed tag changes how its pins look, so the screens that show pins read them again.
 */
fun TagSource.save(mapId: String, tag: PinTag?, draft: TagDraft): String {
    if (tag == null) return add(mapId, draft).id.also { com.curolia.app.data.Changes.tagsChanged() }
    change(tag.id, draft)
    com.curolia.app.data.Changes.pinsChanged()
    return tag.id
}

package com.curolia.app.ui.deleteaccount

import com.curolia.app.data.SupabaseRest
import org.json.JSONObject

/** A map the person owns, which goes with the account. [members] are the other people who lose it. */
data class DoomedMap(val name: String, val emoji: String?, val pins: Int, val photos: Int, val members: Int)

/**
 * What deleting the account does, in numbers (`account_deletion_summary` in the database).
 *
 * @param joinedMaps Maps of other people the person is a member of.
 * @param pinsElsewhere Pins the person added to those maps, which stay.
 * @param comments Comments the person wrote on other people's maps, which go.
 */
data class DeletionSummary(val maps: List<DoomedMap>, val joinedMaps: Int, val pinsElsewhere: Int, val comments: Int)

fun parseDeletionSummary(json: String): DeletionSummary {
    val all = JSONObject(json)
    val maps = all.getJSONArray("maps")
    return DeletionSummary(
        maps = (0 until maps.length()).map { maps.getJSONObject(it) }.map {
            DoomedMap(
                name = it.getString("name"),
                emoji = if (it.isNull("emoji")) null else it.getString("emoji").ifBlank { null },
                pins = it.getInt("pins"),
                photos = it.getInt("photos"),
                members = it.getInt("members"),
            )
        },
        joinedMaps = all.getInt("joined_maps"),
        pinsElsewhere = all.getInt("pins_elsewhere"),
        comments = all.getInt("comments"),
    )
}

/** The functions below follow `apps/web/src/lib/delete-account.ts`, so change them together. */
fun plural(count: Int, one: String, many: String = "${one}s"): String = "$count ${if (count == 1) one else many}"

/** One map in words: "12 pins, 30 photos, shared with 2 people". */
fun doomedMapLine(map: DoomedMap): String = listOfNotNull(
    plural(map.pins, "pin"),
    plural(map.photos, "photo"),
    if (map.members > 0) "shared with ${plural(map.members, "person", "people")}" else null,
).joinToString(", ")

/** What becomes of the person's work on other people's maps. */
fun whatStays(summary: DeletionSummary): String = listOfNotNull(
    "You are a member of ${plural(summary.joinedMaps, "map")} of other people.",
    if (summary.pinsElsewhere > 0) {
        "What you added there (${plural(summary.pinsElsewhere, "pin")}, with photos) stays on those maps without your name. " +
            "Delete it first if you want it gone."
    } else {
        "Those maps stay as they are."
    },
    if (summary.comments > 0) "Your ${plural(summary.comments, "comment")} there ${if (summary.comments == 1) "is" else "are"} deleted." else null,
).joinToString(" ")

/** Whether the typed text is the account's email address, which confirms the deletion. */
fun confirmsDeletion(typed: String, email: String?): Boolean =
    !email.isNullOrBlank() && typed.trim().equals(email.trim(), ignoreCase = true)

/** Reads what the signed-in person's account holds. Calls block. */
class DeleteAccountSource(private val rest: SupabaseRest) {
    fun email(): String? = rest.userEmail()

    fun summary(): DeletionSummary = parseDeletionSummary(rest.rpc("account_deletion_summary", JSONObject()))
}

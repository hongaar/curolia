package com.curolia.app.nav

import com.curolia.app.ui.moderation.parseBlockedPeople
import org.json.JSONArray
import org.json.JSONObject

private fun JSONObject.word(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

private fun rowsOf(answer: String): List<JSONObject> = JSONArray(answer).let { rows -> (0 until rows.length()).map(rows::getJSONObject) }

/** A database function's answer that is one number. */
private fun count(answer: String): Int = answer.trim().toDoubleOrNull()?.toInt() ?: 0

/**
 * What a person's page shows to whoever asks, as the public profile screen reads it
 * (`parsePublicProfile`). The rules are those of the web's `public-profile-page.tsx`, so change
 * both together: a public or unlisted profile shows, a restricted one only its card until the
 * person is an approved follower, and a private one only to its owner.
 *
 * @param openRequests The address ends in `?followers=requests`.
 */
fun lookUpProfile(rows: MapRows, maps: MapDirectory, slug: String, loginPath: String, openRequests: Boolean = false): JSONObject {
    val viewer = rows.userId()
    val (profileId, canonical) = maps.resolveProfile(slug) ?: return JSONObject().put("kind", "missing").put("login", loginPath)
    val visibility = rowsOf(rows.rpc("resolve_profile_slug", JSONObject().put("p_slug", canonical.lowercase()))).firstOrNull()?.word("visibility")
    fun only(kind: String) = JSONObject().put("kind", kind).put("login", loginPath)

    if (viewer != null && viewer != profileId) {
        val blocked = parseBlockedPeople(rows.rpc("list_blocked_profiles", JSONObject())).firstOrNull { it.person.id == profileId }
        if (blocked != null) return only("blocked").put("id", profileId).put("name", blocked.person.name)
    }

    val profile = rowsOf(rows.get("profiles?select=id,slug,display_name,bio,avatar_url,gravatar_hash,visibility&id=eq.$profileId")).firstOrNull()
        ?: if (visibility == "unlisted") rowsOf(rows.rpc("get_unlisted_profile", JSONObject().put("p_slug", canonical))).firstOrNull() else null
    if (profile == null) {
        // The row is hidden: restricted for someone who is no approved follower, or private.
        if (visibility == "restricted") {
            if (viewer == null) return only("restricted_signed_out")
            val card = rowsOf(rows.rpc("get_restricted_profile_card", JSONObject().put("p_slug", canonical))).firstOrNull()
            if (card != null) {
                return only("restricted")
                    .put("id", card.getString("id"))
                    .put("name", card.word("display_name") ?: card.getString("slug"))
                    .put("avatar", card.word("avatar_url") ?: card.word("gravatar_hash")?.let(::gravatarOfHash) ?: JSONObject.NULL)
                    .put("follow", card.word("follow_status") ?: JSONObject.NULL)
                    .put("canFollow", true)
            }
        }
        return only(if (visibility == "public" || visibility == "unlisted") "missing" else "private")
    }

    val owner = viewer == profileId
    val shown = profile.word("visibility")
    if (shown == "private" && !owner) return only("private")

    val follow = if (viewer != null && !owner) scalar(rows.rpc("profile_follow_status", JSONObject().put("p_following_id", profileId))) else null
    val result = only("ok")
        .put("id", profileId)
        .put("name", profile.word("display_name") ?: profile.word("slug") ?: "Traveler")
        .put("bio", profile.word("bio") ?: JSONObject.NULL)
        .put("avatar", profile.word("avatar_url") ?: profile.word("gravatar_hash")?.let(::gravatarOfHash) ?: JSONObject.NULL)
        .put("owner", owner)
        .put("requiresApproval", shown == "restricted")
        .put("follow", follow ?: JSONObject.NULL)
        .put("canFollow", viewer != null && !owner && shown != "private")
        .put("removeFollowers", owner && shown == "restricted")
        // The link in a notification about a follow request: the owner's list opens with the page.
        .put("openRequests", owner && openRequests)
    if (owner || shown == "public" || shown == "unlisted" || (shown == "restricted" && follow == "approved")) {
        result.put("followers", count(rows.rpc("profile_follower_count", JSONObject().put("p_profile_id", profileId))))
        result.put("following", count(rows.rpc("profile_following_count", JSONObject().put("p_profile_id", profileId))))
    }
    return result.put("maps", profileMaps(rows, profileId, canonical, owner))
}

/** The maps on a person's page, newest change first (`fetchProfileMaps` on the web): all of them for the owner, else the ones the database lets this viewer see. */
private fun profileMaps(rows: MapRows, profileId: String, slug: String, owner: Boolean): JSONArray {
    val columns = "id,name,slug,description,cover_url,icon_emoji,updated_at,pins(count)"
    val found = if (owner) {
        rowsOf(rows.get("maps?select=$columns&created_by_user_id=eq.$profileId"))
    } else {
        val ids = JSONArray(rows.rpc("list_profile_map_ids", JSONObject().put("p_profile_id", profileId))).let { all -> (0 until all.length()).map(all::getString) }
        if (ids.isEmpty()) emptyList() else rowsOf(rows.get("maps?select=$columns&id=in.(${ids.joinToString(",")})"))
    }
    return JSONArray(
        found.sortedByDescending { it.optString("updated_at") }.map {
            JSONObject()
                .put("id", it.getString("id"))
                .put("name", it.getString("name"))
                .put("description", it.word("description") ?: JSONObject.NULL)
                .put("cover", it.word("cover_url") ?: JSONObject.NULL)
                .put("emoji", it.word("icon_emoji") ?: com.curolia.app.ui.mapsettings.DEFAULT_MAP_ICON)
                .put("updated", it.getString("updated_at"))
                .put("pins", it.optJSONArray("pins")?.optJSONObject(0)?.optInt("count") ?: 0)
                .put("path", "/$slug/${it.getString("slug")}")
        },
    )
}

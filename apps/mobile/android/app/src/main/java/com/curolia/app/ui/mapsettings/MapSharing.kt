package com.curolia.app.ui.mapsettings

import com.curolia.app.data.SupabaseRest
import org.json.JSONArray
import org.json.JSONObject

/** What someone may do on a map, with the web's names (`map-member-roles.ts`). */
enum class MapRole(val id: String, val label: String) {
    Owner("owner", "Owner"),
    Contributor("editor", "Contributor"),
    Viewer("viewer", "Viewer"),
    ;

    companion object {
        /** The roles that can be given; an owner is made by transferring the map. */
        val given = listOf(Viewer, Contributor)

        fun of(id: String?): MapRole = entries.firstOrNull { it.id == id } ?: Viewer
    }
}

/** Who may see a map, with the web's names and explanations (`apps/web/src/lib/visibility.ts`). */
enum class MapVisibility(val id: String, val label: String, val hint: String) {
    Public("public", "Public", "Visible to anyone, including search engines and AI agents."),
    Unlisted(
        "unlisted",
        "Unlisted",
        "Visible to anyone with the link. Search engines and AI agents are asked not to index this map.",
    ),
    Private("private", "Private", "Visible only to members of this map."),
    ;

    companion object {
        fun of(id: String?): MapVisibility = entries.firstOrNull { it.id == id } ?: Private
    }
}

/** @param email Known only for the person themselves. */
data class MapMember(
    val id: String,
    val name: String,
    val role: MapRole,
    val self: Boolean = false,
    val email: String? = null,
    val avatarUrl: String? = null,
)

data class PendingInvitation(val id: String, val email: String, val role: MapRole)

/** Who a map is shared with. The invitations are read for the map's owner only. */
data class MapSharing(
    val name: String,
    val visibility: MapVisibility,
    val showOnProfile: Boolean,
    val members: List<MapMember>,
    val invitations: List<PendingInvitation> = emptyList(),
    /** The owner's profile is private, so a map others can open shows a name they may not expect. */
    val privateProfile: Boolean = false,
)

private fun rows(json: String): List<JSONObject> = JSONArray(json).let { all -> (0 until all.length()).map(all::getJSONObject) }

private fun JSONObject.text(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** The people of a map from its rows of `map_members` and their rows of `profiles`. */
fun mapMembers(members: String, profiles: String, self: String?, selfEmail: String?): List<MapMember> {
    val byId = rows(profiles).associateBy { it.getString("id") }
    return rows(members).map { row ->
        val id = row.getString("user_id")
        val profile = byId[id]
        MapMember(
            id = id,
            name = profile?.text("display_name") ?: if (id == self) "You" else "Member",
            role = MapRole.of(row.text("role")),
            self = id == self,
            email = selfEmail.takeIf { id == self },
            avatarUrl = profile?.text("avatar_url"),
        )
    }
}

fun parseInvitations(json: String): List<PendingInvitation> =
    rows(json).map { PendingInvitation(it.getString("id"), it.text("invitee_email").orEmpty(), MapRole.of(it.text("invited_role"))) }

/** Reads and changes who a map is shared with, by the database's own functions. Calls block. */
class MapSharingSource(private val rest: SupabaseRest) {
    /** Null when the map is not there any more. */
    fun sharing(mapId: String, owner: Boolean): MapSharing? {
        val map = rows(rest.get("maps?select=name,visibility,show_on_profile&id=eq.$mapId")).firstOrNull() ?: return null
        val self = rest.userId()
        val members = rest.get("map_members?select=user_id,role&map_id=eq.$mapId")
        val ids = rows(members).map { it.getString("user_id") }
        val profiles =
            if (ids.isEmpty()) "[]" else rest.get("profiles?select=id,display_name,avatar_url&id=in.(${ids.joinToString(",")})")
        return MapSharing(
            name = map.text("name").orEmpty(),
            visibility = MapVisibility.of(map.text("visibility")),
            showOnProfile = map.optBoolean("show_on_profile", false),
            members = mapMembers(members, profiles, self, rest.userEmail()),
            invitations = if (owner) {
                parseInvitations(
                    rest.get("map_invitations?select=id,invitee_email,invited_role&map_id=eq.$mapId&status=eq.pending&order=created_at.desc"),
                )
            } else {
                emptyList()
            },
            privateProfile = owner && self != null &&
                rows(rest.get("profiles?select=visibility&id=eq.$self")).firstOrNull()?.text("visibility") == "private",
        )
    }

    fun invite(mapId: String, email: String, role: MapRole) {
        rest.rpc("invite_map_member", onMap(mapId).put("p_invitee_email", email.trim()).put("p_invited_role", role.id))
    }

    fun cancelInvitation(id: String) {
        rest.rpc("cancel_map_invitation", JSONObject().put("p_invitation_id", id))
    }

    fun changeRole(mapId: String, member: String, role: MapRole) {
        rest.rpc("update_map_member_role", onMap(mapId).put("p_user_id", member).put("p_role", role.id))
    }

    fun removeMember(mapId: String, member: String) {
        rest.rpc("remove_map_member", onMap(mapId).put("p_user_id", member))
    }

    fun setVisibility(mapId: String, visibility: MapVisibility) {
        rest.rpc("set_map_visibility", onMap(mapId).put("p_visibility", visibility.id))
    }

    fun setShowOnProfile(mapId: String, show: Boolean) {
        rest.rpc("set_map_show_on_profile", onMap(mapId).put("p_show", show))
    }

    fun transfer(mapId: String, email: String) {
        rest.rpc("transfer_map_ownership_by_email", onMap(mapId).put("p_new_owner_email", email.trim()))
    }

    fun delete(mapId: String) {
        rest.rpc("delete_map", onMap(mapId))
    }

    private fun onMap(id: String) = JSONObject().put("p_map_id", id)
}

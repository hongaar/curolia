package com.curolia.app.ui.profile

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.edit.PickedPhoto
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/** Who may see a profile, with the web's names and explanations (`apps/web/src/lib/visibility.ts`). */
enum class ProfileVisibility(val id: String, val label: String, val hint: String) {
    Public("public", "Public", "Visible to anyone, including search engines and AI agents."),
    Unlisted(
        "unlisted",
        "Unlisted",
        "Visible to anyone with the link. Search engines and AI agents are asked not to index your profile.",
    ),
    Restricted(
        "restricted",
        "Restricted",
        "Only followers you approve can see your profile. Search engines and AI agents are asked not to index your profile.",
    ),
    Private("private", "Private", "Only you can see your profile."),
}

/** What the person types on the profile form. */
data class ProfileDraft(val displayName: String = "", val bio: String = "", val slug: String = "")

data class OwnProfile(
    val draft: ProfileDraft,
    /** The profile URL as it is saved, which the web app needs to tell a new one from it. */
    val savedSlug: String?,
    val avatarUrl: String?,
    val visibility: ProfileVisibility,
)

const val MAX_BIO_LENGTH = 500
/** A bigger photo is made smaller before it is stored, as on the web (`fit-image.ts`). */
const val MAX_AVATAR_BYTES = 2 * 1024 * 1024
const val MAX_AVATAR_SIDE = 1024

fun parseOwnProfile(json: String): OwnProfile? {
    val rows = JSONArray(json)
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    fun text(name: String) = if (row.isNull(name)) null else row.optString(name).ifEmpty { null }
    return OwnProfile(
        draft = ProfileDraft(text("display_name").orEmpty(), text("bio").orEmpty(), text("slug").orEmpty()),
        savedSlug = text("slug"),
        avatarUrl = text("avatar_url"),
        visibility = ProfileVisibility.entries.firstOrNull { it.id == text("visibility") } ?: ProfileVisibility.Private,
    )
}

/** Where a person's photo is kept, or null for a kind of picture that is not taken (as on the web). */
fun avatarPath(userId: String, type: String): String? = when (type) {
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/gif" -> "gif"
    "image/webp" -> "webp"
    else -> null
}?.let { "$userId/avatar.$it" }

/** The path in the `avatars` storage behind a photo's address, or null for a photo kept elsewhere. */
fun avatarStoredPath(url: String): String? =
    url.substringAfter("/object/public/avatars/", "").substringBefore('?').ifEmpty { null }

/** Whether a chosen photo can be stored as it is; any other is made into a smaller JPEG first. */
fun fitsAsAvatar(photo: PickedPhoto): Boolean =
    avatarPath("", photo.type) != null && photo.bytes.size <= MAX_AVATAR_BYTES

/** Reads and changes the signed-in person's own profile. Calls block. */
class ProfileSource(private val rest: SupabaseRest) {
    fun email(): String? = rest.userEmail()

    fun profile(): OwnProfile? {
        val user = rest.userId() ?: return null
        return parseOwnProfile(rest.get("profiles?select=display_name,bio,slug,avatar_url,visibility&id=eq.$user"))
    }

    fun setVisibility(visibility: ProfileVisibility) {
        rest.rpc("set_profile_visibility", JSONObject().put("p_visibility", visibility.id))
    }

    /** Stores the photo in place of the one before it and returns its address. */
    fun uploadAvatar(photo: PickedPhoto): String {
        val user = rest.userId() ?: error("Signed out")
        val path = avatarPath(user, photo.type) ?: error("Not a picture that can be used")
        rest.uploadPublic("avatars", path, photo.bytes, photo.type)
        // A new photo is stored in the place of the old one, so it needs a new address to be loaded.
        val url = "${rest.publicUrl("avatars", path)}?v=${System.currentTimeMillis()}"
        setAvatar(user, url)
        return url
    }

    fun removeAvatar(url: String) {
        val user = rest.userId() ?: error("Signed out")
        // A photo that cannot be taken away stays in the storage, unused.
        avatarStoredPath(url)?.let { runCatching { rest.removeStored("avatars", it) } }
        setAvatar(user, null)
    }

    private fun setAvatar(user: String, url: String?) {
        val fields = JSONObject().put("avatar_url", url ?: JSONObject.NULL).put("updated_at", Instant.now().toString())
        rest.patch("profiles?id=eq.$user", fields)
    }
}

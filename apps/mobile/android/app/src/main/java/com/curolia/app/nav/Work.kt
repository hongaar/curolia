package com.curolia.app.nav

import com.curolia.app.data.AnsweredException
import com.curolia.app.data.Changes
import com.curolia.app.data.PlaceNames
import com.curolia.app.data.RefusedException
import com.curolia.app.data.SupabaseRest
import com.curolia.app.data.defaultPlacePattern
import com.curolia.app.data.placeTitle
import com.curolia.app.data.storedPlace
import com.curolia.app.ui.mapsettings.DEFAULT_MAP_ICON
import java.net.URI
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/** Work that did not go through, in words for the person. */
class NotDone(message: String) : Exception(message)

/** Where the app goes once the work is done, if anywhere. */
data class Done(
    val goTo: String? = null,
    val replace: Boolean = false,
    /** Whether everything before it is left behind, so that back does not lead there. */
    val fresh: Boolean = false,
)

/**
 * The work a screen leaves to whoever shows it (`ScreenHost.ask`): naming a place, reading a
 * link's page, the rules for a profile URL. The web app did this while it drew the pages
 * underneath; each piece names the web code whose rules it follows, so change them together.
 *
 * It asks the database and waits, so call it off the main thread.
 */
class Work(private val rest: SupabaseRest, private val maps: MapDirectory, private val places: PlaceNames = PlaceNames()) {
    /**
     * Does [what] with the [data] the screen sent, for the screen that was opened with [params].
     * Throws [NotDone] with words for the person when it cannot.
     */
    fun run(what: String, data: JSONObject, params: JSONObject): Done = when (what) {
        "addPin" -> addPin(params.getString("id"), params.getString("path"), data.getDouble("lat"), data.getDouble("lng"), data.optDouble("zoom"))
        "movePin" -> movePin(params.getString("id"), data.getDouble("lat"), data.getDouble("lng"))
        "movePinToMap" -> movePinToMap(params.getString("id"), data.getString("map"))
        // From the map, where the pin is the one whose marker was pressed.
        "moveMarker" -> movePin(data.getString("pin"), data.getDouble("lat"), data.getDouble("lng")).also { Changes.pinsChanged() }
        "addLink" -> addLink(params.getString("id"), params.getString("mapId"), data.getString("url"), data.optInt("order"))
        "sharedLink" -> sharedLink(params.getString("id"), params.getString("path"), data.getString("url"))
        "removeMapCover" -> removeMapCover(params.getString("mapId"))
        "saveProfile" -> saveProfile(data)
        "openProfile" -> openProfile()
        "tourDone" -> tourDone()
        "setPluginEnabled" -> setPluginEnabled(data.getString("id"), data.getBoolean("enabled"))
        "newMap" -> newMap(data.getString("name"), data.optString("icon"))
        "mapDeleted" -> mapDeleted(params.getString("id"))
        "pinsImported" -> Done().also { Changes.pinsChanged() }
        "mapChanged" -> Done().also { maps.forget() }
        "profileChanged", "pluginChanged" -> Done()
        "toggleFollow" -> toggleFollow(JSONObject(params.getString("profile")))
        "blockProfile" -> blockProfile(data.getString("id"), params)
        "unblockProfile" -> unblockProfile(data.getString("id"))
        "accept" -> acceptInvitation(params.getString("invitation"))
        "decline" -> declineInvitation(params.getString("invitation"))
        else -> throw NotDone("Cannot do \"$what\"")
    }

    /** `useBlockProfile` on the web: a map of theirs that is open can no longer be read, so the person goes home. */
    private fun blockProfile(profileId: String, params: JSONObject): Done {
        refusedInWords { rest.rpc("block_profile", JSONObject().put("p_profile_id", profileId)) }
        peopleChanged()
        val (profile, map) = mapIn(params) ?: return Done()
        // When the map cannot be asked for now, the person stays where they are.
        val gone = runCatching { maps.find(profile, map) == null }.getOrDefault(false)
        return if (gone) Done("/", fresh = true) else Done()
    }

    private fun unblockProfile(profileId: String): Done {
        refusedInWords { rest.rpc("unblock_profile", JSONObject().put("p_profile_id", profileId)) }
        peopleChanged()
        return Done()
    }

    /** Pins are read again too, for the comments and reactions that come and go with a person. */
    private fun peopleChanged() {
        maps.forget()
        Changes.pinsChanged()
    }

    private fun refusedInWords(ask: () -> Unit) = try {
        ask()
    } catch (error: RefusedException) {
        throw NotDone(error.message.orEmpty())
    }

    private fun now() = Instant.now().toString()

    /** `createPinAtLocation` on the web: the new pin gets the place's name for the map's zoom as its title. */
    private fun addPin(mapId: String, mapPath: String, lat: Double, lng: Double, zoom: Double): Done {
        val about = places.at(lat, lng)
        val row = JSONObject()
            .put("map_id", mapId)
            .put("title", about?.let { placeTitle(it, zoom) } ?: JSONObject.NULL)
            .put("geocode", about?.let { storedPlace(it, lat, lng) } ?: JSONObject.NULL)
            .put("location_label_detail", defaultPlacePattern(about))
            .put("lat", lat)
            .put("lng", lng)
        val pin = JSONArray(rest.insertReturning("pins", row)).getJSONObject(0)
        Changes.pinsChanged()
        return Done("$mapPath/pin/${pin.getString("slug")}/edit")
    }

    /** `relocatePinAtLocation` on the web. */
    private fun movePin(pinId: String, lat: Double, lng: Double): Done {
        val about = places.at(lat, lng)
        rest.patch(
            "pins?id=eq.$pinId",
            JSONObject()
                .put("geocode", about?.let { storedPlace(it, lat, lng) } ?: JSONObject.NULL)
                .put("location_label_detail", defaultPlacePattern(about))
                .put("lat", lat)
                .put("lng", lng)
                .put("updated_at", now()),
        )
        return Done()
    }

    /**
     * `confirmMovePin` on the web's pin form: the pin goes to another of the person's maps with
     * its photos, whose files are stored under the map, and its links. Its tags stay behind,
     * because a tag belongs to a map.
     */
    private fun movePinToMap(pinId: String, mapId: String): Done {
        val target = maps.memberMaps().firstOrNull { it.id == mapId } ?: throw NotDone("Could not move pin")
        try {
            val photos = JSONArray(rest.get("photos?select=id,storage_path&pin_id=eq.$pinId"))
            for (photo in (0 until photos.length()).map(photos::getJSONObject)) {
                val path = photo.word("storage_path") ?: continue
                val next = pathInMap(path, mapId, pinId) ?: continue
                rest.upload(next, rest.storedPhoto(path), pictureType(path))
                rest.patch("photos?id=eq.${photo.getString("id")}", JSONObject().put("map_id", mapId).put("storage_path", next))
                runCatching { rest.removeStored(path) }
            }
            rest.delete("pin_tags?pin_id=eq.$pinId")
            rest.patch("pin_links?pin_id=eq.$pinId", JSONObject().put("map_id", mapId))
            rest.patch("pins?id=eq.$pinId", JSONObject().put("map_id", mapId).put("updated_at", now()))
            // The database gives the pin another address when the new map has one of that name.
            val slug = JSONArray(rest.get("pins?select=slug&id=eq.$pinId")).optJSONObject(0)?.word("slug") ?: throw NotDone("Could not move pin")
            Changes.pinsChanged()
            return Done("${target.path}/pin/$slug", replace = true)
        } catch (error: NotDone) {
            throw error
        } catch (error: Exception) {
            throw NotDone("Could not move pin")
        }
    }

    /** `addPinLink` on the web: a page that gives nothing about itself still gets its link. */
    private fun addLink(pinId: String, mapId: String, typed: String, order: Int): Done {
        val url = normalLink(typed) ?: throw NotDone("Enter a valid http(s) URL.")
        val page = runCatching { JSONObject(rest.callFunction("link-metadata", JSONObject().put("url", url))) }.getOrNull()
            ?.takeIf { !it.has("error") && it.word("url") != null }
        fun about(name: String): Any = page?.word(name) ?: JSONObject.NULL
        rest.insert(
            "pin_links",
            JSONArray().put(
                JSONObject()
                    .put("map_id", mapId)
                    .put("pin_id", pinId)
                    .put("url", page?.word("finalUrl") ?: url)
                    .put("title", about("title"))
                    .put("description", about("description"))
                    .put("image_url", about("imageUrl"))
                    .put("favicon_url", about("faviconUrl"))
                    .put("sort_order", order),
            ),
        )
        return Done()
    }

    /** `createPinFromLinkMetadata` on the web: a link that names a place becomes a pin there, with the link on it. */
    private fun sharedLink(mapId: String, mapPath: String, url: String): Done {
        val page = runCatching { JSONObject(rest.callFunction("link-metadata", JSONObject().put("url", url))) }.getOrNull()
            ?.takeIf { !it.has("error") } ?: throw NotDone("Could not create pin from link.")
        val spot = page.optJSONObject("location") ?: throw NotDone("No location found in this link.")
        val (lat, lng) = spot.getDouble("lat") to spot.getDouble("lng")
        val about = places.at(lat, lng)
        val title = page.word("title") ?: about?.let { placeTitle(it, SHARED_LINK_ZOOM) }?.ifBlank { null } ?: spot.word("label")
        val pin = JSONArray(
            rest.insertReturning(
                "pins",
                JSONObject()
                    .put("map_id", mapId)
                    .put("title", title ?: JSONObject.NULL)
                    .put("description", page.word("description") ?: JSONObject.NULL)
                    .put("geocode", about?.let { storedPlace(it, lat, lng) } ?: JSONObject.NULL)
                    .put("location_label_detail", defaultPlacePattern(about))
                    .put("lat", lat)
                    .put("lng", lng),
            ),
        ).getJSONObject(0)
        fun about(name: String): Any = page.word(name) ?: JSONObject.NULL
        rest.insert(
            "pin_links",
            JSONArray().put(
                JSONObject()
                    .put("map_id", mapId)
                    .put("pin_id", pin.getString("id"))
                    .put("url", page.word("finalUrl") ?: page.word("url") ?: url)
                    .put("title", about("title"))
                    .put("description", about("description"))
                    .put("image_url", about("imageUrl"))
                    .put("favicon_url", about("faviconUrl"))
                    .put("sort_order", 0),
            ),
        )
        Changes.pinsChanged()
        return Done("$mapPath/pin/${pin.getString("slug")}/edit")
    }

    /** `removeMapCover` on the web: a file that stays behind is no reason to keep the cover. */
    private fun removeMapCover(mapId: String): Done {
        rest.patch("maps?id=eq.$mapId", JSONObject().put("cover_url", JSONObject.NULL).put("cover_photo_id", JSONObject.NULL).put("updated_at", now()))
        return Done()
    }

    /** `saveProfile` and `validateProfileSlugInput` on the web, with their words. */
    private fun saveProfile(data: JSONObject): Done {
        val userId = rest.userId() ?: throw NotDone("Signed out")
        val slug = data.optString("slug").trim()
        val current = if (data.isNull("currentSlug")) "" else data.optString("currentSlug").trim()
        if (slug.isNotEmpty() && slug != current) {
            val plain = words { scalar(rest.rpc("slugify_text", JSONObject().put("p_raw", slug))) }
                ?: throw NotDone("Enter a profile URL with letters or numbers.")
            val claimed = words { scalar(rest.rpc("profile_claim_slug", JSONObject().put("p_profile_id", userId).put("p_desired", slug))) }
            if (claimed != plain) throw NotDone("“$plain” is not available. Try a different profile URL.")
        }
        val fields = JSONObject()
            .put("display_name", data.optString("displayName").trim().ifEmpty { null } ?: JSONObject.NULL)
            .put("bio", data.optString("bio").trim().ifEmpty { null } ?: JSONObject.NULL)
            .put("updated_at", now())
        if (slug.isNotEmpty()) fields.put("slug", slug)
        try {
            rest.patch("profiles?id=eq.$userId", fields)
        } catch (error: AnsweredException) {
            throw NotDone(profileProblem(error.code, error.words))
        }
        maps.forget()
        return Done()
    }

    /** The database's own words when it refuses, as the web shows them. */
    private fun <T> words(ask: () -> T): T = try {
        ask()
    } catch (error: AnsweredException) {
        throw NotDone(error.words.ifEmpty { "Could not save profile." })
    }

    /** `useOpenOwnProfile` on the web: the person's public page, or the form while they have none. */
    private fun openProfile(): Done {
        val slug = rest.userId()?.let { JSONArray(rest.get("profiles?select=slug&id=eq.$it")).optJSONObject(0)?.word("slug") }
        return Done(if (slug != null) "/$slug" else "/profile")
    }

    /** `setOnboardingCompleted` on the web: the profile keeps that the person has seen the welcome tour. */
    private fun tourDone(): Done {
        val userId = rest.userId() ?: throw NotDone("Signed out")
        rest.patch("profiles?id=eq.$userId", JSONObject().put("onboarding_completed", true))
        return Done()
    }

    /** `setPluginEnabled` on the web: keeps what the person had set up. */
    private fun setPluginEnabled(id: String, enabled: Boolean): Done {
        val userId = rest.userId() ?: throw NotDone("Signed out")
        try {
            val current = JSONArray(rest.get("user_plugins?select=config,status&user_id=eq.$userId&plugin_type_id=eq.$id")).optJSONObject(0)
            rest.upsert(
                "user_plugins",
                "user_id,plugin_type_id",
                JSONObject()
                    .put("user_id", userId)
                    .put("plugin_type_id", id)
                    .put("enabled", enabled)
                    .put("config", current?.optJSONObject("config") ?: JSONObject())
                    .put("status", if (enabled) current?.word("status") ?: "pending" else "disabled"),
            )
        } catch (error: java.io.IOException) {
            throw NotDone("Could not change the plugin. Try again.")
        }
        return Done()
    }

    /** `useProfileFollow` on the web: following again takes it back. */
    private fun toggleFollow(profile: JSONObject): Done {
        val id = profile.word("id") ?: throw NotDone("Could not change who you follow. Try again.")
        try {
            rest.rpc(if (profile.word("follow") != null) "unfollow_profile" else "follow_profile", JSONObject().put("p_following_id", id))
        } catch (error: java.io.IOException) {
            throw NotDone("Could not change who you follow. Try again.")
        }
        return Done()
    }

    /** `createMap` on the web and its "New map" dialog: the person owns the new map, which then opens. */
    private fun newMap(name: String, icon: String): Done {
        val userId = rest.userId() ?: throw NotDone("Signed out")
        val map = try {
            val made = JSONArray(rest.insertReturning("maps", newMapRow(name, icon, userId))).getJSONObject(0)
            rest.insert("map_members", JSONArray().put(JSONObject().put("map_id", made.getString("id")).put("user_id", userId).put("role", "owner")))
            made.getString("id")
        } catch (error: java.io.IOException) {
            throw NotDone("Could not create the map. Try again.")
        }
        maps.forget()
        val known = runCatching { maps.memberMaps().firstOrNull { it.id == map } }.getOrNull()
        return Done(known?.let { "${it.path}/map" } ?: "/", replace = true)
    }

    /** After a map is deleted another one opens, or the start when it was the last. */
    private fun mapDeleted(mapId: String): Done {
        maps.forget()
        val next = runCatching { maps.memberMaps().firstOrNull { it.id != mapId } }.getOrNull()
        return Done(next?.let { "${it.path}/map" } ?: "/", replace = true)
    }

    /** As the web's invitation page: on to the settings of the map the person has joined. */
    private fun acceptInvitation(token: String): Done {
        val mapId = words { scalar(rest.rpc("accept_map_invitation", JSONObject().put("p_token", token))) }
        maps.forget()
        val joined = mapId?.let { id -> runCatching { maps.memberMaps().firstOrNull { it.id == id } }.getOrNull() }
        return Done(joined?.let { "${it.path}/settings" } ?: "/", replace = true)
    }

    private fun declineInvitation(token: String): Done {
        words { rest.rpc("decline_map_invitation", JSONObject().put("p_token", token)) }
        return Done("/notifications", replace = true)
    }
}

private fun JSONObject.word(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }

/** A database function's answer that is one text, or null. */
internal fun scalar(answer: String): String? = (runCatching { JSONTokener(answer).nextValue() }.getOrNull() as? String)?.ifEmpty { null }

/** A new map as the web makes it (`createMap`): a street map without route lines, and no icon when it is the default one. */
internal fun newMapRow(name: String, icon: String, userId: String): JSONObject = JSONObject()
    .put("name", name.trim())
    .put("created_by_user_id", userId)
    .put("icon_emoji", icon.trim().takeIf { it.isNotEmpty() && it != DEFAULT_MAP_ICON } ?: JSONObject.NULL)
    .put("style", "street")
    .put("show_pin_route", false)

/** The map a screen shows something of, as the two first parts of its address; null for a screen that shows no map. */
fun mapIn(params: JSONObject): Pair<String, String>? {
    val address = listOf("path", "pins").firstNotNullOfOrNull { params.word(it) } ?: return null
    val parts = address.split('/').filter { it.isNotEmpty() }
    return if (parts.size < 2) null else parts[0] to parts[1]
}

/** A typed link as it is kept (`normalizeUrlInput` on the web): http or https, with a host that has a dot. */
fun normalLink(typed: String): String? {
    val trimmed = typed.trim().ifEmpty { return null }
    val candidate = if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(trimmed)) trimmed else "https://$trimmed"
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
    if (uri.host?.contains('.') != true) return null
    return if (uri.rawPath.isNullOrEmpty()) "$candidate/" else candidate
}

/** Why a profile was not saved (`profileSlugSaveErrorMessage` on the web). */
fun profileProblem(code: String?, words: String): String = when {
    "profile_slug_redirects" in words && "row-level security" in words -> "That profile URL is already taken. Try a different one."
    code == "23505" && "profiles_slug" in words -> "That profile URL is already taken. Try a different one."
    code == "23514" && "profiles_slug_format" in words -> "Use only lowercase letters, numbers, and hyphens in your profile URL."
    else -> words.ifEmpty { "Could not save profile." }
}

/** The zoom a shared link's place is named for, as on the web. */
private const val SHARED_LINK_ZOOM = 14.0

/**
 * Where a pin's photo is stored once the pin is in another map: the files lie under the map and
 * the pin. Null for a path that is not laid out like that, or that is there already.
 */
fun pathInMap(path: String, mapId: String, pinId: String): String? {
    val parts = path.trim().split("/").filter { it.isNotEmpty() }
    if (parts.size < 3) return null
    return "$mapId/$pinId/${parts.drop(2).joinToString("/")}".takeIf { it != path.trim() }
}

/** What kind of picture a stored file is, by its name. */
fun pictureType(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "png" -> "image/png"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "heic" -> "image/heic"
    "avif" -> "image/avif"
    else -> "image/jpeg"
}

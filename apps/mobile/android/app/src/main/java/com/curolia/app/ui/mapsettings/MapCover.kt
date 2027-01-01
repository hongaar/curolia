package com.curolia.app.ui.mapsettings

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.edit.PickedPhoto
import com.curolia.app.ui.edit.pictureExtension
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/** The longer side of a cover that had to be made smaller, as on the web (`map-cover.ts`). */
const val MAX_COVER_SIDE = 2048

/** @param photoId The pin photo the cover was made from, when it was one. */
data class MapCover(val url: String? = null, val photoId: String? = null)

/** A pin photo that can become the map's cover. */
data class CoverPhoto(val id: String, val path: String, val url: String? = null)

/** The first row of an answer to `maps?select=cover_url,cover_photo_id`. */
fun parseMapCover(json: String): MapCover {
    val row = JSONArray(json).optJSONObject(0) ?: return MapCover()
    fun text(name: String) = if (row.isNull(name)) null else row.optString(name).trim().ifEmpty { null }
    return MapCover(text("cover_url"), text("cover_photo_id"))
}

/** The photos that are kept by Curolia itself; photos that are only linked to cannot be a cover. */
fun parseCoverPhotos(json: String): List<CoverPhoto> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.mapNotNull { row ->
        val path = if (row.isNull("storage_path")) "" else row.optString("storage_path").trim()
        if (path.isEmpty()) null else CoverPhoto(row.getString("id"), path)
    }
}

/** Where a map's cover is kept, or null for a kind of picture that is not stored as it is. */
fun coverPath(mapId: String, type: String): String? = pictureExtension(type)?.let { "$mapId/cover.$it" }

/** The path in the `map-covers` storage behind a cover's address. */
fun coverStoredPath(url: String): String? =
    url.substringAfter("/object/public/map-covers/", "").substringBefore('?').ifEmpty { null }

/** The kind of picture a stored photo is, by the end of its name; empty when that says nothing. */
fun pictureTypeOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    else -> ""
}

/** Reads and changes a map's cover. Calls block. */
class MapCoverSource(private val rest: SupabaseRest) {
    fun cover(mapId: String): MapCover = parseMapCover(rest.get("maps?select=cover_url,cover_photo_id&id=eq.$mapId"))

    /** The photos of the map's pins, with addresses that show them. */
    fun photos(mapId: String): List<CoverPhoto> {
        val photos = parseCoverPhotos(rest.get("photos?select=id,storage_path&map_id=eq.$mapId&order=sort_order"))
        if (photos.isEmpty()) return photos
        val addresses = rest.signedPhotoUrls(photos.map { it.path })
        return photos.map { it.copy(url = addresses[it.path]) }
    }

    /** The photo itself, to make a cover of. */
    fun read(photo: CoverPhoto) =
        PickedPhoto(photo.path.substringAfterLast('/'), pictureTypeOf(photo.path), rest.storedPhoto(photo.path), null, null)

    /** Stores the picture in place of the cover before it. */
    fun set(mapId: String, picture: PickedPhoto, photoId: String?): MapCover {
        val path = coverPath(mapId, picture.type) ?: error("Not a picture that can be used")
        rest.uploadPublic("map-covers", path, picture.bytes, picture.type)
        // A new cover is stored in the place of the old one, so it needs a new address to be loaded.
        val cover = MapCover("${rest.publicUrl("map-covers", path)}?v=${System.currentTimeMillis()}", photoId)
        save(mapId, cover)
        return cover
    }

    fun remove(mapId: String, cover: MapCover) {
        // A file that stays behind is no reason to keep the cover; the daily cleanup takes it away.
        cover.url?.let(::coverStoredPath)?.let { runCatching { rest.removeStored("map-covers", it) } }
        save(mapId, MapCover())
    }

    private fun save(mapId: String, cover: MapCover) {
        val fields = JSONObject()
            .put("cover_url", cover.url ?: JSONObject.NULL)
            .put("cover_photo_id", cover.photoId ?: JSONObject.NULL)
            .put("updated_at", Instant.now().toString())
        rest.patch("maps?id=eq.$mapId", fields)
    }
}

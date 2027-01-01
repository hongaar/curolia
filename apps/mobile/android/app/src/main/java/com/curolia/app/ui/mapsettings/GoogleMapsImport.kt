package com.curolia.app.ui.mapsettings

import com.curolia.app.data.SupabaseRest
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

enum class GoogleListKind(val source: String, val hint: String) {
    Starred("starred", "Your starred favorites on Google Maps"),
    Collection("collection", "Saved list from Google Maps"),
    MyMap("mymap", "Custom map from Google My Maps"),
}

/** A list with places that was downloaded from Google. */
data class GoogleList(val kind: GoogleListKind, val name: String, val places: Int) {
    /** The name the plugin gives the list on a map (`import-list-options.ts`). */
    val id: String
        get() {
            val slug = name.trim().lowercase().replace(Regex("\\s+"), "-")
            return when (kind) {
                GoogleListKind.Starred -> "starred"
                GoogleListKind.Collection -> slug
                GoogleListKind.MyMap -> "mymap-$slug"
            }
        }
}

/** The download of someone's data from Google, which comes before an import. */
data class GoogleDownload(val stage: ImportStage, val phase: String? = null, val percent: Int = 0)

/** @param imported The ids of the lists that are on this map already. */
data class GoogleMapsStatus(
    val linked: Boolean,
    val downloaded: Boolean = false,
    val listCount: Int = 0,
    val downloadedAt: String? = null,
    /** Google lets this account be read only once. */
    val once: Boolean = false,
    val download: GoogleDownload? = null,
    val imported: Set<String> = emptySet(),
    val job: ImportJob? = null,
) {
    val importing get() = job?.stage == ImportStage.Running
    val downloading get() = download?.stage == ImportStage.Running
}

fun parseGoogleMapsStatus(json: String): GoogleMapsStatus {
    val status = JSONObject(json)
    val imported = status.optJSONArray("importedListIds") ?: JSONArray()
    return GoogleMapsStatus(
        linked = status.optBoolean("linked"),
        downloaded = status.optBoolean("hasExportCache"),
        listCount = status.optInt("listCount"),
        downloadedAt = text(status, "lastExportAt"),
        once = text(status, "accessType") == "ACCESS_TYPE_ONE_TIME",
        download = status.optJSONObject("listDiscoveryJob")?.let(::parseGoogleDownload),
        imported = (0 until imported.length()).map { imported.getString(it) }.toSet(),
        job = status.optJSONObject("importJob")?.let { parseImportJob(it, text(status, "lastSyncAt")) },
    )
}

private fun parseGoogleDownload(job: JSONObject): GoogleDownload {
    val stage = when (job.optString("status")) {
        "completed" -> ImportStage.Done
        "failed" -> ImportStage.Failed
        else -> ImportStage.Running
    }
    val places = job.optInt("coordUrlsTotal")
    // Looking up where the places are is the last 85% of the work (the function's `list-discovery-progress.ts`).
    val percent = if (job.optString("status") == "resolving_coords" && places > 0) {
        15 + 85 * job.optInt("coordUrlsDone") / places
    } else {
        job.optInt("progress")
    }
    return GoogleDownload(stage, text(job, "phase"), percent.coerceIn(0, 100))
}

/** The downloaded lists: starred places first, then saved lists, then My Maps. */
fun parseGoogleLists(json: String): List<GoogleList> {
    val answer = JSONObject(json)
    fun named(field: String, kind: GoogleListKind): List<GoogleList> {
        val rows = answer.optJSONArray(field) ?: JSONArray()
        return (0 until rows.length()).map { rows.getJSONObject(it) }.map { GoogleList(kind, it.getString("name"), it.optInt("itemCount")) }
    }
    return listOf(GoogleList(GoogleListKind.Starred, "Starred places", answer.optInt("starredCount"))) +
        named("collections", GoogleListKind.Collection) + named("mymaps", GoogleListKind.MyMap)
}

/** One line about where the import stands, by the web's `buildMapSettingsStatus`. */
fun googleMapsStatusLine(status: GoogleMapsStatus, zone: ZoneId = ZoneId.systemDefault()): String = when {
    !status.linked -> "Link Google Maps under Plugins in the account menu to import saved places."
    // Google's own words about what went wrong are not for people here.
    status.download?.stage == ImportStage.Failed -> "The download from Google failed. Try again in a few minutes."
    status.imported.isNotEmpty() -> "${count(status.imported.size, "list")} added to this map"
    status.downloaded -> listOfNotNull(
        "Google data ready",
        if (status.listCount > 0) count(status.listCount, "list") else null,
        momentText(status.downloadedAt, zone)?.let { "downloaded $it" },
    ).joinToString(" · ")
    else -> "Import starred places, saved lists, and My Maps from Google Maps."
}

/** Calls the plugin's Edge Function, as the web's `google-maps-saved-lists-edge.ts`. Calls block. */
class GoogleMapsSource(private val rest: SupabaseRest) {
    fun status(mapId: String): GoogleMapsStatus = parseGoogleMapsStatus(call("sync_status", JSONObject().put("mapId", mapId)))

    fun lists(): List<GoogleList> = parseGoogleLists(call("list_sources"))

    /** Starts the download, which goes on without the app; [status] tells how far it is. */
    fun startDownload() {
        call("start_download")
    }

    /** Starts an import, which goes on without the app as well. */
    fun startImport(mapId: String, lists: List<GoogleList>): ImportJob {
        val sources = JSONArray(
            lists.map { list ->
                JSONObject().put("type", list.kind.source).apply { if (list.kind != GoogleListKind.Starred) put("name", list.name) }
            },
        )
        val answer = JSONObject(call("import", JSONObject().put("mapId", mapId).put("sources", sources)))
        return parseImportJob(answer.getJSONObject("importJob"), lastAt = null)
    }

    private fun call(action: String, body: JSONObject = JSONObject()) =
        rest.callFunction("google-maps-saved-lists", body.put("action", action))
}

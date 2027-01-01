package com.curolia.app.ui.mapsettings

import com.curolia.app.data.SupabaseRest
import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.json.JSONArray
import org.json.JSONObject

/** A trip the person added with its share link. */
data class PolarstepsTrip(val id: String, val shareUrl: String, val title: String, val steps: Int, val photos: Int)

/** What an import came to. */
data class ImportSummary(
    val added: Int,
    val tagged: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val photos: Int = 0,
    val photosFailed: Int = 0,
)

enum class ImportStage { Running, Done, Failed }

/** An import that the Edge Function works on, or the last one it did. */
data class ImportJob(
    val id: String,
    val stage: ImportStage,
    val phase: String? = null,
    val processed: Int = 0,
    val total: Int = 0,
    val summary: ImportSummary? = null,
)

/** @param imported The ids of the trips that are on this map already. */
data class PolarstepsStatus(
    val trips: List<PolarstepsTrip> = emptyList(),
    val imported: Set<String> = emptySet(),
    val job: ImportJob? = null,
    val lastAt: String? = null,
    val last: ImportSummary? = null,
) {
    val running get() = job?.stage == ImportStage.Running
}

fun parsePolarstepsStatus(json: String): PolarstepsStatus {
    val status = JSONObject(json)
    val trips = status.optJSONArray("trips") ?: JSONArray()
    val imported = status.optJSONArray("importedTripIds") ?: JSONArray()
    val lastAt = text(status, "lastSyncAt")
    return PolarstepsStatus(
        trips = (0 until trips.length()).map { parsePolarstepsTrip(trips.getJSONObject(it)) },
        imported = (0 until imported.length()).map { imported.getString(it) }.toSet(),
        job = status.optJSONObject("importJob")?.let { parseImportJob(it, lastAt) },
        lastAt = lastAt,
        last = status.optJSONObject("lastSyncSummary")?.let(::parseImportSummary),
    )
}

fun parsePolarstepsTrip(trip: JSONObject) = PolarstepsTrip(
    id = trip.getString("tripId"),
    shareUrl = trip.getString("shareUrl"),
    title = trip.getString("title"),
    steps = trip.optInt("stepCount"),
    photos = trip.optInt("photoCount"),
)

fun parseImportJob(job: JSONObject, lastAt: String?): ImportJob {
    // A job that started before the last import finished was not marked as done any more.
    val overtaken = lastAt != null && moment(lastAt)?.let { end -> moment(job.optString("startedAt"))?.let { !end.isBefore(it) } } == true
    val stage = when (job.optString("status")) {
        "completed" -> ImportStage.Done
        "failed" -> ImportStage.Failed
        else -> if (overtaken) ImportStage.Done else ImportStage.Running
    }
    return ImportJob(
        id = job.getString("id"),
        stage = stage,
        phase = text(job, "phase"),
        processed = job.optInt("processed"),
        total = job.optInt("total"),
        summary = job.optJSONObject("summary")?.let(::parseImportSummary),
    )
}

fun parseImportSummary(summary: JSONObject) = ImportSummary(
    added = summary.optInt("added"),
    tagged = summary.optInt("tagged"),
    skipped = summary.optInt("skipped"),
    failed = summary.optInt("failed"),
    photos = summary.optInt("photosImported"),
    photosFailed = summary.optInt("photosFailed"),
)

internal fun text(of: JSONObject, name: String): String? = if (of.isNull(name)) null else of.getString(name).takeIf { it.isNotBlank() }

private fun moment(iso: String): Instant? = runCatching { Instant.parse(iso) }.getOrNull()

/** A moment as people here write it, or null when it is not one. */
internal fun momentText(iso: String?, zone: ZoneId): String? = iso?.let(::moment)?.atZone(zone)
    ?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))

/** "3 pins added, 1 skipped, 12 photos", as the web's `formatImportSummary`. */
fun summaryText(summary: ImportSummary): String = buildList {
    add("${count(summary.added, "pin")} added")
    if (summary.tagged > 0) add("${summary.tagged} tagged")
    add("${summary.skipped} skipped")
    if (summary.failed > 0) add("${summary.failed} failed")
    if (summary.photos > 0) add("${summary.photos} photos")
    if (summary.photosFailed > 0) add("${summary.photosFailed} photo errors")
}.joinToString(", ")

/** One line about where the import stands, by the web's `buildMapSettingsStatus`. */
fun polarstepsStatusLine(status: PolarstepsStatus, zone: ZoneId = ZoneId.systemDefault()): String {
    if (status.running) return status.job?.phase ?: "Import in progress…"
    if (status.last != null) {
        val at = momentText(status.lastAt, zone)
        return if (at == null) summaryText(status.last) else "Last import $at: ${summaryText(status.last)}"
    }
    if (status.imported.isNotEmpty()) return "${count(status.imported.size, "trip")} added to this map"
    if (status.trips.isNotEmpty()) return "${count(status.trips.size, "trip")} ready to import"
    return "Paste a Polarsteps share link to import steps and photos."
}

/** "Japan · 24 steps · 130 photos" */
fun tripLabel(trip: PolarstepsTrip): String =
    listOfNotNull(trip.title, count(trip.steps, "step"), if (trip.photos > 0) count(trip.photos, "photo") else null).joinToString(" · ")

internal fun count(number: Int, one: String) = if (number == 1) "1 $one" else "$number ${one}s"

/** Whether a text is the share link of a trip, by the rules of the plugin's `share-url.ts`. */
fun isPolarstepsLink(text: String): Boolean {
    val address = runCatching { URI(text.trim()) }.getOrNull() ?: return false
    val host = address.host?.lowercase()?.removePrefix("www.") ?: return false
    if (!host.endsWith("polarsteps.com")) return false
    val trip = address.path.orEmpty().split("/").filter { it.isNotEmpty() }.getOrNull(1) ?: return false
    val id = if (trip.indexOf('-') > 0) trip.substringBefore('-') else trip
    return id.isNotEmpty() && id.all { it in '0'..'9' }
}

/** Calls the plugin's Edge Function, as the web's `polarsteps-edge.ts`. Calls block. */
class PolarstepsSource(private val rest: SupabaseRest) {
    fun status(mapId: String): PolarstepsStatus = parsePolarstepsStatus(call("sync_status", JSONObject().put("mapId", mapId)))

    /** Reads the trip behind a share link and remembers it for the person. */
    fun addTrip(link: String): PolarstepsTrip =
        parsePolarstepsTrip(JSONObject(call("preview_trip", JSONObject().put("shareUrl", link.trim()))).getJSONObject("trip"))

    /** Starts an import, which goes on without the app; [status] tells how far it is. */
    fun startImport(mapId: String, trips: List<PolarstepsTrip>): ImportJob {
        val sources = JSONArray(trips.map { JSONObject().put("type", "share_url").put("shareUrl", it.shareUrl) })
        val answer = JSONObject(call("import", JSONObject().put("mapId", mapId).put("sources", sources)))
        return parseImportJob(answer.getJSONObject("importJob"), lastAt = null)
    }

    private fun call(action: String, body: JSONObject) = rest.callFunction("polarsteps", body.put("action", action))
}

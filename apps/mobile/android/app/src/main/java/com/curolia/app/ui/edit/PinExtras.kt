package com.curolia.app.ui.edit

import com.curolia.app.data.SupabaseRest
import com.curolia.app.ui.pin.PLACE_FACT_KEYS
import com.curolia.app.ui.pin.PinMusic
import com.curolia.app.ui.pin.PlaceFact
import com.curolia.app.ui.pin.TYPED_BY_HAND
import com.curolia.app.ui.pin.factsThatCount
import com.curolia.app.ui.pin.openingHoursLines
import com.curolia.app.ui.pin.parseMusic
import com.curolia.app.ui.pin.parsePlaceFacts
import com.curolia.app.ui.pin.websiteLabel
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/*
 * The parts of the pin form that come after its own fields on the web: the place's details, the
 * Spotify plugin's music and the photo imports of the Google Photos and Wikimedia Commons
 * plugins. Each piece names the web code whose rules and words it follows, so change them together.
 */

// ---- Place details (`apps/web/src/lib/pin-metadata-edit.ts`, `pin-metadata-editor.tsx`) ----

/** What is typed for one fact; [second] is the website's own label. */
data class FactDraft(val key: String, val first: String = "", val second: String = "", val isNew: Boolean = true, val touched: Boolean = false)

/** The facts with a fixed set of answers, with the words for each (`WHEELCHAIR_LEVEL_LABELS`, `DOG_POLICY_LABELS`). */
val FACT_LEVELS = mapOf(
    "wheelchair_access" to linkedMapOf(
        "yes" to "Wheelchair friendly",
        "designated" to "Designed for wheelchairs",
        "limited" to "Limited wheelchair access",
        "no" to "Not wheelchair accessible",
    ),
    "dog_policy" to linkedMapOf("yes" to "Dogs welcome", "leashed" to "Dogs on a leash", "no" to "No dogs"),
)

/** The facts that can be added, under the headings of the web's menu (`PIN_METADATA_EDITABLE_GROUPS`). */
val FACT_GROUPS = listOf(
    "Place" to listOf("place_type", "cuisine", "dietary_options"),
    "Accessibility" to listOf("wheelchair_access", "dog_policy"),
    "Contact" to listOf("opening_hours", "phone", "website", "email"),
)

/** What a field shows while nothing is typed (`FIELD_PLACEHOLDERS`). */
val FACT_EXAMPLES = mapOf(
    "place_type" to "Café, museum, viewpoint…",
    "cuisine" to "Italian, Thai…",
    "dietary_options" to "Vegan, Gluten-free (comma separated)",
    "opening_hours" to "Mo-Fr 09:00-17:00\nSa 10:00-14:00",
    "phone" to "+31 20 123 4567",
    "website" to "https://example.com",
    "email" to "hello@example.com",
)

/** An empty draft for a fact that is added (`emptyPinMetadataDraft`). */
fun newFactDraft(key: String): FactDraft = FactDraft(key, if (key in FACT_LEVELS) "yes" else "")

private fun JSONObject.str(name: String): String = opt(name) as? String ?: ""

/** A stored fact as it is typed (`pinMetadataDraftFromValue`). */
fun factDraft(key: String, value: JSONObject): FactDraft {
    val first = when (key) {
        "place_type", "cuisine" -> value.str("label")
        "dietary_options" -> value.optJSONArray("labels")?.let { labels -> (0 until labels.length()).joinToString(", ") { labels.optString(it) } }.orEmpty()
        "wheelchair_access", "dog_policy" -> value.str("level")
        "opening_hours" -> openingHoursLines(value.str("raw"))
        "phone" -> value.str("display").ifEmpty { value.str("tel") }
        "website" -> value.str("url")
        else -> value.str("email")
    }
    return FactDraft(key, first, if (key == "website") value.str("label") else "", isNew = false)
}

private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private val DOTTED_HOST = Regex("^[^.]+(\\.[^.]+)+$")

/** A site's address with `https://` put in front when it has none, or null when it is not one (`parseWebsiteUrl`). */
fun websiteAddress(typed: String): String? {
    val text = typed.trim()
    if (text.isEmpty() || text.any { it.isWhitespace() }) return null
    val full = when {
        Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(text) -> text
        text.startsWith("//") -> "https:$text"
        else -> "https://$text"
    }
    val uri = runCatching { URI(full) }.getOrNull() ?: return null
    if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
    val host = uri.host ?: return null
    return if (host == "localhost" || DOTTED_HOST.matches(host)) full else null
}

/** A phone number with only its digits and plus signs, or null when it has none (`normalizePhoneTel`). */
fun phoneNumber(typed: String): String? = typed.trim().replace(Regex("[^\\d+]"), "").takeIf { it.isNotEmpty() && it != "+" }

/** A draft as the value that is stored, or null when nothing or nothing valid is typed (`pinMetadataValueFromDraft`). */
fun factValue(draft: FactDraft): JSONObject? {
    val first = draft.first.trim()
    val second = draft.second.trim()
    return when (draft.key) {
        "place_type", "cuisine" -> first.takeIf { it.isNotEmpty() }?.let { JSONObject().put("label", it) }
        "dietary_options" -> first.split(",").map { it.trim() }.filter { it.isNotEmpty() }.takeIf { it.isNotEmpty() }?.let { JSONObject().put("labels", JSONArray(it)) }
        "wheelchair_access", "dog_policy" -> first.takeIf { it in FACT_LEVELS.getValue(draft.key) }?.let { JSONObject().put("level", it) }
        "opening_hours" -> first.split("\n", ";").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("; ").takeIf { it.isNotEmpty() }
            ?.let { JSONObject().put("raw", it).put("display", openingHoursLines(it)) }
        "phone" -> phoneNumber(first)?.let { JSONObject().put("tel", it).put("display", first) }
        "website" -> websiteAddress(first)?.let { url -> JSONObject().put("url", url).apply { if (second.isNotEmpty()) put("label", second) } }
        "email" -> first.takeIf { EMAIL.matches(it) }?.let { JSONObject().put("email", it) }
        else -> null
    }
}

/** What is wrong with what was typed, or null when it is empty or fine (`pinMetadataDraftError`). */
fun factProblem(draft: FactDraft): String? {
    if (draft.first.isBlank() || factValue(draft) != null) return null
    return when (draft.key) {
        "website" -> "Enter a valid URL, e.g. https://example.com"
        "email" -> "Enter a valid email address."
        "phone" -> "Enter a valid phone number."
        else -> null
    }
}

/** A stored fact in one line, or a few for opening hours (`pinMetadataValueSummary`). */
fun factSummary(key: String, value: JSONObject): String = when (key) {
    "place_type", "cuisine" -> value.str("label")
    "dietary_options" -> value.optJSONArray("labels")?.let { labels -> (0 until labels.length()).joinToString(" · ") { labels.optString(it) } }.orEmpty()
    "wheelchair_access", "dog_policy" -> FACT_LEVELS.getValue(key)[value.str("level")].orEmpty()
    "opening_hours" -> value.str("display")
    "phone" -> value.str("display").ifEmpty { value.str("tel") }
    "website" -> value.str("label").trim().ifEmpty { websiteLabel(value.str("url")) }
    else -> value.str("email")
}

/** The place's details on the form; [working] while one is saved or removed. */
data class FactsState(val facts: List<PlaceFact> = emptyList(), val working: Boolean = false, val problem: String? = null) {
    /** The one fact of each kind that counts, in the order they are listed. */
    val shown: List<PlaceFact> get() = factsThatCount(facts).let { best -> PLACE_FACT_KEYS.mapNotNull { best[it] } }
}

// ---- Spotify (`spotify-pin-music-editor.tsx`, `use-spotify-pin-music.ts`, `spotify-edge.ts`) ----

/** A track or playlist the search found; [scope] says where in the person's own library, when it is from there. */
data class MusicHit(
    val playlist: Boolean,
    val spotifyId: String,
    val title: String,
    val subtitle: String?,
    val openUrl: String,
    val imageUrl: String?,
    val scope: String? = null,
) {
    /** The line under the title (`libraryHitMeta`, `catalogHitMeta`). */
    val about: String
        get() {
            val kind = if (playlist) "Playlist" else "Track"
            val where = when (scope) {
                "playlist" -> "Your playlist · "
                "saved" -> "Saved track · "
                else -> ""
            }
            return where + kind + (subtitle?.takeIf { it.isNotEmpty() }?.let { " · $it" } ?: "")
        }
}

/** What a search found, in the web's two groups. [linkNeeded] when the person's library needs a linked account. */
data class MusicResults(val library: List<MusicHit>, val catalog: List<MusicHit>, val linkNeeded: Boolean = false)

/** The fewest letters a search needs, and how long the field waits after the last one (`constants.ts`). */
const val MUSIC_SEARCH_LETTERS = 2
const val MUSIC_SEARCH_WAIT_MILLIS = 300L

private fun JSONObject.textOrNull(name: String): String? = (opt(name) as? String)?.takeIf { it.isNotEmpty() }

private fun musicHits(rows: JSONArray?): List<MusicHit> = (0 until (rows?.length() ?: 0)).mapNotNull { index ->
    val row = rows!!.optJSONObject(index) ?: return@mapNotNull null
    val kind = row.textOrNull("kind")?.takeIf { it == "track" || it == "playlist" } ?: return@mapNotNull null
    MusicHit(
        kind == "playlist",
        row.textOrNull("spotifyId") ?: return@mapNotNull null,
        row.textOrNull("title") ?: return@mapNotNull null,
        row.textOrNull("subtitle"),
        row.textOrNull("openUrl") ?: return@mapNotNull null,
        row.textOrNull("imageUrl"),
        row.textOrNull("libraryScope"),
    )
}

/** The answer of the `spotify` Edge Function to a search, or null when it answered with an error. */
fun parseMusicResults(json: String): MusicResults? {
    val answer = JSONObject(json)
    if (answer.has("error")) return null
    return MusicResults(musicHits(answer.optJSONArray("library")), musicHits(answer.optJSONArray("catalog")), answer.optString("libraryUnavailable") == "spotify_link_required")
}

/** What is stored for a pin when a found track or playlist is chosen (`SpotifyPinPayload`). */
fun musicToStore(hit: MusicHit, now: Instant): JSONObject = JSONObject()
    .put("schemaVersion", 2)
    .put(
        "items",
        JSONArray().put(
            JSONObject()
                .put("kind", if (hit.playlist) "playlist" else "track")
                .put("spotifyId", hit.spotifyId)
                .put("title", hit.title)
                .put("subtitle", hit.subtitle ?: JSONObject.NULL)
                .put("openUrl", hit.openUrl)
                .put("imageUrl", hit.imageUrl ?: JSONObject.NULL)
                .put("addedAt", now.toString()),
        ),
    )

/** The pin's music on the form. [results] is what the last search found, and [searching] while one runs. */
data class MusicState(
    val chosen: PinMusic? = null,
    val results: MusicResults? = null,
    val searching: Boolean = false,
    val working: Boolean = false,
    val problem: String? = null,
)

// ---- Wikimedia Commons (`commons/src/pin-photo-import-slot.tsx`, `commons-edge.ts`) ----

/** A photo on Wikimedia Commons near the pin. [raw] is the Edge Function's own row, which it takes back to add the photo. */
data class CommonsPhoto(val id: String, val thumb: String, val title: String?, val distance: Double, val raw: String)

/** The answer of the `commons` Edge Function to `list_nearby`, or null when it answered with an error. */
fun parseCommonsPhotos(json: String): List<CommonsPhoto>? {
    val answer = JSONObject(json)
    if (answer.has("error")) return null
    val rows = answer.optJSONArray("candidates") ?: return emptyList()
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        CommonsPhoto(
            row.textOrNull("fileTitle") ?: return@mapNotNull null,
            row.textOrNull("thumbUrl") ?: return@mapNotNull null,
            row.textOrNull("title"),
            row.optDouble("distanceM", 0.0),
            row.toString(),
        )
    }
}

/** How far a photo was taken from the pin (`formatDistance`). */
fun commonsDistance(meters: Double): String =
    if (meters < 1000) "${Math.round(meters)} m" else String.format(Locale.US, "%.1f km", meters / 1000)

/** What the person is told after photos were added (the web's toasts, as one line). */
fun commonsResult(added: Int, already: Int): String = listOfNotNull(
    when (added) {
        0 -> null
        1 -> "Added 1 Commons photo."
        else -> "Added $added Commons photos."
    },
    when (already) {
        0 -> null
        1 -> "1 photo was already on this pin."
        else -> "$already photos were already on this pin."
    },
).joinToString(" ").ifEmpty { "No photos added." }

/** The panel with nearby photos: [found] is null while they are looked for. */
data class CommonsState(val found: List<CommonsPhoto>? = null, val problem: String? = null, val adding: Boolean = false)

// ---- Google Photos (`google-photos/src/pin-photo-import-slot.tsx`, `google-photos-edge.ts`) ----

/** The pin's days in the words Google Photos' search understands (`googlePhotosLibrarySearchPasteLine`). */
fun googlePhotosSearchLine(start: String?, end: String?, today: LocalDate = LocalDate.now(ZoneOffset.UTC)): String {
    val first = start?.trim()?.ifEmpty { null } ?: end?.trim()?.ifEmpty { null } ?: today.toString()
    val last = end?.trim()?.takeIf { it.isNotEmpty() && it >= first } ?: first
    val format = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US)
    fun words(day: String) = runCatching { format.format(LocalDate.parse(day)) }.getOrDefault(day)
    return if (words(first) == words(last)) words(first) else "${words(first)} - ${words(last)}"
}

/** Where Google's picker opens, so that it closes by itself when the person is done. */
fun googlePickerAddress(pickerUri: String): String = if (pickerUri.endsWith("/")) "${pickerUri}autoclose" else "$pickerUri/autoclose"

/** How long to wait before asking Google again whether photos were chosen (`parseDurationMs`). */
fun googlePollMillis(interval: String?): Long {
    val seconds = interval?.trim()?.let { Regex("^([\\d.]+)s$").find(it) }?.groupValues?.get(1)?.toDoubleOrNull() ?: return 2000
    return maxOf(500L, Math.round(seconds * 1000))
}

/** How many photos go to the Edge Function in one call (`IMPORT_BATCH_SIZE`). */
const val GOOGLE_IMPORT_BATCH = 3

/** The longest the form waits for the person to choose photos. */
const val GOOGLE_PICK_MILLIS = 15 * 60 * 1000L

/** How many photos an import added, found on the pin already, and could not read or store. */
data class GoogleImport(val imported: Int = 0, val already: Int = 0, val denied: Int = 0, val notStored: Int = 0) {
    operator fun plus(other: GoogleImport) = GoogleImport(imported + other.imported, already + other.already, denied + other.denied, notStored + other.notStored)

    /** What the person is told (`toastGooglePhotosImportResult`, as one line). */
    val words: String
        get() = listOfNotNull(
            when (imported) {
                0 -> null
                1 -> "Imported 1 photo."
                else -> "Imported $imported photos."
            },
            when (already) {
                0 -> null
                1 -> "That photo is already on this pin."
                else -> "$already photos are already on this pin."
            },
            when (denied) {
                0 -> null
                1 -> "Google denied download for 1 photo."
                else -> "Google denied download for $denied photos."
            },
            when (notStored) {
                0 -> null
                1 -> "1 photo could not be saved. Try the import again."
                else -> "$notStored photos could not be saved. Try the import again."
            },
        ).joinToString(" ").ifEmpty { "Nothing imported." }
}

/** The answer of the `google-photos` Edge Function to one `import` call. */
fun parseGoogleImport(json: String): GoogleImport {
    val answer = JSONObject(json)
    if (answer.has("error")) error("The import was refused")
    fun count(name: String) = answer.optJSONArray(name)?.length() ?: 0
    return GoogleImport(count("importedIds"), count("skippedAlreadyOnPin"), count("downloadFailed"), count("storageFailed"))
}

/** A session of Google's photo picker. */
data class GooglePicker(val sessionId: String, val address: String, val expires: Instant?)

/** What Google says about a picker session: whether photos were chosen, and how soon to ask again. */
data class GooglePickerNow(val chosen: Boolean, val expires: Instant?, val waitMillis: Long)

private fun instant(text: String?): Instant? = text?.let { runCatching { Instant.parse(it) }.getOrNull() }

/** The answer to `picker_session`, in either of the spellings Google uses (`normalizePickerSession`). */
fun parseGooglePickerNow(json: String): GooglePickerNow {
    val answer = JSONObject(json)
    val polling = answer.optJSONObject("pollingConfig") ?: answer.optJSONObject("polling_config")
    return GooglePickerNow(
        chosen = (answer.opt("mediaItemsSet") ?: answer.opt("media_items_set")) == true,
        expires = instant(answer.textOrNull("expireTime") ?: answer.textOrNull("expire_time")),
        waitMillis = googlePollMillis(polling?.textOrNull("pollInterval") ?: polling?.textOrNull("poll_interval")),
    )
}

/** The plugins' own ids. */
const val SPOTIFY = "spotify"
const val COMMONS = "commons"
const val GOOGLE_PHOTOS = "google_photos"

/** Reads and changes what the plugins keep for a pin, as the signed-in person. Calls block. */
class PinExtrasSource(private val rest: SupabaseRest) {
    fun facts(pinId: String): List<PlaceFact> =
        parsePlaceFacts(rest.get("pin_metadata?select=field_key,source_plugin_id,value,updated_at&pin_id=eq.$pinId&order=updated_at.desc"))

    /** Saves a fact as typed by hand; it takes the place of the one that was typed before. */
    fun saveFact(pinId: String, mapId: String, key: String, value: JSONObject) {
        val row = JSONObject().put("pin_id", pinId).put("map_id", mapId).put("field_key", key).put("source_plugin_id", TYPED_BY_HAND).put("value", value)
        rest.upsert("pin_metadata", "pin_id,field_key,source_plugin_id", row)
    }

    fun removeFact(pinId: String, key: String) {
        rest.delete("pin_metadata?pin_id=eq.$pinId&field_key=eq.$key&source_plugin_id=eq.$TYPED_BY_HAND")
    }

    private fun musicRows(pinId: String) = "plugin_entity_data?entity_type=eq.pin&entity_id=eq.$pinId&plugin_type_id=eq.$SPOTIFY"

    fun music(pinId: String): PinMusic? =
        parseMusic(JSONArray(rest.get(musicRows(pinId) + "&select=data")).optJSONObject(0)?.optJSONObject("data"))

    /** Asks the `spotify` Edge Function; null when it could not search. */
    fun searchMusic(query: String): MusicResults? =
        parseMusicResults(rest.callFunction(SPOTIFY, JSONObject().put("action", "search").put("query", query)))

    fun setMusic(pinId: String, mapId: String, hit: MusicHit) {
        val row = JSONObject().put("map_id", mapId).put("entity_type", "pin").put("entity_id", pinId).put("plugin_type_id", SPOTIFY)
            .put("data", musicToStore(hit, Instant.now()))
        rest.upsert("plugin_entity_data", "entity_type,entity_id,plugin_type_id", row)
    }

    fun clearMusic(pinId: String) {
        rest.delete(musicRows(pinId))
    }

    /** The photos on Wikimedia Commons near the pin; null when they could not be looked for. */
    fun commonsNearby(pinId: String): List<CommonsPhoto>? =
        parseCommonsPhotos(rest.callFunction(COMMONS, JSONObject().put("action", "list_nearby").put("pinId", pinId)))

    /** Adds photos from Commons to the pin and says what came of it; the files stay on Commons. */
    fun commonsAttach(pinId: String, photos: List<CommonsPhoto>): String {
        val body = JSONObject().put("action", "attach").put("pinId", pinId).put("candidates", JSONArray(photos.map { JSONObject(it.raw) }))
        val answer = JSONObject(rest.callFunction(COMMONS, body))
        if (answer.has("error")) error("The photos were refused")
        return commonsResult(answer.optJSONArray("attachedIds")?.length() ?: 0, answer.optJSONArray("skippedAlreadyOnPin")?.length() ?: 0)
    }

    private fun google(body: JSONObject): String = rest.callFunction("google-photos", body)

    /** Starts a session of Google's photo picker for the pin. */
    fun googlePicker(pinId: String): GooglePicker {
        val answer = JSONObject(google(JSONObject().put("action", "picker_create").put("pinId", pinId)))
        val session = answer.textOrNull("sessionId")
        val uri = answer.textOrNull("pickerUri")
        if (answer.has("error") || session == null || uri == null) error("The picker could not be opened")
        return GooglePicker(session, googlePickerAddress(uri), instant(answer.textOrNull("expireTime")))
    }

    fun googlePickerNow(sessionId: String): GooglePickerNow =
        parseGooglePickerNow(google(JSONObject().put("action", "picker_session").put("sessionId", sessionId)))

    /**
     * The ids of the photos that were chosen. Google's list is sometimes empty for a moment
     * after the picker closes, so it is asked a few times (`googlePhotosPickerList`).
     */
    fun googleChosen(sessionId: String, pause: (Long) -> Unit = { Thread.sleep(it) }): List<String> {
        var last: List<String>? = null
        var failure: Exception? = null
        for (wait in listOf(0L, 450L, 900L, 1350L)) {
            if (wait > 0) pause(wait)
            try {
                val answer = JSONObject(google(JSONObject().put("action", "picker_list").put("sessionId", sessionId)))
                if (answer.has("error")) error("The chosen photos could not be read")
                val rows = answer.optJSONArray("suggestions")
                last = (0 until (rows?.length() ?: 0)).mapNotNull { rows!!.optJSONObject(it)?.textOrNull("externalId") }
                failure = null
                if (last.isNotEmpty()) return last
            } catch (error: Exception) {
                failure = error
            }
        }
        if (failure != null && last == null) throw failure
        return last.orEmpty()
    }

    /** Has a few of the chosen photos copied to the pin; [last] ends the picker's session. */
    fun googleImport(pinId: String, ids: List<String>, sessionId: String, last: Boolean): GoogleImport = parseGoogleImport(
        google(
            JSONObject().put("action", "import").put("pinId", pinId).put("mediaItemIds", JSONArray(ids))
                .put("pickerSessionId", sessionId).put("finalizePickerSession", last),
        ),
    )
}

/** Another map of the person, which the pin can move to. */
data class MapChoice(val id: String, val name: String, val icon: String?)

/** The other maps as the app's router passes them: a list of `{id, name, icon}`. */
fun parseMapChoices(json: String?): List<MapChoice> {
    val rows = JSONArray(json ?: "[]")
    return (0 until rows.length()).map(rows::getJSONObject).map { MapChoice(it.getString("id"), it.getString("name"), it.textOrNull("icon")) }
}

/** The ids of the plugins the person has on, as the app's router passes them. */
fun parsePluginIds(json: String?): Set<String> {
    val ids = JSONArray(json ?: "[]")
    return (0 until ids.length()).map(ids::getString).toSet()
}

/** The plugins' names by their ids, as the app's router passes them. */
fun parsePluginNames(json: String?): Map<String, String> {
    val names = JSONObject(json ?: "{}")
    return names.keys().asSequence().associateWith { names.getString(it) }
}

/**
 * What the form shows beyond the pin's own fields. [plugins] are the ones the person has on and
 * [pluginNames] every plugin's name, for a fact a plugin found. [importing] says what the Google
 * Photos import is doing, [photoNotice] what an import came to, and [movingToMap] is true while
 * the pin goes to another map.
 */
data class PinExtras(
    val maps: List<MapChoice> = emptyList(),
    val plugins: Set<String> = emptySet(),
    val pluginNames: Map<String, String> = emptyMap(),
    val facts: FactsState = FactsState(),
    val music: MusicState = MusicState(),
    val commons: CommonsState? = null,
    val importing: String? = null,
    val photoNotice: String? = null,
    val movingToMap: Boolean = false,
)

/** What the person can do with those parts; each is done at once, not when the form is saved. */
class ExtraActions(
    val onSaveFact: (key: String, value: JSONObject) -> Unit = { _, _ -> },
    val onRemoveFact: (key: String) -> Unit = {},
    /** Searches Spotify; fewer letters than a search needs clear what was found. */
    val onSearchMusic: (query: String) -> Unit = {},
    val onChooseMusic: (MusicHit) -> Unit = {},
    val onClearMusic: () -> Unit = {},
    /** Opens the panel with nearby photos and looks for them, or closes it. */
    val onCommons: (open: Boolean) -> Unit = {},
    val onAddCommons: (List<CommonsPhoto>) -> Unit = {},
    val onGooglePhotos: () -> Unit = {},
    val onStopGooglePhotos: () -> Unit = {},
    val onMoveToMap: (MapChoice) -> Unit = {},
)

/** What is open or typed when the form is first drawn, for its pictures. */
data class FormStart(
    val addingDetail: Boolean = false,
    val factDraft: FactDraft? = null,
    val musicQuery: String = "",
    val commonsChosen: Set<String> = emptySet(),
    val choosingMap: Boolean = false,
    val moveTo: MapChoice? = null,
)

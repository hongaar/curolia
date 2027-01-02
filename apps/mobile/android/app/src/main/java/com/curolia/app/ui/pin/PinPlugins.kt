package com.curolia.app.ui.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/** The plugins whose stored data the pin's details show as a section of their own. */
internal val SECTION_PLUGINS = listOf("wikidata", "route", "spotify")

/**
 * The Wikipedia article the Wikidata plugin stored for a pin (`WikidataPinPayload` in the
 * plugin's `wikidata-pin-data.ts`).
 */
data class PinArticle(
    val title: String,
    val extract: String,
    val url: String,
    val thumbnail: String? = null,
    /** The article's language in capitals, for articles that are not in English. */
    val language: String? = null,
) {
    /** Drawn like a link's picture, which is not one of the pin's photos. */
    val picture: PinPhoto? get() = thumbnail?.let { PinPhoto(LINK_PICTURE + "article", it) }
}

/** The route the Route plugin stored for a pin (`RoutePinData` in its `pin-detail-section.tsx`). */
data class PinRoute(val summary: String)

/** What the plugins stored for a pin, by the plugin's name. */
fun storedPluginData(json: String): Map<String, JSONObject> {
    val rows = runCatching { JSONArray(json) }.getOrNull() ?: return emptyMap()
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val data = row.optJSONObject("data") ?: return@mapNotNull null
        row.optString("plugin_type_id").takeIf { it.isNotEmpty() }?.let { it to data }
    }.toMap()
}

private fun JSONObject.words(name: String): String? = (opt(name) as? String)

private fun JSONObject.number(name: String): Double? = (opt(name) as? Number)?.toDouble()

/**
 * The article in what the Wikidata plugin stored, by the rules of `parseWikidataPinPayload`:
 * a pin where the suggestion was declined has none.
 */
fun parseArticle(data: JSONObject?): PinArticle? {
    if (data == null) return null
    val version = data.optInt("schemaVersion")
    if (version != 1 && version != 2) return null
    if (data.number("lat") == null || data.number("lng") == null || data.words("fetchedAt") == null) return null
    if (data.words("wikidataId") == null) return null
    val article = data.words("wikipediaTitle") ?: return null
    val url = data.words("wikipediaUrl") ?: return null
    val label = data.words("label") ?: return null
    val extract = data.words("extract") ?: return null
    if (data.number("distanceM") == null) return null
    if (!data.isNull("thumbnailUrl") && data.words("thumbnailUrl") == null) return null
    if (!data.isNull("placeType") && data.words("placeType") == null) return null
    val language = (if (version == 2) data.words("wikipediaLang") else null) ?: "en"
    return PinArticle(
        // A label that is only the entry's number says nothing (`wikidataDisplayLabel`).
        title = if (Regex("^Q\\d+$", RegexOption.IGNORE_CASE).matches(label.trim())) article else label,
        extract = extract,
        url = url,
        thumbnail = data.words("thumbnailUrl"),
        language = language.trim().takeIf { it.lowercase() != "en" }?.uppercase(),
    )
}

/** The route in what the Route plugin stored, written as the web writes it. */
fun parseRoute(data: JSONObject?): PinRoute? {
    if (data == null) return null
    if ((data.optJSONArray("coordinates")?.length() ?: 0) == 0) return null
    val distance = data.number("distanceMeters") ?: return null
    val parts = mutableListOf<String>()
    data.words("profile")?.let { parts += it }
    parts += String.format(Locale.US, "%.1f km", distance / 1000)
    data.number("ascentMeters")?.let { parts += "${it.roundToInt()} m ascent" }
    return PinRoute(parts.joinToString(" · "))
}

/**
 * The track or playlist the Spotify plugin stored for a pin (`SpotifyPinItem` in the plugin's
 * `spotify-pin-data.ts`). A pin has one at most.
 */
data class PinMusic(
    val title: String,
    val subtitle: String?,
    val url: String,
    val playlist: Boolean = false,
    val cover: String? = null,
) {
    /** Drawn like a link's picture, which is not one of the pin's photos. */
    val picture: PinPhoto? get() = cover?.let { PinPhoto(LINK_PICTURE + "music", it) }
}

/** The music in what the Spotify plugin stored, by the rules of `parseSpotifyPinPayload`. */
fun parseMusic(data: JSONObject?): PinMusic? {
    if (data == null || data.optInt("schemaVersion") != 2) return null
    val items = data.optJSONArray("items") ?: return null
    return (0 until items.length()).firstNotNullOfOrNull { index ->
        val item = items.optJSONObject(index) ?: return@firstNotNullOfOrNull null
        val kind = item.words("kind")?.takeIf { it == "track" || it == "playlist" } ?: return@firstNotNullOfOrNull null
        if (item.words("spotifyId").isNullOrEmpty() || item.words("addedAt") == null) return@firstNotNullOfOrNull null
        val title = item.words("title")?.takeIf { it.isNotEmpty() } ?: return@firstNotNullOfOrNull null
        val url = item.words("openUrl")?.takeIf { it.isNotEmpty() } ?: return@firstNotNullOfOrNull null
        if (!item.isNull("subtitle") && item.words("subtitle") == null) return@firstNotNullOfOrNull null
        if (!item.isNull("imageUrl") && item.words("imageUrl") == null) return@firstNotNullOfOrNull null
        PinMusic(title, item.words("subtitle")?.takeIf { it.isNotBlank() }, url, kind == "playlist", item.words("imageUrl"))
    }
}

/**
 * What is known about the place a pin is linked to, as the web's `PinLinkedPlaceSection` shows it:
 * what kind of place it is, how many people saved it and the first lines of its Wikipedia article.
 */
data class LinkedPlace(val type: String?, val savedBy: Int, val extract: String?) {
    /** The facts as name and value, in the web's order and words. */
    val facts: List<Pair<String, String>>
        get() = listOfNotNull(
            type?.let { "Type" to it },
            if (savedBy > 0) "Saved by" to "$savedBy traveler${if (savedBy == 1) "" else "s"}" else null,
        )

    val isEmpty: Boolean get() = facts.isEmpty() && extract == null
}

/** The place in the answer of the `places` Edge Function to `get_place`; none when it has nothing to show. */
fun parseLinkedPlace(json: String): LinkedPlace? {
    val place = JSONObject(json).optJSONObject("place") ?: return null
    val extract = place.optJSONObject("metadata")?.optJSONObject("wikipedia_extract")?.words("value")
    return LinkedPlace(
        type = place.words("subtitle")?.trim()?.ifEmpty { null },
        savedBy = place.number("pinCount")?.toInt() ?: 0,
        extract = extract?.trim()?.ifEmpty { null },
    ).takeUnless { it.isEmpty }
}

/** A card with a small heading, as the web's plugin sections have. */
@Composable
private fun SectionCard(heading: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(heading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

/** The pin's Wikipedia article: picture, name, the first lines and the way to the whole article. */
@Composable
internal fun ArticleCard(article: PinArticle, onLink: (String) -> Unit, photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit) {
    SectionCard(if (article.language != null) "Wikipedia · ${article.language}" else "Wikipedia") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            article.picture?.let { picture ->
                photo(
                    picture,
                    Modifier.size(ARTICLE_PICTURE_SIZE).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    false,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(article.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    article.extract,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            "Read more on Wikipedia",
            Modifier.clickable(role = Role.Button) { onLink(article.url) }.padding(vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * The pin's track or playlist: its cover, name and artists, and the way to Spotify. The web
 * shows Spotify's own player in a frame; a native screen has no web page to put one in.
 */
@Composable
internal fun MusicCard(music: PinMusic, onLink: (String) -> Unit, photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit) {
    SectionCard(if (music.playlist) "Playlist on Spotify" else "Track on Spotify") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            music.picture?.let { picture ->
                photo(
                    picture,
                    Modifier.size(MUSIC_COVER_SIZE).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    false,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    music.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (music.subtitle != null) {
                    Text(
                        music.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            "Open in Spotify",
            Modifier.clickable(role = Role.Button) { onLink(music.url) }.padding(vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The side of a track's or playlist's cover. */
private val MUSIC_COVER_SIZE = 56.dp

/** The place the pin is linked to: its facts in one card and its Wikipedia lines in another, as on the web. */
@Composable
internal fun LinkedPlaceCards(place: LinkedPlace) {
    if (place.facts.isNotEmpty()) {
        SectionCard("From this place") {
            for ((name, value) in place.facts) {
                Row(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
    if (place.extract != null) {
        SectionCard("Wikipedia") {
            Text(place.extract, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** The pin's saved route in one line. */
@Composable
internal fun RouteCard(route: PinRoute) {
    SectionCard("Saved route", Modifier.semantics(mergeDescendants = true) { contentDescription = "Saved route, ${route.summary}" }) {
        Text(route.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The side of an article's picture, as on the web. */
private val ARTICLE_PICTURE_SIZE = 72.dp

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.curolia.app.ui.map.ClockIcon
import com.curolia.app.ui.map.GlobeIcon
import com.curolia.app.ui.map.LeafIcon
import com.curolia.app.ui.map.MailIcon
import com.curolia.app.ui.map.PhoneIcon
import java.net.URI
import java.time.OffsetDateTime
import org.json.JSONArray
import org.json.JSONObject

/*
 * What is known about the place a pin stands for: its kind, opening hours, phone number, website.
 * The rules and words are those of `packages/plugin-contract/src/pin-metadata.ts`,
 * `pin-metadata-subtitle.ts`, `map-pin-metadata-display.ts` and the web's
 * `PinPlaceMetadataList`, so change them together.
 */

/** Who wrote a fact when it was typed on the pin form and not found by a plugin (`PIN_METADATA_MANUAL_SOURCE_ID`). */
const val TYPED_BY_HAND = "manual"

/** One stored fact about a pin's place, a row of `pin_metadata` whose value is well-formed. */
data class PlaceFact(
    /** What the fact is about, such as `opening_hours`. */
    val key: String,
    val value: JSONObject,
    /** The plugin that found it, or [TYPED_BY_HAND]. */
    val source: String,
    /** When it was last changed, as the database gives it. */
    val updated: String = "",
)

/** The facts a person can add, change and remove on the pin form, in the order they are shown (`PIN_METADATA_EDITABLE_FIELD_KEYS`). */
val PLACE_FACT_KEYS = listOf("place_type", "cuisine", "dietary_options", "wheelchair_access", "dog_policy", "opening_hours", "phone", "website", "email")

/** The facts that are one muted line under the pin's day, not rows of the box (`PIN_METADATA_SUBTITLE_FIELD_KEYS`). */
private val LINE_KEYS = setOf("place_type", "cuisine", "wheelchair_access", "dog_policy")

/** Every kind of fact a plugin may store; the ones that are not in [PLACE_FACT_KEYS] are never shown. */
private val KNOWN_KEYS = PLACE_FACT_KEYS + listOf("place_name", "brand", "operator", "place_categories")

/** The name of a kind of fact (`pinMetadataFieldLabel`). */
val PLACE_FACT_NAMES = mapOf(
    "place_type" to "Type",
    "cuisine" to "Cuisine",
    "dietary_options" to "Dietary",
    "wheelchair_access" to "Accessibility",
    "dog_policy" to "Dogs",
    "opening_hours" to "Hours",
    "phone" to "Phone",
    "website" to "Website",
    "email" to "Email",
)

private val WHEELCHAIR_LEVELS = setOf("yes", "designated", "limited", "no")
private val DOG_LEVELS = setOf("yes", "leashed", "no")

private fun JSONObject.word(name: String): String? = (opt(name) as? String)?.trim()?.ifEmpty { null }

/** Opening hours as lines, one for each part between semicolons (`formatOpeningHoursDisplay`). */
fun openingHoursLines(raw: String): String = raw.split(";").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

/** A fact's value as it is kept, or null when it is not well-formed (`parsePinMetadataValue`). */
fun placeFactValue(key: String, raw: JSONObject?): JSONObject? {
    raw ?: return null
    return when (key) {
        "place_name", "place_type", "cuisine", "brand", "operator" -> raw.word("label")?.let { JSONObject().put("label", it) }
        "phone" -> raw.word("tel")?.let { tel -> JSONObject().put("tel", tel).apply { raw.word("display")?.let { put("display", it) } } }
        "website" -> raw.word("url")?.let { url -> JSONObject().put("url", url).apply { raw.word("label")?.let { put("label", it) } } }
        "email" -> raw.word("email")?.let { email -> JSONObject().put("email", email).apply { raw.word("label")?.let { put("label", it) } } }
        "opening_hours" -> raw.word("raw")?.let { hours -> JSONObject().put("raw", hours).put("display", raw.word("display") ?: openingHoursLines(hours)) }
        "wheelchair_access" -> raw.word("level")?.takeIf { it in WHEELCHAIR_LEVELS }?.let { JSONObject().put("level", it) }
        "dog_policy" -> raw.word("level")?.takeIf { it in DOG_LEVELS }?.let { JSONObject().put("level", it) }
        "dietary_options" -> {
            val labels = raw.optJSONArray("labels") ?: return null
            val kept = (0 until labels.length()).mapNotNull { (labels.opt(it) as? String)?.trim()?.ifEmpty { null } }
            if (kept.isEmpty()) null else JSONObject().put("labels", JSONArray(kept))
        }
        "place_categories" -> raw.takeIf { it.opt("food") is Boolean && it.opt("outdoor") is Boolean }
        else -> null
    }
}

/** The rows of `pin_metadata` for a pin that are well-formed (`parsePinMetadataRow`). */
fun parsePlaceFacts(json: String): List<PlaceFact> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.mapNotNull { row ->
        val key = row.optString("field_key").takeIf { it in KNOWN_KEYS } ?: return@mapNotNull null
        val value = placeFactValue(key, row.optJSONObject("value")) ?: return@mapNotNull null
        PlaceFact(key, value, row.optString("source_plugin_id"), row.optString("updated_at"))
    }
}

private fun millis(time: String): Long = runCatching { OffsetDateTime.parse(time).toInstant().toEpochMilli() }.getOrDefault(Long.MIN_VALUE)

/**
 * The one fact of each kind that counts: what a plugin found wins over what was typed, and
 * otherwise the newest (`isPreferredPinMetadataRow`).
 */
fun factsThatCount(facts: List<PlaceFact>): Map<String, PlaceFact> {
    val best = LinkedHashMap<String, PlaceFact>()
    for (fact in facts) {
        val before = best[fact.key]
        val wins = when {
            before == null -> true
            (fact.source == TYPED_BY_HAND) != (before.source == TYPED_BY_HAND) -> before.source == TYPED_BY_HAND
            else -> millis(fact.updated) > millis(before.updated)
        }
        if (wins) best[fact.key] = fact
    }
    return best
}

/** A part of the muted line about a pin's place: words, with a check or a cross after them where [mark] says so. */
data class PlaceWord(val text: String, val mark: Boolean? = null)

/** One row of the box with a place's details. */
data class PlaceRow(
    val key: String,
    val text: String,
    /** Where a tap leads: a phone number to dial, a site, an address to write to. */
    val link: String? = null,
)

/** What the pin's page shows about the pin's place. */
data class PlaceDetails(
    /** The muted line under the pin's day: "Café · Italian · Wheelchair friendly ✓". */
    val line: List<PlaceWord> = emptyList(),
    val rows: List<PlaceRow> = emptyList(),
    /** The names of the plugins the rows come from. */
    val sources: List<String> = emptyList(),
) {
    /** The line read out, with its marks in words. */
    val lineSpoken: String get() = line.joinToString(", ") { it.text }
}

/** A site's address in short: its host without "www." and two parts of its path at most (`formatPinMetadataWebsiteLabel`). */
fun websiteLabel(url: String, mostParts: Int = 2): String {
    val uri = runCatching { URI(url) }.getOrNull()
    val host = uri?.host?.replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "")
    if (uri == null || host == null) {
        return url.trim().replace(Regex("^https?://", RegexOption.IGNORE_CASE), "").replace(Regex("^www\\.", RegexOption.IGNORE_CASE), "").replace(Regex("/+$"), "")
    }
    val parts = (uri.rawPath ?: "").split("/").filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> host
        parts.size <= mostParts -> "$host/${parts.joinToString("/")}"
        else -> "$host/${parts.take(mostParts).joinToString("/")}/…"
    }
}

/** The plugins that find facts, by the name the web shows for them. */
private val SOURCE_NAMES = mapOf("poi" to "Points of interest")

private fun level(fact: PlaceFact?): String? = fact?.value?.optString("level")

/** The line and the box for a pin's stored facts, or null when there is nothing to show. */
fun placeDetails(facts: List<PlaceFact>): PlaceDetails? {
    val best = factsThatCount(facts)
    val line = buildList {
        best["place_type"]?.let { add(PlaceWord(it.value.getString("label"))) }
        best["cuisine"]?.value?.getString("label")?.let { label -> if (none { it.text == label }) add(PlaceWord(label)) }
        when (level(best["wheelchair_access"])) {
            "yes", "designated" -> add(PlaceWord("Wheelchair friendly", true))
            "limited" -> add(PlaceWord("Limited wheelchair access"))
            "no" -> add(PlaceWord("Wheelchair inaccessible", false))
        }
        when (level(best["dog_policy"])) {
            "yes", "leashed" -> add(PlaceWord("Dogs welcome", true))
            "no" -> add(PlaceWord("Dogs unwelcome", false))
        }
    }
    val shown = PLACE_FACT_KEYS.filter { it !in LINE_KEYS }.mapNotNull { best[it] }
    val rows = shown.map { fact ->
        val value = fact.value
        when (fact.key) {
            "dietary_options" -> PlaceRow(fact.key, value.getJSONArray("labels").let { labels -> (0 until labels.length()).joinToString(" · ") { labels.getString(it) } })
            "opening_hours" -> PlaceRow(fact.key, value.getString("display"))
            "phone" -> PlaceRow(fact.key, value.word("display") ?: value.getString("tel"), "tel:${value.getString("tel")}")
            "website" -> PlaceRow(fact.key, value.word("label") ?: websiteLabel(value.getString("url")), value.getString("url"))
            else -> PlaceRow(fact.key, value.word("label") ?: value.getString("email"), "mailto:${value.getString("email")}")
        }
    }
    if (line.isEmpty() && rows.isEmpty()) return null
    return PlaceDetails(line, rows, shown.mapNotNull { SOURCE_NAMES[it.source] }.distinct())
}

private const val CHECK = "check"
private const val CROSS = "cross"

/** The muted line about the pin's place, with a check or a cross where the web has one (`PinMetadataSubtitleContent`). */
@Composable
internal fun PlaceLine(words: List<PlaceWord>) {
    val text = buildAnnotatedString {
        for ((index, word) in words.withIndex()) {
            if (index > 0) append(" · ")
            append(word.text)
            if (word.mark != null) {
                // Kept on the line of its words.
                append("\u00A0")
                appendInlineContent(if (word.mark) CHECK else CROSS, if (word.mark) "yes" else "no")
            }
        }
    }
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    fun mark(icon: ImageVector) = InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
        Icon(icon, contentDescription = null, tint = color)
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        inlineContent = mapOf(CHECK to mark(Icons.Filled.Check), CROSS to mark(Icons.Filled.Close)),
    )
}

private val ROW_ICONS = mapOf(
    "dietary_options" to LeafIcon,
    "opening_hours" to ClockIcon,
    "phone" to PhoneIcon,
    "website" to GlobeIcon,
    "email" to MailIcon,
)

/** The box with a place's details: a name with its small picture on the left, the value on the right (`PinPlaceMetadataRoot`). */
@Composable
internal fun PlaceBox(details: PlaceDetails, onLink: (String) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (row in details.rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.width(104.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ROW_ICONS[row.key]?.let {
                        Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        PLACE_FACT_NAMES.getValue(row.key),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    row.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textDecoration = if (row.link != null) TextDecoration.Underline else null,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (row.link != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open") { onLink(row.link) } else Modifier),
                )
            }
        }
        if (details.sources.isNotEmpty()) {
            Text(
                "via ${details.sources.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

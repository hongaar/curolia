package com.curolia.app.ui.about

import android.content.res.AssetManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.pin.MarkdownText
import org.json.JSONArray

/** Software the app is built with. */
data class Software(val name: String, val license: String, val address: String?, val version: String?)

/** What the Android app itself is built with, from the list Gradle writes (`licenses.gradle`). */
fun androidSoftware(assets: AssetManager): List<Software> = parsePackages(assets.open("licenses.json").bufferedReader().use { it.readText() })

/** A list of packages: the Android app's own, or the web app's (`licenses.gen.ts`). */
fun parsePackages(json: String): List<Software> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map {
        Software(
            name = it.getString("name"),
            license = it.getString("licenses"),
            address = it.optString("repository").ifEmpty { null },
            version = it.optString("version").ifEmpty { null },
        )
    }
}

private const val INTRO =
    "Curolia is built with open source software. Below are the sources of the map data, and the packages and fonts in the app with their licenses."

private const val TEXTS =
    "A few of Google's libraries are not open source; they come under the Android SDK License. " +
        "The [full license texts](https://curolia.com/licenses.txt) are in one file."

/** As on the web's page (`OpenSourceLicensesSummaryContent`). */
private const val MAP_TILES =
    "Interactive maps use vector tiles and styles from [OpenFreeMap](https://openfreemap.org) (including Positron, Dark, and Liberty " +
        "styles). Maps set to satellite view use imagery from [Esri](https://www.esri.com/en-us/legal/terms/full-master-agreement); " +
        "optional place labels use OpenFreeMap vector tiles. Optional hillshades may use elevation data from " +
        "[Mapterhorn](https://mapterhorn.com/attribution). Underlying geographic data includes contributions from " +
        "[OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, available under the " +
        "[Open Database License (ODbL)](https://opendatacommons.org/licenses/odbl/)."

private const val RELATED =
    "See also [Open source at Curolia](/open-source), [Privacy Policy](/privacy), [Terms and Conditions](/terms), and [Contact](/contact)."

/** Android's version of the web's open source licenses page. */
@Composable
fun LicensesScreen(
    /** What the Android app itself is built with. */
    software: List<Software>,
    /** The web app's packages; empty until the web app has passed them. */
    packages: List<Software>,
    onBack: () -> Unit,
    onLink: (String) -> Unit,
    showPackagesAtStart: Boolean = false,
) {
    var showSoftware by rememberSaveable { mutableStateOf(showPackagesAtStart) }
    var showPackages by rememberSaveable { mutableStateOf(showPackagesAtStart) }
    Page("Open source licenses", onBack) {
        item { MarkdownText(INTRO, onLink) }
        item { Section("Map tiles and data") { MarkdownText(MAP_TILES, onLink) } }
        softwareList("The Android app", software, showSoftware, { showSoftware = !showSoftware }, onLink)
        softwareList("Shared with the website", packages, showPackages, { showPackages = !showPackages }, onLink)
        item { MarkdownText(TEXTS, onLink) }
        item { Section("Related") { MarkdownText(RELATED, onLink) } }
    }
}

/** A heading with a list below it that opens and closes. */
private fun LazyListScope.softwareList(title: String, list: List<Software>, open: Boolean, onToggle: () -> Unit, onLink: (String) -> Unit) {
    if (list.isEmpty()) return
    item {
        Section(title) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (open) "Hide the list" else "View all ${list.size} packages",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
    if (open) items(list, key = { "$title ${it.name}@${it.version}" }) { SoftwareRow(it, onLink) }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        content()
    }
}

@Composable
private fun SoftwareRow(software: Software, onLink: (String) -> Unit) {
    val address = software.address
    Column(if (address == null) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().clickable(onClickLabel = "Open its page") { onLink(address) }) {
        Text(software.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        Text(
            listOfNotNull(software.version, software.license).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

package com.curolia.app.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
data class Software(val name: String, val license: String, val address: String?, val version: String? = null)

/** What only the Android app is built with; add a library here when `build.gradle` gets one. */
internal val androidSoftware = listOf(
    Software("AndroidX and Jetpack Compose", "Apache-2.0", "https://github.com/androidx/androidx"),
    Software("Capacitor", "MIT", "https://github.com/ionic-team/capacitor"),
    Software("Coil", "Apache-2.0", "https://github.com/coil-kt/coil"),
    Software("Faculty Glyphic", "OFL-1.1", "https://github.com/DylanYoungKoto/FacultyGlyphic"),
    Software("Geist", "OFL-1.1", "https://github.com/vercel/geist-font"),
    Software("Kotlin and kotlinx.coroutines", "Apache-2.0", "https://github.com/JetBrains/kotlin"),
    Software("Lucide", "ISC", "https://github.com/lucide-icons/lucide"),
    Software("MapLibre Native", "BSD-2-Clause", "https://github.com/maplibre/maplibre-native"),
    Software("Material Icons", "Apache-2.0", "https://github.com/google/material-design-icons"),
    Software("OkHttp", "Apache-2.0", "https://github.com/square/okhttp"),
)

/** The web app's packages, from its generated list (`npm-licenses.gen.ts`). */
fun parsePackages(json: String): List<Software> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.map {
        Software(
            name = it.getString("name"),
            license = it.getString("licenses"),
            address = it.optString("repository").ifEmpty { null },
            version = it.getString("version"),
        )
    }
}

private const val INTRO =
    "Curolia is built with open source software. The summary below covers map data and the licenses of the software in the app."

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
    /** The web app's packages; empty until the web app has passed them. */
    packages: List<Software>,
    onBack: () -> Unit,
    onLink: (String) -> Unit,
    showPackagesAtStart: Boolean = false,
) {
    var showPackages by rememberSaveable { mutableStateOf(showPackagesAtStart) }
    Page("Open source licenses", onBack) {
        item { MarkdownText(INTRO, onLink) }
        item { Section("Map tiles and data") { MarkdownText(MAP_TILES, onLink) } }
        item {
            Section("The Android app") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (software in androidSoftware) SoftwareRow(software, onLink)
                }
            }
        }
        if (packages.isNotEmpty()) {
            item {
                Section("Shared with the website") {
                    Row(
                        Modifier.fillMaxWidth().clickable { showPackages = !showPackages }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            if (showPackages) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            if (showPackages) "Hide the list" else "View all ${packages.size} packages",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
            if (showPackages) items(packages, key = { "${it.name}@${it.version}" }) { SoftwareRow(it, onLink) }
        }
        item { Section("Related") { MarkdownText(RELATED, onLink) } }
    }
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

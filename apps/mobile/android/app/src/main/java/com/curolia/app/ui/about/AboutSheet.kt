package com.curolia.app.ui.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.map.ListSheet
import com.curolia.app.ui.pin.MarkdownText

/** The pages the web's About dialog lists (`about-dialog.tsx`), in its order. */
private val PAGES = listOf(
    "Contact" to "/contact",
    "Terms and Conditions" to "/terms",
    "Privacy Policy" to "/privacy",
    "Open source licenses" to "/licenses",
    "Developers & API" to "/developers",
)

/** The web's `MapAttributionInline`. */
private const val MAP_DATA =
    "Map tiles and styles from [OpenFreeMap](https://openfreemap.org) (Positron, Dark, and Liberty styles). " +
        "Satellite imagery © [Esri](https://www.esri.com/en-us/legal/terms/full-master-agreement). Optional labels use the same " +
        "OpenFreeMap vector data as street maps. Optional hillshades from [Mapterhorn](https://mapterhorn.com/attribution). " +
        "Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors and others, under the Open Database License."

/** About Curolia, as the web's dialog. It stays open under a page opened from it, so that going back leads here. */
@Composable
internal fun BoxScope.AboutSheet(version: String, onNavigate: (path: String) -> Unit, onClose: () -> Unit) {
    val onLink = rememberOpenLink(onNavigate)
    ListSheet("About Curolia", onClose, maxHeight = 0.85f) {
        item {
            Text(
                "Version $version",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )
        }
        for ((name, path) in PAGES) {
            item(key = path) {
                Row(
                    Modifier.fillMaxWidth().clickable { onNavigate(path) }.heightIn(min = 52.dp).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "map data") {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Map data", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                MarkdownText(MAP_DATA, onLink, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

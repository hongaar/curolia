package com.curolia.app.ui.mapsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Tall enough for the whole section, which scrolls on a phone.
@Config(qualifiers = "w360dp-h1700dp-mdpi")
class MapPluginsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val plugins = listOf(
        MapPlugin("comments", "Comments", "Let people comment on pins."),
        MapPlugin("reactions", "Reactions", "React to pins with an emoji."),
        MapPlugin("ical", "iCalendar", "Publish pins with dates as a calendar."),
        MapPlugin("open-meteo", "Weather", "Weather on pins from Open-Meteo."),
        MapPlugin("poi", "Points of interest", "Link pins to places nearby."),
        MapPlugin("polarsteps", "Polarsteps", "Import a trip from Polarsteps."),
    )
    private val state = MapPluginsState(
        rows = mapOf(
            "reactions" to MapPluginRow(false, JSONObject()),
            "ical" to MapPluginRow(true, JSONObject("""{"publishFeed":true}""")),
        ),
        told = "ical",
        notice = "Copied feed URL",
    )

    private val polarsteps = PolarstepsState(
        PolarstepsStatus(
            trips = listOf(
                PolarstepsTrip("1", "https://www.polarsteps.com/anna/1-japan", "Japan by train", 24, 130),
                PolarstepsTrip("2", "https://www.polarsteps.com/anna/2-norway", "Norway", 1, 0),
            ),
            imported = setOf("2"),
        ),
        selected = setOf("1"),
    )

    @Test
    fun light() = capture(state)

    @Test
    fun dark() = capture(state.copy(told = "comments", notice = null, problem = "That did not work. Try again."), dark = true)

    @Test
    fun noPlugins() = capture(state, plugins = emptyList(), height = 160)

    @Test
    fun failed() = capture(MapPluginsState(failed = true), height = 160)

    @Test
    fun polarsteps() = captureImport(polarsteps.copy(open = true, notice = "Trip added"), height = 620)

    @Test
    fun polarstepsRunning() = captureImport(
        polarsteps.copy(status = polarsteps.status!!.copy(job = ImportJob("j", ImportStage.Running, "Importing steps…", 9, 24))),
        height = 260,
    )

    private val googleMaps = GoogleMapsState(
        GoogleMapsStatus(linked = true, downloaded = true, listCount = 3, imported = setOf("starred")),
        open = true,
        lists = listOf(
            GoogleList(GoogleListKind.Starred, "Starred places", 41),
            GoogleList(GoogleListKind.Collection, "Want to go", 12),
            GoogleList(GoogleListKind.MyMap, "Japan 2025", 1),
        ),
        selected = setOf("want-to-go"),
    )

    @Test
    fun googleMaps() = captureGoogle(googleMaps, height = 480)

    @Test
    fun googleMapsNotDownloaded() = captureGoogle(
        GoogleMapsState(GoogleMapsStatus(linked = true), open = true, problem = "The download could not be started. Try again."),
        height = 300,
    )

    @Test
    fun googleMapsDownloading() = captureGoogle(
        GoogleMapsState(GoogleMapsStatus(linked = true, download = GoogleDownload(ImportStage.Running, "Exporting saved lists…", 40))),
        height = 200,
    )

    private fun captureGoogle(state: GoogleMapsState, height: Int) = captureCard(height) { GoogleMapsSection(state, {}, {}, { _, _ -> }, {}, {}) }

    private fun captureImport(state: PolarstepsState, height: Int) = captureCard(height) { PolarstepsSection(state, {}, {}, {}, { _, _ -> }, {}, {}) }

    private fun captureCard(height: Int, content: @Composable () -> Unit) {
        compose.setContent {
            CuroliaTheme(dark = false) {
                Box(Modifier.size(360.dp, height.dp).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                    content()
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private fun capture(state: MapPluginsState, plugins: List<MapPlugin> = this.plugins, dark: Boolean = false, height: Int = 1700) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height.dp).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                    MapPluginsSection(
                        plugins = plugins,
                        state = state,
                        feed = { row -> if (row == null) null else "https://example.com/functions/v1/ical-feed?token=0c2f0f7e" },
                        onTurn = { _, _, _ -> },
                        onCopy = { _, _ -> },
                        onRetry = {},
                        more = { PolarstepsSection(polarsteps, {}, {}, {}, { _, _ -> }, {}, {}) },
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

package com.curolia.app.ui.map

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The controls over the map. The map itself cannot be drawn here; the emulator shows it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = capture(dark = false, name = "Italy 2026")

    @Test
    fun dark() = capture(dark = true, name = "Italy 2026")

    @Test
    fun longName() = capture(dark = false, name = "A road trip through all of Scandinavia and back")

    @Test
    fun groupLight() = capture(dark = false, name = "Italy 2026", group = group)

    @Test
    fun groupDark() = capture(dark = true, name = "Italy 2026", group = group)

    @Test
    fun pinLight() = capture(dark = false, name = "Italy 2026", pin = pin)

    @Test
    fun pinDark() = capture(dark = true, name = "Italy 2026", pin = pin)

    @Test
    fun pinBare() = capture(dark = false, name = "Italy 2026", pin = MapPin("3", "untitled", null, 41.9, 12.5))

    private val pin = MapPin(
        "1", "trattoria", "Trattoria da Enzo al 29, the one everybody told us about before we left", 41.9, 12.5,
        listOf(PinTag("Food", "🍝", 0xFF6366F1.toInt()), PinTag("Favourites", null, 0xFFFDE68A.toInt()), PinTag("Plain", null, null)),
        "2026-03-04", "2026-03-09",
        "## Day one\n\nWe had **the best** carbonara here. " + "The queue went round the corner, and it was worth every minute. ".repeat(8),
    )

    /** Every kind of marker the map draws, on the map's own background. */
    @Test
    fun markers() {
        val looks = listOf(
            MarkerLook("🍝", 0xFF6366F1.toInt()),
            MarkerLook("⛰️", 0xFF0F766E.toInt(), badge = 2),
            MarkerLook(null, 0xFFF59E0B.toInt()),
            MarkerLook(null, null, badge = 12),
            MarkerLook("🏛️", null, badge = 128),
            MarkerLook("🍝", 0xFF6366F1.toInt(), selected = true),
            MarkerLook(null, null, badge = 3, selected = true),
        )
        compose.setContent {
            CuroliaTheme(dark = false) {
                val colors = markerColors()
                Column(Modifier.background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp)) {
                    for (row in looks.chunked(4)) {
                        Row {
                            for (look in row) {
                                Image(markerBitmap(look, colors, LocalDensity.current.density).asImageBitmap(), contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private val group = listOf(
        MapPin("1", "trattoria", "Trattoria da Enzo", 41.9, 12.5, listOf(PinTag("Food", "🍝", 0xFF6366F1.toInt()))),
        MapPin("2", "view", "The view from the Gianicolo at sunset, with a very long title", 41.9, 12.5, listOf(PinTag("Views", null, 0xFFF59E0B.toInt()))),
        MapPin("3", "untitled", null, 41.9, 12.5),
    )

    @Composable
    private fun markerColors() = MarkerColors(
        fill = MaterialTheme.colorScheme.primary.toArgb(),
        badge = MaterialTheme.colorScheme.onBackground.toArgb(),
        onBadge = MaterialTheme.colorScheme.background.toArgb(),
    )

    private fun capture(dark: Boolean, name: String, group: List<MapPin>? = null, pin: MapPin? = null) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    MapScreen(
                        OpenMap("1", name, "🍝", "auto", "/anna/italy"),
                        onNavigate = {},
                        group = group,
                        colors = markerColors(),
                        pin = pin,
                    ) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

package com.curolia.app.ui.plugins

import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h760dp-mdpi")
class PluginsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val plugins = listOf(
        PluginChoice("weather", "Weather", "Shows the weather of the day on a pin.", experimental = false, enabled = true),
        PluginChoice("google_photos", "Google Photos", "Add photos from your Google Photos library to a pin.", experimental = false, enabled = true),
        PluginChoice("ical", "Calendar", "Import pins from a calendar.", experimental = false, enabled = false),
        PluginChoice("lab", "Lab", "Something we are trying out.", experimental = true, enabled = false),
    )

    @Test
    fun readsTheWebAppsList() {
        val parsed = parsePluginChoices(
            """[{"id":"weather","name":"Weather","description":"Shows the weather of the day on a pin.","experimental":false,"enabled":true}]""",
        )
        assertEquals(listOf(plugins[0]), parsed)
    }

    @Test
    fun light() = capture(dark = false)

    @Test
    fun dark() = capture(dark = true)

    @Test
    fun experimental() = capture(dark = false, problem = "Could not change the plugin. Try again.", showExperimental = true)

    @Test
    fun accountToLink() = capture(dark = false, open = "google_photos", setupState = PluginSetupState(link = AccountLink(false)))

    @Test
    fun accountLinked() = capture(
        dark = true,
        open = "google_photos",
        setupState = PluginSetupState(link = AccountLink(true, "anna@example.com"), notice = "Account linked"),
    )

    @Test
    fun choice() = capture(
        dark = false,
        plugins = listOf(PluginChoice("wikidata", "Wikipedia", "Articles about the place of a pin.", experimental = false, enabled = true)),
        open = "wikidata",
        setupState = PluginSetupState(chosen = "nl", notice = "Wikipedia language saved"),
    )

    private fun capture(
        dark: Boolean,
        problem: String? = null,
        showExperimental: Boolean = false,
        plugins: List<PluginChoice> = this.plugins,
        open: String? = null,
        setupState: PluginSetupState = PluginSetupState(),
    ) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 760.dp)) {
                    PluginsScreen(
                        plugins,
                        changing = null,
                        problem = problem,
                        onToggle = { _, _ -> },
                        onBack = {},
                        setup = { _, setup -> PluginSetupSection(setup, setupState, {}, {}, {}, {}) },
                        // The real icons are made when the app is built; this stands in their place.
                        icon = { Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary)) },
                        showExperimentalAtStart = showExperimental,
                        openAtStart = open,
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

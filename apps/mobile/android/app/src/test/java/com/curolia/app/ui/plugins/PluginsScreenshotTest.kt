package com.curolia.app.ui.plugins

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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PluginsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val plugins = listOf(
        PluginChoice("weather", "Weather", "Shows the weather of the day on a pin.", experimental = false, enabled = true, hasSetup = false),
        PluginChoice("google-photos", "Google Photos", "Add photos from your Google Photos library to a pin.", experimental = false, enabled = true, hasSetup = true),
        PluginChoice("ical", "Calendar", "Import pins from a calendar.", experimental = false, enabled = false, hasSetup = true),
        PluginChoice("lab", "Lab", "Something we are trying out.", experimental = true, enabled = false, hasSetup = false),
    )

    @Test
    fun readsTheWebAppsList() {
        val parsed = parsePluginChoices(
            """[{"id":"weather","name":"Weather","description":"Shows the weather of the day on a pin.","experimental":false,"enabled":true,"setup":false}]""",
        )
        assertEquals(listOf(plugins[0]), parsed)
    }

    @Test
    fun light() = capture(dark = false)

    @Test
    fun dark() = capture(dark = true)

    @Test
    fun experimental() = capture(dark = false, problem = "Could not change the plugin. Try again.", showExperimental = true)

    private fun capture(dark: Boolean, problem: String? = null, showExperimental: Boolean = false) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 760.dp)) {
                    PluginsScreen(plugins, changing = null, problem = problem, onToggle = { _, _ -> }, onSetUp = {}, onBack = {}, showExperimentalAtStart = showExperimental)
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

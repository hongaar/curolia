package com.curolia.app.ui.tour

import androidx.compose.foundation.background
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TourScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val plugins = listOf(
        TourPlugin("Weather", "Shows what the weather was like on the day of a pin."),
        TourPlugin("Comments", "Lets people write under a pin."),
        TourPlugin("Reactions", "Lets people react to a pin with an emoji."),
    )

    @Test
    fun welcomeLight() = capture(dark = false, step = 0)

    @Test
    fun welcomeDark() = capture(dark = true, step = 0)

    @Test
    fun maps() = capture(dark = false, step = 1)

    @Test
    fun firstPin() = capture(dark = false, step = 2)

    @Test
    fun featuresLight() = capture(dark = false, step = 3)

    @Test
    fun featuresDark() = capture(dark = true, step = 3)

    @Test
    fun pluginsLight() = capture(dark = false, step = 4)

    @Test
    fun pluginsDark() = capture(dark = true, step = 4)

    @Test
    fun remembersWhoHasSeenIt() {
        assertFalse(TourSeen.by("anna"))
        TourSeen.done("anna")
        assertTrue(TourSeen.by("anna"))
        assertFalse(TourSeen.by("ben"))
    }

    @Test
    fun readsThePluginsItNames() {
        assertEquals(plugins.take(1), parseTourPlugins("""[{"name":"Weather","description":"Shows what the weather was like on the day of a pin."}]"""))
        assertEquals(emptyList<TourPlugin>(), parseTourPlugins(null))
    }

    private fun capture(dark: Boolean, step: Int) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 640.dp).background(MaterialTheme.colorScheme.background)) {
                    Box(Modifier.fillMaxSize()) { Tour("Italy 2026", plugins, onDone = {}, start = step) }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

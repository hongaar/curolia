package com.curolia.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The tab that marks a build that works with the staging database, on the edge of a screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StagingHintScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = capture(dark = false)

    @Test
    fun dark() = capture(dark = true)

    private fun capture(dark: Boolean) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(120.dp, 160.dp).background(MaterialTheme.colorScheme.background), Alignment.CenterStart) { StagingHint() }
            }
        }
        compose.onNodeWithText("Staging").assertIsDisplayed()
        compose.onRoot().captureRoboImage()
    }
}

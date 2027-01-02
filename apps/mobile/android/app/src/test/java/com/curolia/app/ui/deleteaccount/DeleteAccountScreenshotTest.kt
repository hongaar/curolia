package com.curolia.app.ui.deleteaccount

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1100dp")
class DeleteAccountScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val loaded = DeleteAccountState.Loaded(
        DeletionSummary(
            maps = listOf(DoomedMap("Italy", "🍝", 12, 30, 0), DoomedMap("Family trips", null, 48, 112, 2)),
            joinedMaps = 1,
            pinsElsewhere = 4,
            comments = 3,
        ),
        email = "anna@example.com",
    )

    @Test
    fun light() = capture(dark = false, loaded)

    @Test
    fun dark() = capture(dark = true, loaded.copy(typed = "anna@example.com"))

    @Test
    fun deleting() = capture(dark = false, loaded.copy(typed = "anna@example.com", busy = true))

    @Test
    fun refused() = capture(dark = false, loaded.copy(typed = "anna@example.com", problem = "We couldn't delete your account. Please try again."))

    @Test
    fun oneMapOnly() = capture(dark = false, loaded.copy(summary = DeletionSummary(listOf(DoomedMap("My map", null, 0, 0, 0)), 0, 0, 0)), 640.dp)

    @Test
    fun failed() = capture(dark = false, DeleteAccountState.Failed, 640.dp)

    private fun capture(dark: Boolean, state: DeleteAccountState, height: Dp = 1060.dp) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height)) {
                    DeleteAccountScreen(state, onTyped = {}, onDelete = {}, onRetry = {}, onBack = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

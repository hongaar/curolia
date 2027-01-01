package com.curolia.app.ui.invitation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InvitationScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun light() = capture(dark = false)

    @Test
    fun dark() = capture(dark = true)

    @Test
    fun loading() = capture(dark = false, ready = false)

    @Test
    fun refused() = capture(dark = false, problem = "This invitation is no longer valid.")

    @Test
    fun accepting() = capture(dark = false, work = InvitationWork.Accepting)

    @Test
    fun noLink() = capture(dark = false, hasToken = false)

    private fun capture(
        dark: Boolean,
        hasToken: Boolean = true,
        ready: Boolean = true,
        work: InvitationWork? = null,
        problem: String? = null,
    ) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    InvitationScreen(hasToken, ready, work, problem, onAccept = {}, onDecline = {}, onBack = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

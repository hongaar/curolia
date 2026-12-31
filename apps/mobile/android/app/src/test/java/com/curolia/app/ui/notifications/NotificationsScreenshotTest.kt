package com.curolia.app.ui.notifications

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = Instant.parse("2026-12-31T12:00:00Z")
    private val items = listOf(
        Notification("1", "Anna invited you to Italy 2026", "Open the invitation to join the map.", now.minusSeconds(180), true, "/invitations"),
        Notification("2", "Ben started following you", null, now.minusSeconds(5 * 3600), true, null),
        Notification("3", "Your export is ready", "A long text that needs more than one line to fit on a phone, to see how it wraps.", now.minusSeconds(3 * 86_400), false, null),
    )

    @Test
    fun light() = capture(dark = false, NotificationsState.Loaded(items))

    @Test
    fun dark() = capture(dark = true, NotificationsState.Loaded(items))

    @Test
    fun empty() = capture(dark = false, NotificationsState.Loaded(emptyList()))

    @Test
    fun failed() = capture(dark = false, NotificationsState.Failed)

    private fun capture(dark: Boolean, state: NotificationsState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    NotificationsScreen(state, now, onBack = {}, onSettings = {}, onRetry = {}, onOpen = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

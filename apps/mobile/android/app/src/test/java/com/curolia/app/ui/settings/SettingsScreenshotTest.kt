package com.curolia.app.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.Appearance
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val loaded = PrefsState.Loaded(NotificationPrefs(email = true, push = false))

    @Test
    fun light() = capture(dark = false, Appearance.Light, loaded)

    @Test
    fun dark() = capture(dark = true, Appearance.Dark, loaded)

    @Test
    fun system() = capture(dark = false, Appearance.System, loaded.copy(notice = "Notification preferences saved"))

    @Test
    fun saving() = capture(dark = false, Appearance.Light, loaded.copy(saving = true))

    @Test
    fun loading() = capture(dark = false, Appearance.Light, PrefsState.Loading)

    @Test
    fun failed() = capture(dark = false, Appearance.Light, PrefsState.Failed)

    private fun capture(dark: Boolean, appearance: Appearance, prefs: PrefsState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    SettingsScreen(
                        appearance = appearance,
                        systemDark = dark,
                        prefs = prefs,
                        onAppearance = {},
                        onPrefs = {},
                        onSave = {},
                        onRetry = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

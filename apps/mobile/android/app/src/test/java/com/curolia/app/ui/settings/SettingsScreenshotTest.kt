package com.curolia.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.theme.Appearance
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

    // Taller, as the line is below the edge of the others.
    @Test
    @Config(qualifiers = "h900dp")
    fun pushBlockedByThePhone() = capture(
        dark = false,
        Appearance.Light,
        PrefsState.Loaded(NotificationPrefs(email = true, push = true)),
        notificationsAllowed = false,
        height = 860.dp,
    )

    @Test
    fun loading() = capture(dark = false, Appearance.Light, PrefsState.Loading)

    @Test
    fun failed() = capture(dark = false, Appearance.Light, PrefsState.Failed)

    @Test
    fun passwordClosed() = capturePassword(dark = false, PasswordState())

    @Test
    fun passwordLight() = capturePassword(dark = false, PasswordState(open = true))

    @Test
    fun passwordRefused() = capturePassword(
        dark = true,
        PasswordState(true, "old-password", "new-password", "new-password", message = "Your current password is not correct."),
    )

    private fun capturePassword(dark: Boolean, state: PasswordState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.width(360.dp).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                    PasswordSection(state, onState = {}, onSubmit = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private fun capture(dark: Boolean, appearance: Appearance, prefs: PrefsState, notificationsAllowed: Boolean = true, height: Dp = 640.dp) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.size(360.dp, height)) {
                    SettingsScreen(
                        appearance = appearance,
                        systemDark = dark,
                        prefs = prefs,
                        onAppearance = {},
                        onPrefs = {},
                        onSave = {},
                        onRetry = {},
                        notificationsAllowed = notificationsAllowed,
                        onPhoneSettings = {},
                        onBack = {},
                        password = { PasswordSection(PasswordState(), onState = {}, onSubmit = {}) },
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

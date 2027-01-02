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
import com.curolia.app.session.Passkey
import com.curolia.app.ui.moderation.BlockedPerson
import com.curolia.app.ui.moderation.Person
import com.curolia.app.ui.theme.Appearance
import com.curolia.app.ui.theme.CuroliaTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Instant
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

    @Test
    fun passkeysLight() = capturePasskeys(dark = false, PasskeysState(twoPasskeys, loading = false, message = "Passkey added"))

    @Test
    fun passkeysDark() = capturePasskeys(dark = true, PasskeysState(twoPasskeys, loading = false))

    @Test
    fun passkeysNone() = capturePasskeys(dark = false, PasskeysState(emptyList(), loading = false))

    @Test
    fun passkeysFailed() = capturePasskeys(dark = false, PasskeysState(loading = false))

    private val twoPasskeys = listOf(
        Passkey("1", "Google Password Manager", Instant.parse("2026-12-20T12:00:00Z"), Instant.parse("2027-01-02T12:00:00Z")),
        Passkey("2", "Passkey", Instant.parse("2027-01-01T12:00:00Z"), null),
    )

    private fun capturePasskeys(dark: Boolean, state: PasskeysState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.width(360.dp).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                    PasskeysSection(state, onAdd = {}, onAskRemove = {}, onRemove = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private val blocked = BlockedPeopleState(
        listOf(BlockedPerson(Person("b", "Ben"), null), BlockedPerson(Person("c", "Charlotte with a very long name indeed"), "photo")),
        admin = true,
    )

    @Test
    fun blockedLight() = captureBlocked(dark = false, blocked)

    @Test
    fun blockedDark() = captureBlocked(dark = true, blocked.copy(admin = false, problem = "We couldn't unblock Ben."))

    @Test
    fun blockedNobody() = captureBlocked(dark = false, BlockedPeopleState(emptyList()))

    private fun captureBlocked(dark: Boolean, state: BlockedPeopleState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.width(360.dp).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                    BlockedPeopleSection(state, onUnblock = {}, onRetry = {}, onReports = {}) { _, modifier ->
                        Box(modifier.background(MaterialTheme.colorScheme.outlineVariant))
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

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
                        onDeleteAccount = {},
                        passkeys = { PasskeysSection(PasskeysState(emptyList(), loading = false), {}, {}, {}) },
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }
}

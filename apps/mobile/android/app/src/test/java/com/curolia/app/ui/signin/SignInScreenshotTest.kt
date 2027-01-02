package com.curolia.app.ui.signin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
class SignInScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val filled = SignInState(email = "anna@example.com", password = "a long password")

    @Test
    fun signInLight() = signIn(dark = false, filled)

    @Test
    fun signInDark() = signIn(dark = true, filled)

    @Test
    fun signInEmpty() = signIn(dark = false, SignInState())

    @Test
    fun signInRefused() = signIn(dark = false, filled.copy(message = "Invalid login credentials"))

    @Test
    fun signUpLight() = signIn(dark = false, filled.copy(tab = SignInTab.SignUp))

    @Test
    fun signUpDark() = signIn(dark = true, filled.copy(tab = SignInTab.SignUp, agreed = true))

    @Test
    fun signUpConfirm() = signIn(
        dark = false,
        filled.copy(tab = SignInTab.SignUp, agreed = true, message = "Check your email to confirm your account."),
    )

    @Test
    fun signUpBusy() = signIn(dark = false, filled.copy(tab = SignInTab.SignUp, agreed = true, busy = true))

    @Test
    fun forgotLight() = forgot(dark = false, ForgotPasswordState(email = "anna@example.com"))

    @Test
    fun forgotDark() = forgot(dark = true, ForgotPasswordState(email = "anna@example.com"))

    @Test
    fun forgotSent() = forgot(dark = false, ForgotPasswordState(email = "anna@example.com", sent = true))

    @Test
    fun welcomeLight() = capture(dark = false) { WelcomeScreen(onSignUp = {}, onLogIn = {}) }

    @Test
    fun welcomeDark() = capture(dark = true) { WelcomeScreen(onSignUp = {}, onLogIn = {}) }

    @Test
    fun passkeyOfferLight() = offer(dark = false, PasskeyOfferState())

    @Test
    fun passkeyOfferDark() = offer(dark = true, PasskeyOfferState(busy = true))

    @Test
    fun passkeyOfferRefused() = offer(dark = false, PasskeyOfferState(message = "We couldn't add a passkey. Please try again."))

    /** The sheet is a window of its own in the app, over whatever screen is up; here it stands alone. */
    private fun offer(dark: Boolean, state: PasskeyOfferState) {
        compose.setContent {
            CuroliaTheme(dark = dark) {
                Box(Modifier.width(360.dp).background(MaterialTheme.colorScheme.surface)) {
                    PasskeyOfferContent(state, onAdd = {}, onNotNow = {})
                }
            }
        }
        compose.onRoot().captureRoboImage()
    }

    private fun signIn(dark: Boolean, state: SignInState) = capture(dark) {
        SignInScreen(state, onTab = {}, onEmail = {}, onPassword = {}, onAgreed = {}, onOpen = {}, onSubmit = {}, onPasskey = {}, onForgot = {}, onBack = {})
    }

    private fun forgot(dark: Boolean, state: ForgotPasswordState) = capture(dark) {
        ForgotPasswordScreen(state, onEmail = {}, onSubmit = {}, onBack = {})
    }

    private fun capture(dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            CuroliaTheme(dark = dark) { Box(Modifier.size(360.dp, 640.dp)) { content() } }
        }
        compose.onRoot().captureRoboImage()
    }
}

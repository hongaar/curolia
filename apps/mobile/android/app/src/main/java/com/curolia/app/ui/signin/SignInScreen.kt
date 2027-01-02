package com.curolia.app.ui.signin

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.curolia.app.R
import com.curolia.app.session.PhonePasskeys
import com.curolia.app.ui.form.ControlShape
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.map.KeyIcon
import org.json.JSONObject

/** Leaves work to the web app and hears whether it worked, with the web app's message when not. */
typealias AskForAnswer = (what: String, data: JSONObject, done: (ok: Boolean, message: String?) -> Unit) -> Unit

enum class SignInTab(val label: String, val action: String, val ask: String) {
    SignIn("Sign in", "Sign in", "signIn"),
    SignUp("Sign up", "Create account", "signUp"),
}

data class SignInState(
    val tab: SignInTab = SignInTab.SignIn,
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    /** What went wrong, or what the person has to do next. */
    val message: String? = null,
    /** Whether the box that agrees to the terms is ticked; signing up needs it. */
    val agreed: Boolean = false,
) {
    val ready get() = !busy && email.isNotBlank() && password.isNotEmpty() && (tab == SignInTab.SignIn || agreed)
}

/**
 * Sign in and sign up. The web app sends the request ([onAsk]), so the session reaches both
 * sides the way it always does; once signed in, the web app leaves this route and the screen goes.
 */
@Composable
fun SignInRoute(
    start: SignInTab,
    onAsk: AskForAnswer,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(start) }
    var email by rememberSaveable { mutableStateOf("") }
    // Not saved with the screen: a password should not be written anywhere.
    var password by remember { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var agreed by rememberSaveable { mutableStateOf(false) }
    val state = SignInState(tab, email, password, busy, message, agreed)
    BackHandler(onBack = onBack)

    SignInScreen(
        state = state,
        onTab = {
            tab = it
            message = null
        },
        onEmail = { email = it },
        onPassword = { password = it },
        onAgreed = { agreed = it },
        onOpen = onNavigate,
        onSubmit = {
            if (!state.ready) return@SignInScreen
            busy = true
            message = null
            val asked = tab
            onAsk(asked.ask, JSONObject().put("email", email.trim()).put("password", password)) { ok, problem ->
                busy = false
                Log.i("CuroliaSignIn", if (ok) "${asked.label} accepted" else "${asked.label} refused")
                message = when {
                    !ok -> problem ?: "That did not work. Please try again."
                    asked == SignInTab.SignUp -> "Check your email to confirm your account."
                    else -> null
                }
            }
        },
        onPasskey = if (!PhonePasskeys.available) null else fun() {
            if (busy) return
            busy = true
            message = null
            onAsk("signInWithPasskey", JSONObject()) { ok, problem ->
                busy = false
                Log.i("CuroliaSignIn", if (ok) "Passkey accepted" else "Passkey not used")
                // No words when the person closed the phone's window.
                message = problem
            }
        },
        onForgot = { onNavigate("/forgot-password") },
        onBack = onBack,
    )
}

@Composable
fun SignInScreen(
    state: SignInState,
    onTab: (SignInTab) -> Unit,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onAgreed: (Boolean) -> Unit,
    /** Opens the terms or the privacy policy. */
    onOpen: (path: String) -> Unit,
    onSubmit: () -> Unit,
    /** Null on a phone that has no passkeys. */
    onPasskey: (() -> Unit)?,
    onForgot: () -> Unit,
    onBack: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    SignInFrame("Welcome", subtitle = null) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(ControlShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
        ) {
            for (tab in SignInTab.entries) {
                val chosen = tab == state.tab
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (chosen) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
                        .selectable(selected = chosen, enabled = !state.busy, role = Role.Tab) { onTab(tab) }
                        .padding(vertical = 8.dp),
                )
            }
        }
        EmailField(state.email, onEmail, enabled = !state.busy, last = false, onDone = {})
        FormField(
            value = state.password,
            onValueChange = onPassword,
            label = { Text("Password") },
            singleLine = true,
            enabled = !state.busy,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    // Out of the way of the answer and the button.
                    keyboard?.hide()
                    onSubmit()
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.tab == SignInTab.SignUp) AgreeToTerms(state.agreed, enabled = !state.busy, onAgreed, onOpen)
        state.message?.let { Notice(it) }
        FormButton(onClick = onSubmit, enabled = state.ready, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.busy) "One moment…" else state.tab.action)
        }
        if (state.tab == SignInTab.SignIn && onPasskey != null) {
            FormOutlinedButton(onClick = onPasskey, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                Icon(KeyIcon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
                Text("Use a passkey")
            }
        }
        // Close together, so that the form fits a small phone without scrolling.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (state.tab == SignInTab.SignIn) {
                TextButton(onClick = onForgot, enabled = !state.busy) { Text("Forgot password?") }
            }
            TextButton(onClick = onBack, enabled = !state.busy) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Back to homepage", Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

data class ForgotPasswordState(
    val email: String = "",
    val busy: Boolean = false,
    val sent: Boolean = false,
    val problem: String? = null,
)

/** Asks for a link to choose a new password. The web app sends the request ([onAsk]). */
@Composable
fun ForgotPasswordRoute(onAsk: AskForAnswer, onBack: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(onBack = onBack)

    ForgotPasswordScreen(
        state = ForgotPasswordState(email, busy, sent, problem),
        onEmail = { email = it },
        onSubmit = {
            if (busy || email.isBlank()) return@ForgotPasswordScreen
            busy = true
            problem = null
            onAsk("resetPassword", JSONObject().put("email", email.trim())) { ok, message ->
                busy = false
                sent = ok
                problem = if (ok) null else message ?: "That did not work. Please try again."
            }
        },
        onBack = onBack,
    )
}

@Composable
fun ForgotPasswordScreen(
    state: ForgotPasswordState,
    onEmail: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    SignInFrame(
        // Once the link is sent the card says only that, as on the web.
        if (state.sent) "Check your inbox" else "Forgot your password?",
        subtitle = if (state.sent) {
            "If an account exists for that email, we sent a password reset link. Follow the link to choose a new password."
        } else {
            "Enter your email and we will send you a link to reset your password."
        },
    ) {
        if (!state.sent) {
            EmailField(state.email, onEmail, enabled = !state.busy, last = true, onDone = onSubmit)
            state.problem?.let { Notice(it) }
            FormButton(
                onClick = onSubmit,
                enabled = !state.busy && state.email.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.busy) "One moment…" else "Send reset link")
            }
        }
        TextButton(onClick = onBack, enabled = !state.busy) { Text("Back to sign in") }
    }
}

/**
 * The web's sign in page at phone size (`SignInShell`): the contour map, the logo and the
 * form in a card.
 */
@Composable
private fun SignInFrame(title: String, subtitle: String?, content: @Composable () -> Unit) {
    // The map and logo come in the theme's two looks, like the web's pictures.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(
            painterResource(if (dark) R.drawable.contour_map_dark else R.drawable.contour_map),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            alignment = Alignment.TopCenter,
            contentScale = ContentScale.Crop,
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Row(
                Modifier.padding(top = 16.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painterResource(if (dark) R.drawable.logo_dark else R.drawable.logo),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
                Text("Curolia", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            }
            val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 448.dp)
                    .align(Alignment.CenterHorizontally)
                    .shadow(12.dp, shape)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                content()
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EmailField(value: String, onValue: (String) -> Unit, enabled: Boolean, last: Boolean, onDone: () -> Unit) {
    FormField(
        value = value,
        onValueChange = onValue,
        label = { Text("Email") },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The box to tick before an account is made, as on the web's sign up form. The box and the two
 * links are apart, so that a tap on the sentence never ticks the box by accident.
 */
@Composable
private fun AgreeToTerms(agreed: Boolean, enabled: Boolean, onAgreed: (Boolean) -> Unit, onOpen: (path: String) -> Unit) {
    val link = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline),
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = agreed,
            onCheckedChange = onAgreed,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "Agree to the terms" },
        )
        Text(
            buildAnnotatedString {
                append("I agree to the ")
                withLink(LinkAnnotation.Clickable("terms", link) { onOpen("/terms") }) { append("Terms") }
                append(" and the ")
                withLink(LinkAnnotation.Clickable("privacy", link) { onOpen("/privacy") }) { append("Privacy Policy") }
                append(".")
            },
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Notice(text: String) {
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

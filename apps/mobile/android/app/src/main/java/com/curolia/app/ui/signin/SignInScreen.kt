package com.curolia.app.ui.signin

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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
) {
    val ready get() = !busy && email.isNotBlank() && password.isNotEmpty()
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
    val state = SignInState(tab, email, password, busy, message)

    SignInScreen(
        state = state,
        onTab = {
            tab = it
            message = null
        },
        onEmail = { email = it },
        onPassword = { password = it },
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
    onSubmit: () -> Unit,
    onForgot: () -> Unit,
    onBack: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    SignInFrame("Welcome", subtitle = null, onBack) {
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
        ) {
            for (tab in SignInTab.entries) {
                val chosen = tab == state.tab
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = !state.busy) { onTab(tab) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
        EmailField(state.email, onEmail, enabled = !state.busy, last = false, onDone = {})
        OutlinedTextField(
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
        state.message?.let { Notice(it) }
        Button(onClick = onSubmit, enabled = state.ready, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.busy) "One moment…" else state.tab.action)
        }
        if (state.tab == SignInTab.SignIn) {
            TextButton(onClick = onForgot, enabled = !state.busy) { Text("Forgot password?") }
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
        "Forgot your password?",
        subtitle = "Enter your email and we will send you a link to reset your password.",
        onBack,
    ) {
        if (state.sent) {
            Text(
                "If an account exists for that email, we sent a password reset link. Check your inbox and " +
                    "follow the link to choose a new password.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            EmailField(state.email, onEmail, enabled = !state.busy, last = true, onDone = onSubmit)
            state.problem?.let { Notice(it) }
            Button(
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

@Composable
private fun SignInFrame(title: String, subtitle: String?, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun EmailField(value: String, onValue: (String) -> Unit, enabled: Boolean, last: Boolean, onDone: () -> Unit) {
    OutlinedTextField(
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

@Composable
private fun Notice(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
}

package com.curolia.app.ui.settings

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.signin.AskForAnswer
import org.json.JSONObject

data class PasswordState(
    /** Whether the fields show; until then there is only a button. */
    val open: Boolean = false,
    val current: String = "",
    val new: String = "",
    val confirm: String = "",
    val busy: Boolean = false,
    /** What the last try came to, shown above the button. */
    val message: String? = null,
) {
    val ready get() = !busy && current.isNotEmpty() && new.isNotEmpty() && confirm.isNotEmpty()
}

/** The password form with its state. The web app checks and changes the password ([onAsk]). */
@Composable
fun PasswordRoute(onAsk: AskForAnswer) {
    // Not saved with the screen: a password should not be written anywhere.
    var state by remember { mutableStateOf(PasswordState()) }

    PasswordSection(
        state = state,
        onState = { state = it },
        onSubmit = {
            if (!state.ready) return@PasswordSection
            state = state.copy(busy = true, message = null)
            val asked = JSONObject()
                .put("currentPassword", state.current)
                .put("newPassword", state.new)
                .put("confirmPassword", state.confirm)
            onAsk("changePassword", asked) { ok, problem ->
                Log.i("CuroliaSettings", if (ok) "Password changed" else "Password refused")
                state = if (ok) {
                    PasswordState(message = "Password changed. Your other devices will be signed out.")
                } else {
                    state.copy(busy = false, message = problem ?: "That did not work. Please try again.")
                }
            }
        },
    )
}

@Composable
fun PasswordSection(state: PasswordState, onState: (PasswordState) -> Unit, onSubmit: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    if (!state.open) {
        Section("Password", "You need your current password to choose a new one.") {
            state.message?.let { Notice(it) }
            Button(onClick = { onState(PasswordState(open = true)) }) { Text("Change password") }
        }
        return
    }
    Section("Password", "Forgot your current password? Sign out and choose “Forgot password?” when you sign in.") {
        PasswordField("Current password", state.current, !state.busy) { onState(state.copy(current = it)) }
        PasswordField("New password", state.new, !state.busy) { onState(state.copy(new = it)) }
        PasswordField(
            "Confirm new password",
            state.confirm,
            !state.busy,
            onDone = {
                // Out of the way of the answer and the button.
                keyboard?.hide()
                onSubmit()
            },
        ) { onState(state.copy(confirm = it)) }
        state.message?.let { Notice(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSubmit, enabled = state.ready) {
                Text(if (state.busy) "One moment…" else "Save new password")
            }
            OutlinedButton(onClick = { onState(PasswordState()) }, enabled = !state.busy) { Text("Cancel") }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
}

/** @param onDone What the keyboard's button does on the last field; without it, it goes to the next. */
@Composable
private fun PasswordField(
    label: String,
    value: String,
    enabled: Boolean,
    onDone: (() -> Unit)? = null,
    onValue: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = if (onDone == null) ImeAction.Next else ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

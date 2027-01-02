package com.curolia.app.ui.settings

import android.util.Log
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.curolia.app.session.Passkey
import com.curolia.app.session.PasskeyResult
import com.curolia.app.session.Passkeys
import com.curolia.app.ui.form.ControlShape
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.Hint
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PasskeysState(
    /** Null while they are read, and when that failed. */
    val passkeys: List<Passkey>? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    /** What the last try came to, shown above the button. */
    val message: String? = null,
    /** The passkey the person is asked about before it is removed. */
    val removing: Passkey? = null,
)

/** The person's passkeys, with a way to add one for this phone and to remove them (the web's `PasskeysSection`). */
@Composable
fun PasskeysRoute(passkeys: Passkeys) {
    var state by remember { mutableStateOf(PasskeysState()) }
    val scope = rememberCoroutineScope()

    suspend fun read(message: String?) {
        val list = withContext(Dispatchers.IO) { passkeys.list() }
        state = PasskeysState(list, loading = false, message = message)
    }
    LaunchedEffect(Unit) { read(null) }

    PasskeysSection(
        state = state,
        onAdd = {
            state = state.copy(busy = true, message = null)
            scope.launch {
                when (val result = withContext(Dispatchers.IO) { passkeys.add() }) {
                    PasskeyResult.Done -> {
                        Log.i("CuroliaSettings", "Passkey added")
                        read("Passkey added")
                    }
                    PasskeyResult.Cancelled -> state = state.copy(busy = false)
                    is PasskeyResult.Refused -> state = state.copy(busy = false, message = result.words)
                }
            }
        },
        onAskRemove = { state = state.copy(removing = it) },
        onRemove = { passkey ->
            state = state.copy(busy = true, message = null, removing = null)
            scope.launch {
                val removed = withContext(Dispatchers.IO) { passkeys.remove(passkey.id) }
                if (removed) read("Passkey removed") else state = state.copy(busy = false, message = "We couldn't remove the passkey. Please try again.")
            }
        },
    )
}

@Composable
fun PasskeysSection(state: PasskeysState, onAdd: () -> Unit, onAskRemove: (Passkey?) -> Unit, onRemove: (Passkey) -> Unit) {
    Section("Passkeys", "Sign in with your fingerprint, face or screen lock instead of your password. Your password keeps working.") {
        Column(Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, ControlShape)) {
            val passkeys = state.passkeys
            when {
                state.loading -> ListNote("Loading…")
                passkeys == null -> ListNote("We couldn't load your passkeys.")
                passkeys.isEmpty() -> ListNote("No passkeys yet.")
                else -> passkeys.forEachIndexed { index, passkey ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PasskeyRow(passkey, enabled = !state.busy) { onAskRemove(passkey) }
                }
            }
        }
        state.message?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
        }
        FormButton(onClick = onAdd, enabled = !state.busy) { Text("Add a passkey") }
    }
    state.removing?.let { passkey ->
        AlertDialog(
            onDismissRequest = { onAskRemove(null) },
            title = { Text("Remove “${passkey.name}”?") },
            text = { Text("You can no longer sign in with it.") },
            confirmButton = { TextButton(onClick = { onRemove(passkey) }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { onAskRemove(null) }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ListNote(text: String) = Column(Modifier.padding(16.dp)) { Hint(text) }

@Composable
private fun PasskeyRow(passkey: Passkey, enabled: Boolean, onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(passkey.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Hint("added ${day(passkey.added)} · ${passkey.lastUsed?.let { "last used ${day(it)}" } ?: "never used"}")
        }
        TextButton(onClick = onRemove, enabled = enabled) { Text("Remove") }
    }
}

private fun day(moment: Instant): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(moment)

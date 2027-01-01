package com.curolia.app.ui.developers

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.about.Page
import com.curolia.app.ui.about.Section
import com.curolia.app.ui.pin.MarkdownText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The longest name the database takes. */
private const val MAX_NAME = 100

/** The new key's place in the list: after the title, the line about the docs and the notice. */
private const val NEW_KEY_AT = 3

data class ApiKeysState(
    /** Null while they are read, or when that failed. */
    val keys: List<ApiKey>? = null,
    val failed: Boolean = false,
    /** The key that was just made, in full, until the person is done with it. */
    val newKey: String? = null,
    val copied: Boolean = false,
    /** A key is being made or revoked. */
    val busy: Boolean = false,
    val problem: String? = null,
)

/** The API keys screen with its work, straight to the database. */
@Composable
fun ApiKeysRoute(source: ApiKeysSource, onBack: () -> Unit, onLink: (String) -> Unit) {
    var state by remember { mutableStateOf(ApiKeysState()) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun read() {
        val keys = withContext(Dispatchers.IO) { runCatching { source.keys() }.getOrNull() }
        // A list that is shown stays when reading it again fails.
        state = state.copy(keys = keys ?: state.keys, failed = keys == null && state.keys == null)
    }

    LaunchedEffect(attempt) {
        state = state.copy(failed = false)
        read()
    }

    ApiKeysScreen(
        state = state,
        onCreate = { name, write, onMade ->
            state = state.copy(busy = true, problem = null)
            scope.launch {
                val key = withContext(Dispatchers.IO) { runCatching { source.create(name, write) }.getOrNull() }
                if (key == null) {
                    state = state.copy(busy = false, problem = "Could not create the key. Try again.")
                } else {
                    // The Android check reads this line.
                    Log.i("CuroliaApiKeys", "API key created")
                    state = state.copy(busy = false, newKey = key, copied = false)
                    onMade()
                    read()
                }
            }
        },
        onCopy = {
            state.newKey?.let { copySecret(context, it) }
            state = state.copy(copied = true)
        },
        onDone = { state = state.copy(newKey = null) },
        onRevoke = { key ->
            state = state.copy(busy = true, problem = null)
            scope.launch {
                val revoked = withContext(Dispatchers.IO) { runCatching { source.revoke(key.id) }.isSuccess }
                if (revoked) {
                    Log.i("CuroliaApiKeys", "API key revoked")
                    state = state.copy(busy = false, keys = state.keys?.filter { it.id != key.id })
                } else {
                    state = state.copy(busy = false, problem = "Could not revoke the key. Try again.")
                }
            }
        },
        onRetry = { attempt++ },
        onBack = onBack,
        onLink = onLink,
    )
}

/** Copies the key and tells Android not to show it in the preview of what was copied. */
private fun copySecret(context: Context, key: String) {
    val clip = ClipData.newPlainText("API key", key)
    clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

/** Android's version of `apps/web/src/pages/api-keys-page.tsx`. */
@Composable
fun ApiKeysScreen(
    state: ApiKeysState,
    /** Makes a key; `onMade` is called when there is one. */
    onCreate: (name: String, write: Boolean, onMade: () -> Unit) -> Unit,
    onCopy: () -> Unit,
    onDone: () -> Unit,
    onRevoke: (ApiKey) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onLink: (String) -> Unit,
    revokingAtStart: ApiKey? = null,
) {
    var name by remember { mutableStateOf("") }
    var write by remember { mutableStateOf(false) }
    var revoking by remember { mutableStateOf(revokingAtStart) }

    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    // The new key is above the form, which may have been scrolled up.
    LaunchedEffect(state.newKey) { if (state.newKey != null) list.animateScrollToItem(NEW_KEY_AT) }

    Page("API keys", onBack, list) {
        item {
            MarkdownText("Use the Curolia REST API with your profile, maps and pins. [Read the API docs](/developers).", onLink)
        }
        item {
            Notice("Alpha API", "The v1 API may change at any time, without backwards compatibility or notice. Keys act as your account; keep them secret.")
        }
        state.newKey?.let { key ->
            item(key = "new key") { NewKey(key, state.copied, onCopy, onDone) }
        }
        item(key = "create") {
            Section("Create a key") {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_NAME) },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Home Assistant") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Write access", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                        Hint("Read is always included. Write allows creating, changing and deleting maps and pins.")
                    }
                    Switch(checked = write, onCheckedChange = { write = it }, modifier = Modifier.semantics { contentDescription = "Write access" })
                }
                state.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                Button(
                    enabled = name.isNotBlank() && !state.busy,
                    onClick = {
                        focus.clearFocus()
                        onCreate(name, write) {
                            name = ""
                            write = false
                        }
                    },
                ) { Text("Create API key") }
            }
        }
        item(key = "keys") {
            Section("Your keys") {
                when {
                    state.failed -> {
                        Hint("Your API keys could not be loaded.")
                        TextButton(onClick = onRetry) { Text("Try again") }
                    }
                    state.keys == null -> Hint("Loading…")
                    state.keys.isEmpty() -> Hint("No API keys yet.")
                }
            }
        }
        items(state.keys.orEmpty(), key = { it.id }) { key -> KeyCard(key, enabled = !state.busy) { revoking = key } }
    }

    revoking?.let { key ->
        AlertDialog(
            onDismissRequest = { revoking = null },
            title = { Text("Revoke key?") },
            text = { Text("Apps that use “${key.name}” stop working. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        revoking = null
                        onRevoke(key)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Revoke key") }
            },
            dismissButton = { TextButton(onClick = { revoking = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NewKey(key: String, copied: Boolean, onCopy: () -> Unit, onDone: () -> Unit) {
    Section("New API key") {
        SelectionContainer {
            Text(
                key,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().codeBox().padding(12.dp),
            )
        }
        Hint("Copy this key now. You won't be able to see it again.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCopy) { Text(if (copied) "Copied" else "Copy") }
            OutlinedButton(onClick = onDone) { Text("Done") }
        }
    }
}

@Composable
private fun KeyCard(key: ApiKey, enabled: Boolean, onRevoke: () -> Unit) = Card {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(key.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Hint(if (key.write) "Read & write" else "Read")
            Hint(apiKeyLine(key))
        }
        TextButton(onClick = onRevoke, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Revoke ${key.name}" }) { Text("Revoke") }
    }
}

/** A message that stands out from the text around it. */
@Composable
internal fun Notice(title: String, text: String) = Card {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    Hint(text)
}

@Composable
internal fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Modifier.codeBox(): Modifier = clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)

package com.curolia.app.ui.form

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.curolia.app.nav.LocalScreenInFront

/**
 * The open forms with edits that are not saved (`unsaved-edits.ts` on the web), for what leaves
 * a form from outside it, such as a tapped notification. Call it on the main thread.
 */
object UnsavedEdits {
    private val forms = mutableListOf<(leave: () -> Unit) -> Unit>()

    /** Registers a form by how it asks the person. The answer takes it out again. */
    internal fun add(ask: (leave: () -> Unit) -> Unit): () -> Unit {
        forms += ask
        return { forms -= ask }
    }

    /** Does [go] at once, or after the person gave up the edits it would lose. */
    fun leave(go: () -> Unit) {
        val ask = forms.lastOrNull() ?: return go()
        // Another form may have edits too, so this looks again.
        ask { leave(go) }
    }
}

/**
 * Warns before the edits of a form are lost, while it is [unsaved]. It takes Android's back button,
 * which does [onBack] once the person gave the edits up, so call it before the handlers of what
 * opens over the form. Everything else that leaves the form goes through the answer: it does what
 * it gets at once, or after asking.
 */
@Composable
fun askBeforeLeaving(unsaved: Boolean, onBack: () -> Unit): (go: () -> Unit) -> Unit {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val form = remember { RegisteredForm { go -> pending = go } }
    DisposableEffect(unsaved) {
        if (unsaved) form.register()
        onDispose(form::release)
    }
    BackHandler(enabled = unsaved && LocalScreenInFront.current) { pending = onBack }
    pending?.let { go ->
        DiscardQuestion(
            onKeep = { pending = null },
            onDiscard = {
                pending = null
                form.release()
                go()
            },
        )
    }
    return { go -> if (unsaved) pending = go else go() }
}

private class RegisteredForm(private val ask: (leave: () -> Unit) -> Unit) {
    private var remove: (() -> Unit)? = null

    fun register() {
        if (remove == null) remove = UnsavedEdits.add(ask)
    }

    fun release() {
        remove?.invoke()
        remove = null
    }
}

/** The same words as the web's `unsaved-edits-prompt.tsx`. */
@Composable
private fun DiscardQuestion(onKeep: () -> Unit, onDiscard: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text("Discard your changes?") },
        text = { Text("You have changes that are not saved. If you leave now, they are lost.") },
        confirmButton = {
            TextButton(onClick = onDiscard, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Discard")
            }
        },
        dismissButton = { TextButton(onClick = onKeep) { Text("Keep editing") } },
    )
}

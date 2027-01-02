package com.curolia.app.ui.moderation

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.askBeforeLeaving
import com.curolia.app.ui.signin.AskForAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val LOG_TAG = "CuroliaModeration"

/** What a screen can open for something another person made. */
class Moderation(
    /** Asks why, then reports it. */
    val report: (ReportTarget) -> Unit,
    /** Asks to confirm, then blocks the person. */
    val block: (Person) -> Unit,
)

/** Reporting and blocking, from wherever someone else's content is shown. Null where a screen is only drawn, as in its pictures. */
val LocalModeration = compositionLocalOf<Moderation?> { null }

/**
 * Gives [content] the dialogs to report and block with (`ModerationProvider` on the web). People
 * who are not signed in go to the sign in first. Blocking is left to the host ([onAsk]), because it
 * changes what every screen may show.
 */
@Composable
fun ModerationHost(source: ModerationSource, onAsk: AskForAnswer, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf<ReportTarget?>(null) }
    var form by remember { mutableStateOf(ReportForm()) }
    var person by remember { mutableStateOf<Person?>(null) }
    var blocking by remember { mutableStateOf(false) }

    fun say(words: String) = Toast.makeText(context, words, Toast.LENGTH_LONG).show()

    fun block(who: Person, then: () -> Unit = {}) = onAsk("blockProfile", JSONObject().put("id", who.id)) { ok, problem ->
        if (ok) Log.i(LOG_TAG, "Person blocked")
        say(if (ok) "${who.name} is blocked" else problem ?: "We couldn't block ${who.name}.")
        then()
    }

    fun whenSignedIn(open: () -> Unit) {
        scope.launch {
            val signedIn = withContext(Dispatchers.IO) { runCatching { source.signedIn() }.getOrDefault(false) }
            if (signedIn) open() else onAsk("signInFirst", JSONObject()) { _, _ -> }
        }
    }

    val moderation = remember(source) {
        Moderation(
            report = { what ->
                whenSignedIn {
                    form = ReportForm()
                    target = what
                }
            },
            block = { who -> whenSignedIn { person = who } },
        )
    }
    CompositionLocalProvider(LocalModeration provides moderation, content = content)

    target?.let { what ->
        ReportDialog(what, form, onForm = { form = it }, onClose = { target = null }) {
            val reason = form.reason ?: return@ReportDialog
            form = form.copy(sending = true, problem = null)
            scope.launch {
                val sent = withContext(Dispatchers.IO) { runCatching { source.report(what, reason, form.note) } }
                val problem = sent.exceptionOrNull()
                if (problem != null) {
                    Log.w(LOG_TAG, "Report not sent", problem)
                    form = form.copy(sending = false, problem = moderationProblem(problem, "We couldn't send your report."))
                } else {
                    Log.i(LOG_TAG, "Report sent")
                    target = null
                    say("Thanks, we'll look at your report")
                    if (form.alsoBlock && what.person != null) block(what.person)
                }
            }
        }
    }
    person?.let { who ->
        BlockDialog(who, blocking, onClose = { person = null }) {
            blocking = true
            block(who) {
                blocking = false
                person = null
            }
        }
    }
}

/** The form to report something (`report-dialog.tsx`). */
@Composable
fun ReportDialog(target: ReportTarget, form: ReportForm, onForm: (ReportForm) -> Unit, onClose: () -> Unit, onSend: () -> Unit) {
    val leave = askBeforeLeaving(form.note.isNotBlank(), onClose)
    AlertDialog(
        onDismissRequest = { if (!form.sending) leave(onClose) },
        title = { Text(target.kind.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { ReportFields(target, form, onForm) }
                // Below the part that scrolls, so that it is always in view.
                if (form.problem != null) Text(form.problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = onSend, enabled = form.reason != null && !form.sending) { Text(if (form.sending) "Sending…" else "Send report") }
        },
        dismissButton = { TextButton(onClick = { leave(onClose) }, enabled = !form.sending) { Text("Cancel") } },
    )
}

/** What the report's form asks. Apart from its dialog, which the screen pictures cannot show with a text field in it. */
@Composable
internal fun ReportFields(target: ReportTarget, form: ReportForm, onForm: (ReportForm) -> Unit) {
    val person = target.person
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Hint("We don't tell ${person?.name ?: "the person who made this"} who reported it.")
        Column(Modifier.selectableGroup()) {
            FieldName("What is wrong?")
            for (reason in ReportReason.entries) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(form.reason == reason, enabled = !form.sending, role = Role.RadioButton) { onForm(form.copy(reason = reason)) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = form.reason == reason, onClick = null, enabled = !form.sending)
                    Text(reason.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        FormField(
            value = form.note,
            onValueChange = { onForm(form.copy(note = it.take(REPORT_NOTE_MAX))) },
            label = { Text("Anything we should know? (optional)") },
            minLines = 2,
            enabled = !form.sending,
            modifier = Modifier.fillMaxWidth(),
        )
        if (person != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(form.alsoBlock, enabled = !form.sending, role = Role.Switch) { onForm(form.copy(alsoBlock = it)) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Also block ${person.name}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Hint("You won't see each other's profile, maps and comments.")
                }
                Switch(checked = form.alsoBlock, onCheckedChange = null, enabled = !form.sending)
            }
        }
    }
}

/** Asks before someone is blocked (`block-dialog.tsx`). */
@Composable
fun BlockDialog(person: Person, busy: Boolean, onClose: () -> Unit, onBlock: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text("Block ${person.name}?") },
        text = {
            Text(
                "While signed in, you won't see each other's profile, maps and comments, and you can't follow or invite " +
                    "each other. We don't tell them. Maps you are both a member of stay open to you both. You can unblock " +
                    "them in Settings.",
            )
        },
        confirmButton = {
            TextButton(onClick = onBlock, enabled = !busy, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(if (busy) "Blocking…" else "Block")
            }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Cancel") } },
    )
}

/** The "More options" button beside someone else's profile or map: report it, or block the person (`moderation-menu.tsx`). */
@Composable
fun ModerationMenu(target: ReportTarget, person: Person, modifier: Modifier = Modifier, ink: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val moderation = LocalModeration.current ?: return
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = ink) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(target.kind.title) }, onClick = {
                open = false
                moderation.report(target)
            })
            DropdownMenuItem(text = { Text("Block ${person.name}", color = MaterialTheme.colorScheme.error) }, onClick = {
                open = false
                moderation.block(person)
            })
        }
    }
}

package com.curolia.app.ui.whatsnew

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.edit.DayField
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import java.time.LocalDate

/**
 * A line of news as an admin writes or changes it.
 * @property id the entry that is changed, or null for a new one.
 * @property day the day it is dated, as `2026-03-02`.
 * @property work what is going on, which keeps the buttons off.
 */
data class NewsDraft(
    val id: String?,
    val day: String,
    val text: String,
    val imageUrl: String?,
    val work: Boolean = false,
    val problem: String? = null,
) {
    /** The web's rule: a day and some words. */
    val canSave: Boolean get() = text.isNotBlank() && day.isNotBlank() && !work
}

/** A new line dated today, or an entry as it is. */
fun newsDraft(entry: NewsEntry?, today: LocalDate): NewsDraft =
    NewsDraft(entry?.id, (entry?.date ?: today).toString(), entry?.text.orEmpty(), entry?.imageUrl)

/** What the form for a line of news can ask for. */
class NewsEditing(
    val onDraft: (NewsDraft) -> Unit,
    val onPickImage: () -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onClose: () -> Unit,
)

/**
 * The form for a line of the app's news, for admins: the web's `ChangelogEntryDialog` in
 * `home-changelog.tsx`, in its words, so change them together.
 */
@Composable
internal fun NewsEditor(draft: NewsDraft, editing: NewsEditing, picture: @Composable (String, Modifier) -> Unit) {
    BackHandler(enabled = LocalScreenInFront.current, onBack = editing.onClose)
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            if (draft.id != null) "Edit changelog entry" else "New changelog entry",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        DayField("Date", draft.day, onDay = { editing.onDraft(draft.copy(day = it.orEmpty())) }, Modifier.fillMaxWidth(), clearable = false)
        FormField(
            value = draft.text,
            onValueChange = { editing.onDraft(draft.copy(text = it)) },
            label = { Text("Description") },
            minLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
        )
        if (draft.imageUrl != null) {
            Box {
                picture(draft.imageUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FormOutlinedButton(onClick = editing.onPickImage, enabled = !draft.work) {
                Text(if (draft.imageUrl != null) "Replace image" else "Add image")
            }
            if (draft.imageUrl != null) {
                TextButton(onClick = { editing.onDraft(draft.copy(imageUrl = null)) }, enabled = !draft.work) { Text("Remove image") }
            }
        }
        draft.problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (draft.id != null) {
                FormButton(
                    onClick = editing.onDelete,
                    enabled = !draft.work,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) { Text("Delete") }
            }
            Spacer(Modifier.weight(1f))
            FormOutlinedButton(onClick = editing.onClose) { Text("Cancel") }
            FormButton(onClick = editing.onSave, enabled = draft.canSave) { Text("Save") }
        }
    }
}

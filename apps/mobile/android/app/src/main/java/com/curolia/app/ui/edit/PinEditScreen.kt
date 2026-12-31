package com.curolia.app.ui.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.curolia.app.data.Changes
import com.curolia.app.ui.map.PinTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface PinEditState {
    data object Loading : PinEditState
    data object Failed : PinEditState

    /**
     * [saving] while the draft is on its way and [deleting] while the pin is being removed;
     * [problem] is why that could not be done.
     */
    data class Editing(
        val tags: List<PinTag>,
        val draft: PinDraft,
        val saving: Boolean = false,
        val deleting: Boolean = false,
        val problem: String? = null,
    ) : PinEditState {
        /** Nothing can be changed while the pin is on its way to the database. */
        val busy get() = saving || deleting
    }
}

/** The screen that changes a pin, with its data. */
@Composable
fun PinEditRoute(
    id: String,
    /** The address of the web's form, which also changes the place, photos and links. */
    fullPath: String,
    /** Where to go once the pin is deleted: its map. */
    mapPath: String,
    source: PinEditSource,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var state by remember(id) { mutableStateOf<PinEditState>(PinEditState.Loading) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(id, attempt) {
        state = PinEditState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { source.load(id)?.let { PinEditState.Editing(it.tags, it.draft) } ?: PinEditState.Failed }
                .getOrDefault(PinEditState.Failed)
        }
    }

    PinEditScreen(
        state = state,
        onDraft = { draft -> (state as? PinEditState.Editing)?.let { state = it.copy(draft = draft, problem = null) } },
        onBack = onBack,
        onRetry = { attempt++ },
        onMore = { onNavigate(fullPath) },
        onDelete = {
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            state = editing.copy(deleting = true, problem = null)
            scope.launch {
                val deleted = withContext(Dispatchers.IO) { runCatching { source.delete(id) }.isSuccess }
                if (deleted) {
                    Changes.pinsChanged()
                    onNavigate(mapPath)
                } else {
                    state = editing.copy(deleting = false, problem = "Could not delete this pin.")
                }
            }
        },
        onSave = {
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            val problem = draftProblem(editing.draft)
            if (problem != null) {
                state = editing.copy(problem = problem)
                return@PinEditScreen
            }
            state = editing.copy(saving = true, problem = null)
            scope.launch {
                val saved = withContext(Dispatchers.IO) { runCatching { source.save(id, editing.draft) }.isSuccess }
                if (saved) {
                    Changes.pinsChanged()
                    onBack()
                } else {
                    state = editing.copy(saving = false, problem = "Could not save pin.")
                }
            }
        },
    )
}

/**
 * Android's version of the pin form in `apps/web/src/components/pins/pin-form-dialog.tsx`, for
 * a pin that exists: its title, days, text and tags, and deleting it. The place, photos and
 * links are still changed on the web's form, which [onMore] opens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinEditScreen(
    state: PinEditState,
    onDraft: (PinDraft) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onMore: () -> Unit,
    onDelete: () -> Unit,
    onSave: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                "Edit pin",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (state is PinEditState.Editing) {
                TextButton(onClick = onSave, enabled = !state.busy) { Text(if (state.saving) "Saving…" else "Save") }
            }
        }
        when (state) {
            PinEditState.Loading -> Message("Loading…")
            PinEditState.Failed -> Column {
                Message("This pin could not be loaded.")
                TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
            }
            is PinEditState.Editing -> {
                val draft = state.draft
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.problem != null) {
                        Text(state.problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { onDraft(draft.copy(title = it)) },
                        label = { Text("Title") },
                        singleLine = true,
                        enabled = !state.busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayField("Start date", draft.date, { onDraft(draft.copy(date = it)) }, Modifier.weight(1f))
                        DayField("End date", draft.endDate, { onDraft(draft.copy(endDate = it)) }, Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = draft.description,
                        onValueChange = { onDraft(draft.copy(description = it)) },
                        label = { Text("Description") },
                        supportingText = { Text("Markdown: **bold**, *italic*, lists and links.") },
                        enabled = !state.busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                    )
                    if (state.tags.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FieldName("Tags")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (tag in state.tags) {
                                    val chosen = tag.id in draft.tagIds
                                    TagChoice(tag, chosen) {
                                        onDraft(draft.copy(tagIds = if (chosen) draft.tagIds - tag.id else draft.tagIds + tag.id))
                                    }
                                }
                            }
                        }
                    }
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                            .clickable(onClick = onMore)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Place, photos and links", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                            Text(
                                "Opens the full form. Save your changes here first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(
                        onClick = { confirming = true },
                        enabled = !state.busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(if (state.deleting) "Deleting…" else "Delete pin") }
                }
            }
        }
    }
    if (confirming) {
        DeleteQuestion(
            onDismiss = { confirming = false },
            onDelete = {
                confirming = false
                onDelete()
            },
        )
    }
}

/** Asks before a pin is deleted, in the web form's words. */
@Composable
private fun DeleteQuestion(onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete pin?") },
        text = { Text("This removes the pin from your map. This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Delete pin")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FieldName(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A day to pick from a calendar, with a cross to clear it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayField(name: String, day: String?, onDay: (String?) -> Unit, modifier: Modifier) {
    var picking by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldName(name)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .clickable(onClickLabel = "Pick the ${name.lowercase()}") { picking = true }
                .heightIn(min = 52.dp)
                .padding(start = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shortDay(day) ?: "No date",
                maxLines = 1,
                style = MaterialTheme.typography.bodyLarge,
                color = if (day != null) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (day != null) {
                // Smaller than a usual icon button, so that the day fits beside it on a narrow phone.
                IconButton(onClick = { onDay(null) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Clear the ${name.lowercase()}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Spacer(Modifier.size(12.dp))
            }
        }
    }
    if (picking) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = dayToMillis(day))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    millisToDay(picker.selectedDateMillis)?.let(onDay)
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}

/** A tag to put on the pin or take off it; a chosen one is filled and checked. */
@Composable
private fun TagChoice(tag: PinTag, chosen: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val ink = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    Row(
        Modifier
            .clip(shape)
            .background(if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = if (chosen) "Take the tag off" else "Put the tag on", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chosen) Icon(Icons.Filled.Check, contentDescription = "Chosen", tint = ink, modifier = Modifier.size(16.dp))
        if (tag.emoji != null) Text(tag.emoji, style = MaterialTheme.typography.labelLarge)
        Text(tag.name, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

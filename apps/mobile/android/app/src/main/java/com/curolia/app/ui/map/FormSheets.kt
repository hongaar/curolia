package com.curolia.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.askBeforeLeaving
import com.curolia.app.ui.mapsettings.DEFAULT_MAP_ICON
import com.curolia.app.ui.mapsettings.MAX_ICON_LENGTH
import com.curolia.app.ui.tags.TagDraft
import com.curolia.app.ui.tags.TagFormSheet
import com.curolia.app.ui.tags.draftOf
import com.curolia.app.ui.tags.randomTagColor

/** A small form that opens over the map, the blog or the gallery, where the web has a dialog. */
sealed interface SheetForm {
    /** The web's "New map" dialog. */
    data object NewMap : SheetForm

    /** The web's tag dialog: a new tag when [tag] is null. The form starts with [start]. */
    data class Tag(val tag: PinTag?, val start: TagDraft) : SheetForm

    companion object {
        /** A new tag starts with any of the colors, as on the web. */
        fun newTag() = Tag(null, TagDraft(color = randomTagColor()))

        fun edit(tag: PinTag) = Tag(tag, draftOf(tag))
    }
}

/**
 * Where the [form] that is open stands: it slides up and down as the lists do. [onNewMap] and
 * [onSaveTag] do the work and tell `done` why it failed, or null when it worked, after which the
 * form closes.
 */
@Composable
internal fun BoxScope.FormSheets(
    form: SheetForm?,
    onForm: (SheetForm?) -> Unit,
    onNewMap: (name: String, icon: String, done: (problem: String?) -> Unit) -> Unit,
    onSaveTag: (tag: PinTag?, draft: TagDraft, done: (problem: String?) -> Unit) -> Unit,
) {
    SlidingSheet(form) { open ->
        when (open) {
            SheetForm.NewMap -> NewMapSheet(onNewMap) { onForm(null) }
            is SheetForm.Tag -> TagFormSheet(open.tag, open.start, onSave = { draft, done -> onSaveTag(open.tag, draft, done) }) { onForm(null) }
        }
    }
}

/**
 * A form in a sheet at the bottom, over whatever is below it and above the keyboard. A tap beside
 * it or on its cross closes it, unless it is [busy] sending what was filled in. While it is
 * [unsaved] the person is asked first, so the [content]'s "Cancel" calls the `close` it gets.
 */
@Composable
internal fun BoxScope.FormSheet(
    title: String,
    onClose: () -> Unit,
    busy: Boolean = false,
    unsaved: Boolean = false,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val leave = askBeforeLeaving(unsaved, onClose)
    val close = { leave(onClose) }
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, enabled = !busy, onClickLabel = "Close", onClick = close),
    )
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            // The keyboard is part of these, so the form stands on it.
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .fillMaxWidth()
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            // Taps between the fields do not fall through to what is below the sheet.
            .clickable(interactionSource = null, indication = null, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = close, enabled = !busy) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = { content(close) },
        )
    }
}

/** Why a form was not sent, in the place where its buttons are. */
@Composable
internal fun FormProblem(problem: String) {
    Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
}

/** "Cancel" and the button that sends the form, at the end of a [FormSheet]. */
@Composable
internal fun FormSheetButtons(send: String, enabled: Boolean, busy: Boolean, onCancel: () -> Unit, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
        FormOutlinedButton(onClick = onCancel, enabled = !busy) { Text("Cancel") }
        FormButton(onClick = onSend, enabled = enabled && !busy) { Text(send) }
    }
}

/**
 * Android's version of `apps/web/src/components/layout/new-map-dialog.tsx`: a new map's icon and
 * name. [onCreate] makes the map and opens it.
 */
@Composable
internal fun BoxScope.NewMapSheet(onCreate: (name: String, icon: String, done: (problem: String?) -> Unit) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(DEFAULT_MAP_ICON) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val send = {
        if (name.isNotBlank() && !busy) {
            busy = true
            problem = null
            onCreate(name.trim(), icon.trim().ifEmpty { DEFAULT_MAP_ICON }) { failed ->
                busy = false
                problem = failed
                if (failed == null) onClose()
            }
        }
    }
    FormSheet("New map", onClose, busy, unsaved = name.isNotBlank() || icon != DEFAULT_MAP_ICON) { close ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(
                value = icon,
                onValueChange = { icon = it.take(MAX_ICON_LENGTH) },
                label = { Text("Icon") },
                singleLine = true,
                enabled = !busy,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                modifier = Modifier.width(76.dp),
            )
            FormField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Map") },
                placeholder = { Text("Family trips") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { send() }),
                modifier = Modifier.weight(1f),
            )
        }
        problem?.let { FormProblem(it) }
        FormSheetButtons(if (busy) "Creating…" else "Create", enabled = name.isNotBlank(), busy = busy, onCancel = close, onSend = send)
    }
}

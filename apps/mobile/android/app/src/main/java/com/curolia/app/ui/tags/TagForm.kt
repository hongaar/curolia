package com.curolia.app.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.map.FormProblem
import com.curolia.app.ui.map.FormSheet
import com.curolia.app.ui.map.FormSheetButtons
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.needsDarkText
import com.curolia.app.ui.map.parseHexColor
import com.curolia.app.ui.mapsettings.MAX_ICON_LENGTH

/**
 * Android's version of the web's tag dialog (`map-page.tsx`, `pin-form-dialog.tsx`): a tag's
 * emoji, name and color. [tag] is the tag that is changed, or null for a new one; the form starts
 * with [start]. [onSave] saves it and tells `done` why it failed, or null when it worked.
 */
@Composable
internal fun BoxScope.TagFormSheet(tag: PinTag?, start: TagDraft, onSave: (TagDraft, done: (problem: String?) -> Unit) -> Unit, onClose: () -> Unit) {
    var draft by remember { mutableStateOf(start) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val send = {
        if (draft.ready && !busy) {
            busy = true
            problem = null
            onSave(draft) { failed ->
                busy = false
                problem = failed
                if (failed == null) onClose()
            }
        }
    }
    FormSheet(if (tag != null) "Edit tag" else "New tag", onClose, busy, unsaved = draft != start) { close ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(
                value = draft.emoji,
                onValueChange = { draft = draft.copy(emoji = it.take(MAX_ICON_LENGTH)) },
                label = { Text("Emoji") },
                singleLine = true,
                enabled = !busy,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                modifier = Modifier.width(88.dp),
            )
            FormField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text("Tag") },
                placeholder = { Text("Tag name") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { send() }),
                modifier = Modifier.weight(1f),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                FieldName("Color")
                // The tag as pins will show it, so the text can be judged on the color.
                TagChip(PinTag("", draft.name.trim().ifEmpty { "Tag name" }, draft.emoji.trim().ifEmpty { null }, parseHexColor(draft.color)))
            }
            TagColors(draft.color, enabled = !busy) { draft = draft.copy(color = it) }
        }
        problem?.let { FormProblem(it) }
        FormSheetButtons(
            send = when {
                tag != null -> if (busy) "Saving…" else "Save tag"
                else -> if (busy) "Creating…" else "Create tag"
            },
            enabled = draft.ready,
            busy = busy,
            onCancel = close,
            onSend = send,
        )
    }
}

/** The colors to choose from, in the web's grid; the [chosen] one is marked. */
@Composable
private fun TagColors(chosen: String, enabled: Boolean, onChoose: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TAG_COLORS.forEachIndexed { row, colors ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                colors.forEachIndexed { column, hex ->
                    val color = parseHexColor(hex) ?: return@forEachIndexed
                    val picked = hex.equals(chosen, ignoreCase = true)
                    val ink = if (needsDarkText(color)) Color.Black else Color.White
                    Box(
                        Modifier
                            .weight(1f)
                            // Wide rather than square, so five rows stay low above the keyboard.
                            .aspectRatio(1.5f)
                            .clip(SWATCH)
                            .background(Color(color))
                            .then(if (picked) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, SWATCH) else Modifier)
                            .selectable(selected = picked, enabled = enabled, role = Role.RadioButton, onClick = { onChoose(hex) })
                            .semantics { contentDescription = "Color ${row * colors.size + column + 1}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (picked) Icon(Icons.Filled.Check, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private val SWATCH = RoundedCornerShape(8.dp)

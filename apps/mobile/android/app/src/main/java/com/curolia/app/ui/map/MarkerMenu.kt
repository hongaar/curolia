package com.curolia.app.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/*
 * The menu of a long press on a marker: the web's right click or long press on a pin
 * (`apps/web/src/components/map/map-pointer-context-menu.tsx`), with its rows and words, so
 * change them together. On a phone it is a sheet, like every other list over the map.
 */

/** What a long press on [pin]'s marker has open. */
sealed interface MarkerMenu {
    val pin: MapPin

    /** The rows to choose from. */
    data class Actions(override val pin: MapPin) : MarkerMenu

    /** The map's tags with a check mark at the pin's own; [problem] when a change was not stored. */
    data class Tags(override val pin: MapPin, val problem: String? = null) : MarkerMenu
}

/** What the person chose in the menu. */
sealed interface MarkerChoice {
    data object Close : MarkerChoice
    data object Open : MarkerChoice
    data object Edit : MarkerChoice
    data object Move : MarkerChoice
    data object SetTags : MarkerChoice
    data class Tag(val id: String, val on: Boolean) : MarkerChoice
    data object Remove : MarkerChoice
}

/** A pin that "Remove" asks about before it is deleted: [deleting] while that runs, [problem] when it failed. */
data class RemovingPin(val pin: MapPin, val deleting: Boolean = false, val problem: String? = null)

/** The pin with a tag put on or taken off, as the menu shows it before the map has read its pins again. */
fun MapPin.withTag(tag: PinTag, on: Boolean): MapPin =
    copy(tags = if (on) (tags.filterNot { it.id == tag.id } + tag) else tags.filterNot { it.id == tag.id })

/** People who may not change the map get "Open" only, as on the web. */
@Composable
internal fun BoxScope.MarkerSheet(menu: MarkerMenu, tags: List<PinTag>, canChange: Boolean, onChoice: (MarkerChoice) -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    when (menu) {
        // A short menu shows all of its rows, also under a long name.
        is MarkerMenu.Actions -> ListSheet(menu.pin.name, onClose = { onChoice(MarkerChoice.Close) }, maxHeight = 0.85f) {
            item { SheetRow("Open", onClick = { onChoice(MarkerChoice.Open) }) { Icon(Icons.Filled.Info, contentDescription = null, tint = tint) } }
            if (canChange) {
                item { SheetRow("Edit", onClick = { onChoice(MarkerChoice.Edit) }) { Icon(Icons.Filled.Edit, contentDescription = null, tint = tint) } }
                item { SheetRow("Move marker", onClick = { onChoice(MarkerChoice.Move) }) { Icon(Icons.Filled.LocationOn, contentDescription = null, tint = tint) } }
                item { SheetRow("Set tags", onClick = { onChoice(MarkerChoice.SetTags) }) { Icon(TagIcon, contentDescription = null, tint = tint) } }
                item {
                    SheetRow("Remove", onClick = { onChoice(MarkerChoice.Remove) }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        is MarkerMenu.Tags -> ListSheet("Set tags", onClose = { onChoice(MarkerChoice.Close) }) {
            if (menu.problem != null) {
                item {
                    Text(
                        menu.problem,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
            if (tags.isEmpty()) {
                item {
                    Text(
                        "No tags yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tint,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    )
                }
            }
            items(tags.size, key = { tags[it].id }) { index ->
                val tag = tags[index]
                val chosen = menu.pin.tags.any { it.id == tag.id }
                SheetRow(tag.name, checked = chosen, onClick = { onChoice(MarkerChoice.Tag(tag.id, !chosen)) }) {
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(tag.color?.let { Color(it) } ?: MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tag.emoji != null) Text(tag.emoji, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/** Asks before the pin is deleted, in the web menu's words. */
@Composable
internal fun RemovePinQuestion(removing: RemovingPin, onCancel: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!removing.deleting) onCancel() },
        title = { Text("Delete pin?") },
        text = {
            Text(
                removing.problem ?: "This removes the pin from your map. This cannot be undone.",
                color = if (removing.problem != null) MaterialTheme.colorScheme.error else Color.Unspecified,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onDelete,
                enabled = !removing.deleting,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(if (removing.deleting) "Deleting…" else "Delete pin") }
        },
        dismissButton = { TextButton(onClick = onCancel, enabled = !removing.deleting) { Text("Cancel") } },
    )
}

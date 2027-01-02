package com.curolia.app.ui.emoji

import android.content.Context
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.curolia.app.ui.form.FormField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/*
 * The picker for any emoji: the web's `EmojiPicker` (`packages/ui/src/components/emoji-picker`),
 * with the same emoji, groups and search words, which `npm run generate:emoji -w @curolia/mobile`
 * writes to the app's assets from the data the web's picker loads. Drawn here and not by a
 * library, which would bring far more code than the list needs.
 */

/** One emoji with its name and the words the search also looks through. */
data class Emoji(val sign: String, val name: String, val words: String = "")

/** The emoji of one kind, under a heading such as "Food & drink". */
data class EmojiGroup(val name: String, val emoji: List<Emoji>)

/** The groups of `emoji.json`. [drawable] says which emoji the phone can draw; the others are left out. */
fun parseEmoji(json: String, drawable: (String) -> Boolean = { true }): List<EmojiGroup> {
    val groups = JSONObject(json).getJSONArray("groups")
    return (0 until groups.length()).map { groups.getJSONObject(it) }.map { group ->
        val rows = group.getJSONArray("emoji")
        EmojiGroup(
            group.getString("name"),
            (0 until rows.length()).map { rows.getJSONArray(it) }
                .map { Emoji(it.getString(0), it.getString(1), it.optString(2)) }
                .filter { drawable(it.sign) },
        )
    }.filter { it.emoji.isNotEmpty() }
}

/**
 * The emoji that answer what was typed: every typed word must be in the name or the search
 * words. Nothing typed gives every group; otherwise the found emoji are one list without headings.
 */
fun findEmoji(groups: List<EmojiGroup>, typed: String): List<EmojiGroup> {
    val asked = typed.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (asked.isEmpty()) return groups
    val found = groups.flatMap { it.emoji }.filter { emoji -> asked.all { it in emoji.name || it in emoji.words } }
    return if (found.isEmpty()) emptyList() else listOf(EmojiGroup("", found))
}

private var read: List<EmojiGroup>? = null

/** The app's emoji, read once from its assets, without those this phone has no picture for. */
fun appEmoji(context: Context): List<EmojiGroup> = read ?: run {
    val paint = Paint()
    val json = context.assets.open("emoji.json").bufferedReader().use { it.readText() }
    parseEmoji(json) { paint.hasGlyph(it) }.also { read = it }
}

private const val COLUMNS = 8

/**
 * Every emoji to choose one from, with a search field, in a sheet over the lower part of the
 * screen. Stands in a `SlidingSheet`; a tap beside it closes it. [groups] is null while the
 * list is still read.
 */
@Composable
fun BoxScope.EmojiSheet(
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    title: String = "Choose an emoji",
    groups: List<EmojiGroup>? = rememberAppEmoji(),
) {
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    var typed by rememberSaveable { mutableStateOf("") }
    val shown = remember(groups, typed) { groups?.let { findEmoji(it, typed) } }
    Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Close", onClick = onClose))
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(0.7f)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            // Takes the taps between the emoji, which would otherwise close the sheet.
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
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FormField(
            value = typed,
            onValueChange = { typed = it },
            placeholder = { Text("Search emoji…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
        )
        if (shown != null && shown.isEmpty()) {
            Text(
                "No emoji found.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        LazyVerticalGrid(GridCells.Fixed(COLUMNS), Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp)) {
            for (group in shown.orEmpty()) {
                if (group.name.isNotEmpty()) {
                    item(key = "group ${group.name}", span = { GridItemSpan(COLUMNS) }) {
                        Text(
                            group.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
                        )
                    }
                }
                items(group.emoji, key = { it.sign }) { emoji ->
                    Box(
                        Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button) { onPick(emoji.sign) }
                            .clearAndSetSemantics { contentDescription = emoji.name },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(emoji.sign, fontSize = 24.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** The app's emoji, read beside the screen the first time. */
@Composable
private fun rememberAppEmoji(): List<EmojiGroup>? {
    val context = LocalContext.current.applicationContext
    val groups by produceState(read, context) { if (value == null) value = withContext(Dispatchers.IO) { appEmoji(context) } }
    return groups
}

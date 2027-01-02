package com.curolia.app.ui.pin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import com.curolia.app.ui.map.PlusIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import java.text.BreakIterator

/** The reactions offered on every pin (`QUICK_REACTION_EMOJIS` of the Reactions plugin). */
val QUICK_REACTIONS = listOf("👍", "❤️", "😊", "🎉", "🔥", "👏", "✨", "🙌")

private const val AS_EMOJI = "\uFE0F"

/** Signs that are drawn as text unless U+FE0F follows them. */
private val TEXT_BY_DEFAULT = setOf(0x2764, 0x2665, 0x2661, 0x2615, 0x26BD, 0x26BE)

/** The one emoji a reaction is stored, counted and shown as (`normalizeReactionEmoji`). */
fun reactionEmoji(raw: String): String {
    val text = raw.trim()
    if (text.isEmpty()) return ""
    val letters = BreakIterator.getCharacterInstance().apply { setText(text) }
    val first = text.substring(0, letters.next())
    return if (first.length == 1 && first.codePointAt(0) in TEXT_BY_DEFAULT) first + AS_EMOJI else first
}

/** One emoji on a pin with how many people chose it. */
data class Reaction(
    val emoji: String,
    val count: Int,
    /** Whether the signed-in person chose it. */
    val mine: Boolean = false,
    /** The signed-in person's own row, to take it back. */
    val id: String? = null,
)

/** A pin's reactions, for maps that have the Reactions plugin on. */
data class PinReactions(
    val shown: List<Reaction>,
    /** Whether the person may add and take back reactions. */
    val canReact: Boolean,
) {
    /** The offered emoji nobody chose yet. */
    val offered: List<String> get() = if (canReact) QUICK_REACTIONS.filter { emoji -> shown.none { it.emoji == emoji } } else emptyList()

    /** The reactions as they will be once the person's tap on [emoji] is stored. */
    fun toggled(emoji: String): PinReactions {
        val now = shown.firstOrNull { it.emoji == emoji }
        val next = when {
            now == null -> shown + Reaction(emoji, 1, mine = true)
            now.mine && now.count <= 1 -> shown - now
            else -> shown.map { if (it !== now) it else it.copy(count = it.count + if (it.mine) -1 else 1, mine = !it.mine, id = null) }
        }
        return copy(shown = next.sortedByDescending { it.count })
    }
}

/** The rows of `pin_reactions` for a pin, counted by emoji with the most chosen first (`groupPinReactions`). */
fun groupReactions(json: String, userId: String?): List<Reaction> {
    val rows = JSONArray(json)
    val byEmoji = LinkedHashMap<String, Reaction>()
    for (index in 0 until rows.length()) {
        val row = rows.getJSONObject(index)
        val emoji = reactionEmoji(row.optString("emoji"))
        val mine = userId != null && !row.isNull("user_id") && row.optString("user_id") == userId
        val before = byEmoji[emoji]
        byEmoji[emoji] = when {
            before == null -> Reaction(emoji, 1, mine, if (mine) row.optString("id") else null)
            mine -> before.copy(count = before.count + 1, mine = true, id = row.optString("id"))
            else -> before.copy(count = before.count + 1)
        }
    }
    return byEmoji.values.sortedByDescending { it.count }
}

/**
 * The pin's reactions as chips, then the offered emoji nobody chose yet and, where [onMore] is
 * given, a plus that opens the picker for any other emoji (`PinReactionBar` on the web).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReactionBar(reactions: PinReactions, onReact: ((String) -> Unit)?, onMore: (() -> Unit)? = null) {
    val tap = onReact.takeIf { reactions.canReact }
    FlowRow(
        Modifier.semantics { contentDescription = "Pin reactions" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (reaction in reactions.shown) {
            ReactionChip(reaction.emoji, reaction.count, reaction.mine, "${reaction.emoji} ${reaction.count}", tap)
        }
        for (emoji in reactions.offered) ReactionChip(emoji, 0, false, "React $emoji", tap)
        if (tap != null && onMore != null) {
            val shape = RoundedCornerShape(50)
            Box(
                Modifier
                    .size(36.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .clickable(role = Role.Button, onClick = onMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(PlusIcon, contentDescription = "Add another reaction", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ReactionChip(emoji: String, count: Int, mine: Boolean, label: String, onReact: ((String) -> Unit)?) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(if (mine) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .then(if (onReact != null) Modifier.clickable(role = Role.Button) { onReact(emoji) } else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(emoji, style = MaterialTheme.typography.bodyLarge)
        if (count > 0) Text("$count", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

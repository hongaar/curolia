package com.curolia.app.ui.pin

import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.curolia.app.ui.map.FlagIcon
import com.curolia.app.ui.moderation.LocalModeration
import com.curolia.app.ui.moderation.ReportKind
import com.curolia.app.ui.moderation.ReportTarget
import com.curolia.app.ui.moderation.reportablePerson
import org.json.JSONArray
import java.time.Instant
import java.time.OffsetDateTime

/** One comment on a pin. */
data class PinComment(
    val id: String,
    val author: String,
    val body: String,
    /** When it was written, as the database gives it. */
    val written: String,
    /** Whether the signed-in person wrote it. */
    val mine: Boolean = false,
    /** Who wrote it; null for a visitor without an account. */
    val authorId: String? = null,
)

/** A pin's comments, for maps that have the Comments plugin on. */
data class PinComments(
    val shown: List<PinComment>,
    /** Whether the person may write a comment. */
    val canComment: Boolean,
    /** Whether the person may remove other people's comments, as the map's owner and editors may. */
    val canModerate: Boolean = false,
)

/** The rows of `pin_comments` for a pin, oldest first as they were read. */
fun parseComments(json: String, userId: String?): List<PinComment> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        PinComment(
            id = row.getString("id"),
            author = row.optString("author_display_name").trim().ifEmpty { "Traveler" },
            body = row.optString("body"),
            written = row.optString("created_at"),
            mine = userId != null && !row.isNull("author_user_id") && row.optString("author_user_id") == userId,
            authorId = if (row.isNull("author_user_id")) null else row.optString("author_user_id").ifEmpty { null },
        )
    }
}

/** How long ago a comment was written, in short (`formatCommentDate`): "just now", "3d ago". */
fun commentAge(written: String, now: Instant = Instant.now()): String {
    val then = runCatching { OffsetDateTime.parse(written).toInstant() }.getOrNull() ?: return ""
    val seconds = (now.epochSecond - then.epochSecond).coerceAtLeast(0)
    val minutes = seconds / 60
    val hours = seconds / 3600
    val days = seconds / 86_400
    return when {
        seconds < 60 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days < 7 -> "${days}d ago"
        days / 7 < 5 -> "${days / 7}w ago"
        days / 30 < 12 -> "${days / 30}mo ago"
        else -> "${(days / 365).coerceAtLeast(1)}y ago"
    }
}

/**
 * The pin's comments and, where [onComment] is given and the person may, a field to write one.
 * The web's pictures of the writers and the links to their profiles are not here yet.
 */
@Composable
internal fun CommentList(
    comments: PinComments,
    onComment: ((String) -> Unit)?,
    onRemove: ((String) -> Unit)?,
    now: Instant = Instant.now(),
) {
    val shape = RoundedCornerShape(12.dp)
    val moderation = LocalModeration.current
    val writes = onComment != null && comments.canComment
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Comments", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        if (comments.shown.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            ) {
                for ((index, comment) in comments.shown.withIndex()) {
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    comment.author,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(commentAge(comment.written, now), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(comment.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (moderation != null && !comment.mine) {
                            IconButton(onClick = {
                                moderation.report(ReportTarget(ReportKind.Comment, comment.id, reportablePerson(comment.authorId, comment.author, viewerId = null)))
                            }) {
                                Icon(FlagIcon, contentDescription = "Report comment", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (onRemove != null && (comment.mine || comments.canModerate)) {
                            IconButton(onClick = { onRemove(comment.id) }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = if (comment.mine) "Delete your comment" else "Remove comment",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (writes) {
            var text by rememberSaveable { mutableStateOf("") }
            FormField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Write a comment…") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            FormButton(
                onClick = {
                    onComment?.invoke(text.trim())
                    text = ""
                },
                enabled = text.isNotBlank(),
            ) { Text("Post comment") }
        }
    }
}

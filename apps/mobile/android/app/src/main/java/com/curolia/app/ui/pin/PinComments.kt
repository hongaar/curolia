package com.curolia.app.ui.pin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.semantics.Role
import com.curolia.app.nav.gravatarOfHash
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
    /** The address of the writer's picture, when they have an account with one. */
    val picture: String? = null,
    /** The address of the writer's profile in the app, such as `/anna`, when they have one. */
    val profile: String? = null,
) {
    /** The writer's picture in the shape the screens draw photos in. */
    val portrait: PinPhoto? get() = picture?.let { PinPhoto(COMMENT_PICTURE + id, it) }
}

/** How the id of a writer's picture starts, which tells it from the pin's own photos. */
const val COMMENT_PICTURE = "writer-"

/** A pin's comments, for maps that have the Comments plugin on. */
data class PinComments(
    val shown: List<PinComment>,
    /** Whether the person may write a comment. */
    val canComment: Boolean,
    /** Whether the person may remove other people's comments, as the map's owner and editors may. */
    val canModerate: Boolean = false,
)

/** A comment's writer as their profile shows them. */
data class CommentWriter(val picture: String?, val profile: String?)

/**
 * The rows of `profiles` for the people who wrote comments, by their id: the stored picture or
 * else Gravatar's, and the profile's address (`CommentAuthorAvatar`, `commentAuthorProfileHref`).
 */
fun parseCommentWriters(json: String): Map<String, CommentWriter> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { rows.getJSONObject(it) }.associate { row ->
        fun text(name: String) = if (row.isNull(name)) null else row.optString(name).trim().ifEmpty { null }
        row.getString("id") to CommentWriter(
            picture = text("avatar_url") ?: text("gravatar_hash")?.let { gravatarOfHash(it, WRITER_PICTURE_PIXELS) },
            profile = text("slug")?.let { "/$it" },
        )
    }
}

/** The size Gravatar is asked for, twice the 28 dp the picture takes. */
private const val WRITER_PICTURE_PIXELS = 64

/** The rows of `pin_comments` for a pin, oldest first as they were read. */
fun parseComments(json: String, userId: String?, writers: Map<String, CommentWriter> = emptyMap()): List<PinComment> {
    val rows = JSONArray(json)
    return (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        val writer = if (row.isNull("author_user_id")) null else writers[row.optString("author_user_id")]
        PinComment(
            id = row.getString("id"),
            author = row.optString("author_display_name").trim().ifEmpty { "Traveler" },
            body = row.optString("body"),
            written = row.optString("created_at"),
            mine = userId != null && !row.isNull("author_user_id") && row.optString("author_user_id") == userId,
            picture = writer?.picture,
            profile = writer?.profile,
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
 * Each has its writer's picture, which with the name leads to their profile when they have one
 * (`PinCommentsSection` on the web).
 */
@Composable
internal fun CommentList(
    comments: PinComments,
    onComment: ((String) -> Unit)?,
    onRemove: ((String) -> Unit)?,
    now: Instant = Instant.now(),
    /** Opens a writer's profile, by its address. */
    onPerson: ((String) -> Unit)? = null,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit = { _, _, _ -> },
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
                    val toProfile = comment.profile?.let { path -> onPerson?.let { open -> { open(path) } } }
                    val opens = if (toProfile != null) Modifier.clickable(onClickLabel = "Open ${comment.author}'s profile", role = Role.Button, onClick = toProfile) else Modifier
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.padding(top = 2.dp).size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).then(opens),
                            contentAlignment = Alignment.Center,
                        ) {
                            // Stays in view when the address has no picture: Gravatar knows only some people.
                            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            comment.portrait?.let { photo(it, Modifier.fillMaxSize(), false) }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    comment.author,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f, fill = false).then(opens),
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

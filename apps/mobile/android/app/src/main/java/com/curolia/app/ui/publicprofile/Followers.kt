package com.curolia.app.ui.publicprofile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.nav.gravatarOfHash
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.map.ListSheet
import com.curolia.app.ui.map.UserMinusIcon
import org.json.JSONArray
import org.json.JSONObject

/** Someone in a list of followers, of people followed or of follow requests (`ProfileFollowListUser` on the web). */
data class FollowPerson(
    val id: String,
    /** Null when the person has no page to open. */
    val slug: String?,
    val name: String,
    val avatarUrl: String?,
    /** A private profile has no page for others, so its row leads nowhere. */
    val private: Boolean,
) {
    /** Where a tap on the row leads, if anywhere. */
    val path: String? get() = slug?.takeIf { !private }?.let { "/$it" }
}

/** The rows the database's follow list functions answer with, as `mapFollowListRow` on the web reads them. */
fun parseFollowPeople(json: String): List<FollowPerson> {
    val rows = JSONArray(json)
    fun JSONObject.word(name: String): String? = if (isNull(name)) null else optString(name).trim().ifEmpty { null }
    return (0 until rows.length()).map(rows::getJSONObject).map { row ->
        FollowPerson(
            id = row.getString("profile_id"),
            slug = row.word("slug"),
            name = row.word("display_name") ?: "Unknown",
            avatarUrl = row.word("avatar_url") ?: row.word("gravatar_hash")?.let { gravatarOfHash(it, 96) },
            private = row.optBoolean("is_private"),
        )
    }
}

/** The two lists behind the numbers on a person's page. */
enum class FollowKind(val title: String, val empty: String) {
    Followers("Followers", "No followers yet."),
    Following("Following", "Not following anyone yet."),
}

/**
 * Reads who follows whom and answers follow requests, with the database functions the web's
 * `profile-follow-stat-popover.tsx` calls, so change them together. Calls block.
 *
 * @param rpc Calls a database function by name and returns its answer.
 */
class FollowersSource(private val rpc: (name: String, arguments: JSONObject) -> String) {
    fun list(profileId: String, kind: FollowKind): List<FollowPerson> = parseFollowPeople(
        rpc(if (kind == FollowKind.Followers) "list_profile_followers" else "list_profile_following", JSONObject().put("p_profile_id", profileId)),
    )

    /** The people who asked to follow the signed-in person and wait for an answer. */
    fun requests(): List<FollowPerson> = parseFollowPeople(rpc("list_pending_follow_requests", JSONObject()))

    fun answer(followerId: String, approve: Boolean) {
        rpc(if (approve) "approve_follow_request" else "decline_follow_request", JSONObject().put("p_follower_id", followerId))
    }

    fun remove(followerId: String) {
        rpc("remove_follower", JSONObject().put("p_follower_id", followerId))
    }
}

/** What the open list shows. */
data class FollowList(
    val kind: FollowKind,
    /** Null while they are read. */
    val people: List<FollowPerson>? = null,
    val failed: Boolean = false,
    /** The person whose request or removal is on its way. */
    val busy: String? = null,
    /** Why the last answer or removal did not go through. */
    val problem: String? = null,
)

/**
 * The list of followers or of people followed, in a sheet, as the web's bottom sheet on a phone.
 * The profile's owner sees the follow requests above the followers, each with its two answers.
 *
 * @param requests The waiting follow requests; empty for everyone but the owner.
 * @param onRemove Takes a follower away; null where the person may not, so the rows get no button.
 */
@Composable
internal fun BoxScope.FollowSheet(
    list: FollowList,
    requests: List<FollowPerson>,
    count: Int,
    onAnswer: (person: FollowPerson, approve: Boolean) -> Unit,
    onRemove: ((FollowPerson) -> Unit)?,
    onOpen: (path: String) -> Unit,
    onClose: () -> Unit,
    picture: @Composable (url: String, modifier: Modifier) -> Unit,
) {
    val asked = if (list.kind == FollowKind.Followers) requests else emptyList()
    ListSheet(list.kind.title, onClose, maxHeight = 0.7f) {
        if (list.problem != null) {
            item { Line(list.problem, MaterialTheme.colorScheme.error) }
        }
        if (asked.isNotEmpty()) {
            item { Heading("Requests", asked.size) }
            items(asked, key = { "request-${it.id}" }) { person ->
                PersonRow(
                    person,
                    onOpen,
                    picture,
                    // Below the name, so that a long name stays readable beside two buttons.
                    below = {
                        FormButton(onClick = { onAnswer(person, true) }, enabled = list.busy != person.id, contentPadding = SmallButton) { Text("Approve") }
                        FormOutlinedButton(onClick = { onAnswer(person, false) }, enabled = list.busy != person.id) { Text("Decline") }
                    },
                )
            }
            item { Heading(list.kind.title, count) }
        }
        when {
            list.failed -> item { Line("Could not load ${list.kind.title.lowercase()}.") }
            list.people == null -> item { Line("Loading…") }
            list.people.isEmpty() -> item { Line(list.kind.empty) }
            else -> items(list.people, key = { it.id }) { person ->
                PersonRow(person, onOpen, picture) {
                    if (onRemove != null) {
                        IconButton(onClick = { onRemove(person) }, enabled = list.busy != person.id) {
                            Icon(UserMinusIcon, contentDescription = "Remove follower ${person.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

private val SmallButton = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

@Composable
private fun Heading(title: String, count: Int) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (count > 0) Text("%,d".format(count), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Line(text: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
}

/** One person: their picture over their first letter, their name, and what can be done with them at the end or [below]. */
@Composable
private fun PersonRow(
    person: FollowPerson,
    onOpen: (path: String) -> Unit,
    picture: @Composable (url: String, modifier: Modifier) -> Unit,
    below: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val path = person.path
    Column(Modifier.fillMaxWidth().then(if (path != null) Modifier.clickable(onClickLabel = "Open profile") { onOpen(path) } else Modifier)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 20.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                Text(person.name.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimary)
                // Gravatar answers with nothing for a person without a picture, which leaves the letter.
                if (person.avatarUrl != null) picture(person.avatarUrl, Modifier.size(36.dp).clip(CircleShape))
            }
            Text(
                person.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            actions()
        }
        if (below != null) {
            Row(Modifier.padding(start = 68.dp, end = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = below)
        }
    }
}

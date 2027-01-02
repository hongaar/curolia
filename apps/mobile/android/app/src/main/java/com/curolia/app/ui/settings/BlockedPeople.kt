package com.curolia.app.ui.settings

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.moderation.BlockedPerson
import com.curolia.app.ui.moderation.ModerationSource
import com.curolia.app.ui.signin.AskForAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** @param people Null while they are read. */
data class BlockedPeopleState(
    val people: List<BlockedPerson>? = null,
    val failed: Boolean = false,
    /** Whether the person answers reports, and so gets the way to them. */
    val admin: Boolean = false,
    val busy: Boolean = false,
    val problem: String? = null,
)

/** The people this person has blocked, with their data. Unblocking is the host's work, because it changes what every screen may show. */
@Composable
fun BlockedPeopleRoute(source: ModerationSource, onAsk: AskForAnswer, onReports: () -> Unit) {
    var state by remember { mutableStateOf(BlockedPeopleState()) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        val read = withContext(Dispatchers.IO) { runCatching { source.blocked() } }
        val admin = withContext(Dispatchers.IO) { runCatching { source.isAdmin() }.getOrDefault(false) }
        state = state.copy(people = read.getOrNull(), failed = read.isFailure, admin = admin, busy = false)
    }
    BlockedPeopleSection(
        state,
        onUnblock = { who ->
            state = state.copy(busy = true, problem = null)
            onAsk("unblockProfile", JSONObject().put("id", who.person.id)) { ok, problem ->
                if (ok) {
                    Log.i("CuroliaSettings", "Person unblocked")
                    attempt++
                } else {
                    state = state.copy(busy = false, problem = problem ?: "We couldn't unblock ${who.person.name}.")
                }
            }
        },
        onRetry = {
            state = state.copy(failed = false)
            attempt++
        },
        onReports = onReports,
        photo = { url, modifier -> AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier) },
    )
}

/** Android's version of `blocked-profiles-section.tsx` and `reports-link-section.tsx`. */
@Composable
fun BlockedPeopleSection(
    state: BlockedPeopleState,
    onUnblock: (BlockedPerson) -> Unit,
    onRetry: () -> Unit,
    onReports: () -> Unit,
    photo: @Composable (String, Modifier) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Section(
            "Blocked people",
            "You and the people you block don't see each other's profile, maps and comments. Block someone from the menu " +
                "on their profile or map.",
        ) {
            when {
                state.failed -> {
                    Hint("We couldn't load the people you blocked.")
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
                state.people == null -> Hint("Loading…")
                state.people.isEmpty() -> Hint("You haven't blocked anyone.")
                else -> for (who in state.people) BlockedRow(who, !state.busy, photo) { onUnblock(who) }
            }
            if (state.problem != null) Text(state.problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        if (state.admin) {
            Section("Reports", "Profiles, maps, pins and comments that people reported. Only admins see this.") {
                FormOutlinedButton(onClick = onReports) { Text("Open reports") }
            }
        }
    }
}

@Composable
private fun BlockedRow(who: BlockedPerson, enabled: Boolean, photo: @Composable (String, Modifier) -> Unit, onUnblock: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            // Stays in view when the address has no picture: Gravatar knows only some people.
            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            if (who.avatarUrl != null) photo(who.avatarUrl, Modifier.fillMaxSize())
        }
        Text(
            who.person.name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onUnblock, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Unblock ${who.person.name}" }) { Text("Unblock") }
    }
}

package com.curolia.app.ui.mapsettings

import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.data.RefusedException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** What the person can ask for that first wants an answer: a new owner's address, or a yes. */
enum class SharingQuestion { Transfer, Delete }

/** The half of the section where the outcome of a change is told: near the button that was used. */
enum class SharingPart { People, Visibility }

data class MapSharingState(
    /** Null until it is known, or when it could not be read ([failed]). */
    val sharing: MapSharing? = null,
    val failed: Boolean = false,
    val busy: Boolean = false,
    val inviteEmail: String = "",
    val inviteRole: MapRole = MapRole.Viewer,
    val notice: String? = null,
    val problem: String? = null,
    val told: SharingPart = SharingPart.People,
    val question: SharingQuestion? = null,
    val transferEmail: String = "",
)

/** What the sharing section can do. Every change is saved at once. */
class SharingActions(
    val onState: (MapSharingState) -> Unit = {},
    val onInvite: () -> Unit = {},
    val onCancelInvitation: (PendingInvitation) -> Unit = {},
    val onRole: (MapMember, MapRole) -> Unit = { _, _ -> },
    val onRemove: (MapMember) -> Unit = {},
    val onVisibility: (MapVisibility) -> Unit = {},
    val onShowOnProfile: (Boolean) -> Unit = {},
    val onCopyLink: () -> Unit = {},
    val onTransfer: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/**
 * Who a map is shared with, with its data. Changes go straight to the database; the web app then
 * hears that the map changed ([onAsk] `mapChanged`) or is gone (`mapDeleted`), after which it
 * opens another map.
 */
@Composable
fun MapSharingRoute(
    mapId: String,
    owner: Boolean,
    /** The address where others can open the map. */
    link: String,
    source: MapSharingSource,
    onAsk: (what: String, data: JSONObject, done: (Boolean) -> Unit) -> Unit,
) {
    var state by remember(mapId) { mutableStateOf(MapSharingState()) }
    var attempt by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(mapId, owner, attempt) {
        val read = withContext(Dispatchers.IO) { runCatching { source.sharing(mapId, owner) }.getOrNull() }
        state = state.copy(sharing = read ?: state.sharing, failed = read == null && state.sharing == null)
    }

    /** Does the work, then reads everything again, or says why it was refused. */
    fun change(done: String, part: SharingPart = SharingPart.People, mapChanged: Boolean = false, then: (MapSharingState) -> MapSharingState = { it }, work: () -> Unit) {
        if (state.busy) return
        state = state.copy(busy = true, notice = null, problem = null, told = part)
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(work) }
            val read = if (result.isSuccess) withContext(Dispatchers.IO) { runCatching { source.sharing(mapId, owner) }.getOrNull() } else null
            state = result.fold(
                onSuccess = {
                    Log.i("CuroliaMapSettings", done)
                    if (mapChanged) onAsk("mapChanged", JSONObject()) {}
                    then(state.copy(sharing = read ?: state.sharing, busy = false, notice = done))
                },
                onFailure = {
                    Log.w("CuroliaMapSettings", "Not done: $done", it)
                    state.copy(busy = false, problem = (it as? RefusedException)?.message ?: "That did not work. Try again.")
                },
            )
        }
    }

    MapSharingSection(
        state = state,
        owner = owner,
        link = link,
        photo = { url, modifier -> StoredPicture(url, modifier) },
        actions = SharingActions(
            onState = { state = it },
            onInvite = {
                val email = state.inviteEmail
                val role = state.inviteRole
                change("Invitation sent", then = { it.copy(inviteEmail = "") }) { source.invite(mapId, email, role) }
            },
            onCancelInvitation = { change("Invitation cancelled") { source.cancelInvitation(it.id) } },
            onRole = { member, role -> change("${member.name} is now a ${role.label.lowercase()}") { source.changeRole(mapId, member.id, role) } },
            onRemove = { change("${it.name} was removed from the map") { source.removeMember(mapId, it.id) } },
            onVisibility = { next ->
                if (next != state.sharing?.visibility) {
                    change("Map is now ${next.label.lowercase()}", SharingPart.Visibility, mapChanged = true) { source.setVisibility(mapId, next) }
                }
            },
            onShowOnProfile = { show ->
                change(if (show) "Visible to your followers" else "Hidden from your followers", SharingPart.Visibility, mapChanged = true) {
                    source.setShowOnProfile(mapId, show)
                }
            },
            onCopyLink = {
                copyText(context, "Curolia map", link)
                state = state.copy(notice = "Public link copied", problem = null, told = SharingPart.Visibility)
            },
            onTransfer = {
                val email = state.transferEmail
                change("Ownership transferred", mapChanged = true, then = { it.copy(question = null, transferEmail = "") }) {
                    source.transfer(mapId, email)
                }
            },
            onDelete = {
                if (!state.busy) {
                    state = state.copy(busy = true, notice = null, problem = null)
                    scope.launch {
                        withContext(Dispatchers.IO) { runCatching { source.delete(mapId) } }.fold(
                            onSuccess = {
                                Log.i("CuroliaMapSettings", "Map deleted")
                                // The web app goes to another map, which closes this screen.
                                onAsk("mapDeleted", JSONObject()) {}
                            },
                            onFailure = {
                                state = state.copy(busy = false, problem = (it as? RefusedException)?.message ?: "The map could not be deleted.")
                            },
                        )
                    }
                }
            },
            onRetry = { attempt++ },
        ),
    )
}

/** Android's version of `apps/web/src/components/map-collection/map-sharing-section.tsx`. */
@Composable
fun MapSharingSection(
    state: MapSharingState,
    owner: Boolean,
    link: String,
    /** Draws a member's photo; the section itself loads nothing. */
    photo: @Composable (url: String, Modifier) -> Unit,
    actions: SharingActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionTitle("Sharing")
            Hint(
                "Invite others by email. They must sign in with that email to accept. Connectors stay with each owner; " +
                    "transferring ownership clears all plugins for this map.",
            )
        }
        val sharing = state.sharing
        if (sharing == null) {
            if (state.failed) {
                Hint("Who the map is shared with could not be loaded.")
                TextButton(onClick = actions.onRetry) { Text("Try again") }
            } else {
                Hint("Loading…")
            }
            return@Column
        }

        Part("Members") {
            People(sharing.members) {
                Member(it, owner, !state.busy, photo, actions, onTransfer = {
                    actions.onState(state.copy(question = SharingQuestion.Transfer, notice = null, problem = null))
                })
            }
        }
        if (!owner) {
            Hint("Only the map owner can invite people or transfer ownership.")
            return@Column
        }
        if (sharing.invitations.isNotEmpty()) {
            Part("Pending invitations") {
                People(sharing.invitations) { invitation ->
                    PersonText(invitation.email, invitation.role.label, Modifier.weight(1f))
                    TextButton(
                        onClick = { actions.onCancelInvitation(invitation) },
                        enabled = !state.busy,
                        modifier = Modifier.semantics { contentDescription = "Cancel the invitation of ${invitation.email}" },
                    ) { Text("Cancel") }
                }
            }
        }
        InvitePart(state, actions)
        Outcome(state, SharingPart.People)
        VisibilityPart(state, sharing, link, actions)
        Outcome(state, SharingPart.Visibility)
        Panel(error = true) {
            Text("Delete map", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground)
            Hint("Permanently delete “${sharing.name}” and all of its pins. You cannot delete your only map.")
            FormButton(
                onClick = { actions.onState(state.copy(question = SharingQuestion.Delete, notice = null, problem = null)) },
                enabled = !state.busy,
                colors = dangerous(),
            ) { Text("Delete map…") }
        }
        when (state.question) {
            SharingQuestion.Transfer -> TransferQuestion(state, sharing.name, actions)
            SharingQuestion.Delete -> DeleteQuestion(state, sharing.name, actions)
            null -> Unit
        }
    }
}

/** What the last change came to; a question that is open shows it itself. */
@Composable
private fun Outcome(state: MapSharingState, part: SharingPart) {
    if (state.question != null || state.told != part) return
    state.problem?.let { Problem(it) }
    state.notice?.let { Notice(it) }
}

@Composable
private fun Member(
    member: MapMember,
    owner: Boolean,
    idle: Boolean,
    photo: @Composable (url: String, Modifier) -> Unit,
    actions: SharingActions,
    onTransfer: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (member.avatarUrl != null) {
                photo(member.avatarUrl, Modifier.fillMaxSize())
            } else {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
        PersonText(member.name, member.email, Modifier.weight(1f))
        val role = member.role.label
        // An owner hands the map over; anyone else gets another role or is taken off the map.
        when {
            !owner || (member.self && member.role != MapRole.Owner) -> Box(Modifier.padding(end = 12.dp)) { Hint(role) }
            member.role == MapRole.Owner -> Choices(role, "Role of ${member.name}", idle) { close ->
                DropdownMenuItem(text = { Text("Transfer ownership…") }, onClick = { close(onTransfer) })
            }
            else -> Choices(role, "Role of ${member.name}", idle) { close ->
                for (other in MapRole.given) {
                    DropdownMenuItem(text = { Text(other.label) }, onClick = { close { if (other != member.role) actions.onRole(member, other) } })
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Remove from map", color = MaterialTheme.colorScheme.error) },
                    onClick = { close { actions.onRemove(member) } },
                )
            }
        }
    }
}

@Composable
private fun InvitePart(state: MapSharingState, actions: SharingActions) {
    Part("Invite by email") {
        FormField(
            value = state.inviteEmail,
            onValueChange = { actions.onState(state.copy(inviteEmail = it)) },
            label = { Text("Email") },
            placeholder = { Text("friend@example.com") },
            singleLine = true,
            enabled = !state.busy,
            keyboardOptions = EMAIL_KEYBOARD,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Hint("Access")
            Choices(state.inviteRole.label, "Access", !state.busy) { close ->
                for (role in MapRole.given) {
                    DropdownMenuItem(text = { Text(role.label) }, onClick = { close { actions.onState(state.copy(inviteRole = role)) } })
                }
            }
            Box(Modifier.weight(1f))
            FormButton(onClick = actions.onInvite, enabled = !state.busy && state.inviteEmail.isNotBlank()) { Text("Send invite") }
        }
        Hint(
            "If they already have an account, they get an in-app notification. Pending invites work after they sign up " +
                "with the same email.",
        )
    }
}

@Composable
private fun VisibilityPart(state: MapSharingState, sharing: MapSharing, link: String, actions: SharingActions) {
    Part("Visibility") {
        for (choice in MapVisibility.entries) {
            val chosen = choice == sharing.visibility
            ChoiceCard(choice.label, choice.hint, chosen, !state.busy, onChoose = { actions.onVisibility(choice) })
            if (choice == MapVisibility.Unlisted && chosen) {
                Column(Modifier.padding(start = 12.dp)) {
                    Option("Visible to followers", sharing.showOnProfile, !state.busy, actions.onShowOnProfile)
                    Hint("Listed on your profile for your followers. To choose who can follow you, make your profile restricted.")
                }
            }
        }
        if (sharing.visibility != MapVisibility.Private) {
            if (sharing.privateProfile) {
                Panel {
                    Text(
                        "Public maps show your name",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Hint(
                        "Your profile is private, but anyone with a link to a public or unlisted map can open it without " +
                            "signing in. Your display name will be shown on the map.",
                    )
                }
            }
            FormField(
                value = link,
                onValueChange = {},
                label = { Text("Public link") },
                readOnly = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FormOutlinedButton(onClick = actions.onCopyLink) { Text("Copy link") }
        }
    }
}

@Composable
private fun TransferQuestion(state: MapSharingState, mapName: String, actions: SharingActions) {
    val close = { if (!state.busy) actions.onState(state.copy(question = null, transferEmail = "", problem = null)) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Transfer ownership") },
        text = {
            TransferForm(state, mapName) { actions.onState(state.copy(transferEmail = it, problem = null)) }
        },
        confirmButton = {
            TextButton(onClick = actions.onTransfer, enabled = !state.busy && state.transferEmail.isNotBlank()) { Text("Confirm transfer") }
        },
        dismissButton = { TextButton(onClick = close, enabled = !state.busy) { Text("Cancel") } },
    )
}

/** Apart from its dialog, which the screen pictures cannot show with a text field in it. */
@Composable
internal fun TransferForm(state: MapSharingState, mapName: String, onEmail: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Enter the new owner's email. They must have an account. You will become a contributor. All map " +
                "plugins and calendar feed links for “$mapName” will be removed. This cannot be undone from here.",
        )
        FormField(
            value = state.transferEmail,
            onValueChange = onEmail,
            label = { Text("New owner email") },
            placeholder = { Text("friend@example.com") },
            singleLine = true,
            enabled = !state.busy,
            keyboardOptions = EMAIL_KEYBOARD,
        )
        state.problem?.let { Problem(it) }
    }
}

@Composable
private fun DeleteQuestion(state: MapSharingState, mapName: String, actions: SharingActions) {
    val close = { if (!state.busy) actions.onState(state.copy(question = null, problem = null)) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Delete map?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("This removes “$mapName” and every pin on it. This cannot be undone.")
                state.problem?.let { Problem(it) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = actions.onDelete,
                enabled = !state.busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(if (state.busy) "Deleting…" else "Delete map") }
        },
        dismissButton = { TextButton(onClick = close, enabled = !state.busy) { Text("Cancel") } },
    )
}

/** A button with the choice that is made, which opens a menu with the others. */
@Composable
internal fun Choices(
    chosen: String,
    name: String,
    enabled: Boolean,
    items: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { open = true },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = "$name: $chosen" },
        ) {
            Text(chosen)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            items { then ->
                open = false
                then()
            }
        }
    }
}

/** People in a frame, one under the other. */
@Composable
private fun <T> People(people: List<T>, row: @Composable RowScope.(T) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)) {
        people.forEachIndexed { index, person ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { row(person) }
        }
    }
}

@Composable
private fun PersonText(name: String, detail: String?, modifier: Modifier) {
    Column(modifier) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Part(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName(title)
        content()
    }
}

/** Something to take care with. */
@Composable
private fun Panel(error: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color.copy(alpha = 0.06f))
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun dangerous() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.error,
    contentColor = MaterialTheme.colorScheme.onPrimary,
)

private val EMAIL_KEYBOARD = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Email,
)

package com.curolia.app.ui.publicprofile

import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormOutlinedButton
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.curolia.app.ui.map.SlidingSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.ui.moderation.ModerationMenu
import com.curolia.app.ui.moderation.Person
import com.curolia.app.ui.moderation.ReportKind
import com.curolia.app.ui.moderation.ReportTarget
import com.curolia.app.ui.signin.AskForAnswer
import com.curolia.app.ui.whatsnew.FeedMap
import com.curolia.app.ui.whatsnew.FeedMapCard
import java.time.Instant
import java.time.OffsetDateTime
import org.json.JSONObject

/** What the web app found at a profile's address. */
enum class ProfileKind { Ok, Blocked, Restricted, RestrictedSignedOut, Private, Missing, Failed }

/** A person's public page as the web app passes it (`public-profile-page.tsx`). */
data class PublicProfile(
    val kind: ProfileKind,
    /** The profile's id; null where the address shows no person. */
    val id: String? = null,
    val name: String = "",
    val bio: String? = null,
    val avatarUrl: String? = null,
    val owner: Boolean = false,
    /** Null when the person looking may not see who follows. */
    val followers: Int? = null,
    val following: Int? = null,
    /** "approved", "pending" or null: what the person looking is to this profile. */
    val follow: String? = null,
    /** Signed in and not the owner; others are sent to sign in. */
    val canFollow: Boolean = false,
    /** Following sends a request the owner approves. */
    val requiresApproval: Boolean = false,
    /** The owner of a restricted profile, who may take followers away. */
    val removeFollowers: Boolean = false,
    /** The address asks for the follow requests, as a notification about one does. */
    val openRequests: Boolean = false,
    val maps: List<FeedMap> = emptyList(),
    val loginPath: String = "/login",
)

fun parsePublicProfile(json: String): PublicProfile {
    val row = JSONObject(json)
    fun text(name: String): String? = if (row.isNull(name)) null else row.getString(name).trim().ifEmpty { null }
    val name = text("name") ?: ""
    val maps = row.optJSONArray("maps")
    return PublicProfile(
        kind = when (row.getString("kind")) {
            "ok" -> ProfileKind.Ok
            "blocked" -> ProfileKind.Blocked
            "restricted" -> ProfileKind.Restricted
            "restricted_signed_out" -> ProfileKind.RestrictedSignedOut
            "private" -> ProfileKind.Private
            "missing" -> ProfileKind.Missing
            else -> ProfileKind.Failed
        },
        id = text("id"),
        name = name,
        bio = text("bio"),
        avatarUrl = text("avatar"),
        owner = row.optBoolean("owner"),
        followers = if (row.isNull("followers")) null else row.getInt("followers"),
        following = if (row.isNull("following")) null else row.getInt("following"),
        follow = text("follow"),
        canFollow = row.optBoolean("canFollow"),
        requiresApproval = row.optBoolean("requiresApproval"),
        removeFollowers = row.optBoolean("removeFollowers"),
        openRequests = row.optBoolean("openRequests"),
        maps = (0 until (maps?.length() ?: 0)).map { maps!!.getJSONObject(it) }.map {
            FeedMap(
                id = it.getString("id"),
                name = it.getString("name"),
                description = if (it.isNull("description")) null else it.getString("description").trim().ifEmpty { null },
                coverUrl = if (it.isNull("cover")) null else it.getString("cover").ifEmpty { null },
                emoji = if (it.isNull("emoji")) null else it.getString("emoji"),
                updatedAt = OffsetDateTime.parse(it.getString("updated")).toInstant(),
                owner = name,
                pins = it.optInt("pins"),
                path = it.getString("path"),
            )
        },
        loginPath = text("login") ?: "/login",
    )
}

/** The words on the follow button, as on the web's `ProfileFollowButton`. */
fun followLabel(profile: PublicProfile): String = when {
    profile.canFollow && profile.follow == "approved" -> "Following"
    profile.canFollow && profile.follow == "pending" -> "Requested"
    profile.requiresApproval -> "Request to follow"
    else -> "Follow"
}

/**
 * The public profile with its work. Following and unfollowing are left to whoever shows the
 * screen; the lists of followers and the follow requests are read and answered here.
 */
@Composable
fun PublicProfileRoute(profile: PublicProfile, followers: FollowersSource, onAsk: AskForAnswer, onBack: () -> Unit, onNavigate: (path: String) -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    // The screen stays up when the address leads to another person, so what belongs to one person starts again with the next.
    var list by remember(profile.id) { mutableStateOf(if (profile.owner && profile.openRequests) FollowList(FollowKind.Followers) else null) }
    var requests by remember(profile.id) { mutableStateOf(emptyList<FollowPerson>()) }
    var reads by remember(profile.id) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val id = profile.id

    // The owner's requests are read with the page, for the dot on "Followers".
    LaunchedEffect(id, profile.owner, reads) {
        if (id != null && profile.owner) {
            withContext(Dispatchers.IO) { runCatching { followers.requests() } }.onSuccess { requests = it }
        }
    }
    val kind = list?.kind
    LaunchedEffect(id, kind, reads) {
        if (id == null || kind == null) return@LaunchedEffect
        val read = withContext(Dispatchers.IO) { runCatching { followers.list(id, kind) } }
        list = list?.takeIf { it.kind == kind }?.copy(people = read.getOrNull() ?: list?.people, failed = read.isFailure)
    }

    /** Answers a request or takes a follower away, then reads the lists and the page's numbers again. */
    fun change(person: FollowPerson, what: String, work: () -> Unit) {
        list = list?.copy(busy = person.id, problem = null)
        scope.launch {
            val done = withContext(Dispatchers.IO) { runCatching(work) }
            list = list?.copy(busy = null, problem = if (done.isFailure) "That did not work. Try again." else null)
            if (done.isSuccess) {
                Log.i("CuroliaPublicProfile", what)
                reads++
                onAsk("profileChanged", JSONObject()) { _, _ -> }
            }
        }
    }

    PublicProfileScreen(
        profile = profile,
        now = Instant.now(),
        busy = busy,
        problem = problem,
        list = list,
        requests = requests,
        onList = { list = it?.let(::FollowList) },
        onAnswer = { person, approve -> change(person, if (approve) "Request approved" else "Request declined") { followers.answer(person.id, approve) } },
        onRemove = { person -> change(person, "Follower removed") { followers.remove(person.id) } },
        onFollow = {
            if (!profile.canFollow) {
                onNavigate(profile.loginPath)
            } else {
                busy = true
                problem = null
                onAsk("toggleFollow", JSONObject()) { ok, message ->
                    busy = false
                    if (ok) Log.i("CuroliaPublicProfile", "Follow changed") else problem = message ?: "That did not work. Try again."
                }
            }
        },
        onUnblock = {
            busy = true
            problem = null
            onAsk("unblockProfile", JSONObject().put("id", profile.id)) { ok, message ->
                busy = false
                if (!ok) problem = message ?: "We couldn't unblock ${profile.name}."
            }
        },
        onBack = onBack,
        onNavigate = onNavigate,
        picture = { url, modifier ->
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
        },
    )
}

/**
 * Android's version of `apps/web/src/pages/public-profile-page.tsx`.
 *
 * @param list The list of followers or of people followed that is open, if any.
 * @param requests The follow requests that wait for the owner's answer.
 * @param onList Opens one of the two lists, or closes the open one with null.
 * @param picture Draws a picture from its address; a slot, so the screen's pictures need no network.
 */
@Composable
fun PublicProfileScreen(
    profile: PublicProfile,
    now: Instant,
    busy: Boolean,
    problem: String?,
    list: FollowList?,
    requests: List<FollowPerson>,
    onList: (FollowKind?) -> Unit,
    onAnswer: (person: FollowPerson, approve: Boolean) -> Unit,
    onRemove: (FollowPerson) -> Unit,
    onFollow: () -> Unit,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
    picture: @Composable (url: String, modifier: Modifier) -> Unit,
    onUnblock: () -> Unit = {},
) {
    // Android's back button closes the open list before it leaves the page.
    BackHandler(enabled = list != null) { onList(null) }
    Box(Modifier.fillMaxSize()) {
        Page(profile, now, busy, problem, waiting = requests.isNotEmpty(), onList, onFollow, onBack, onNavigate, picture, onUnblock)
        SlidingSheet(list) { open ->
            FollowSheet(
                list = open,
                requests = requests,
                count = profile.followers ?: 0,
                onAnswer = onAnswer,
                onRemove = onRemove.takeIf { profile.removeFollowers && open.kind == FollowKind.Followers },
                onOpen = { path ->
                    onList(null)
                    onNavigate(path)
                },
                onClose = { onList(null) },
                picture = picture,
            )
        }
    }
}

@Composable
private fun Page(
    profile: PublicProfile,
    now: Instant,
    busy: Boolean,
    problem: String?,
    /** Follow requests wait for an answer, which puts a dot on "Followers". */
    waiting: Boolean,
    onList: (FollowKind?) -> Unit,
    onFollow: () -> Unit,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
    picture: @Composable (url: String, modifier: Modifier) -> Unit,
    onUnblock: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            if (profile.id != null && !profile.owner && (profile.kind == ProfileKind.Ok || profile.kind == ProfileKind.Restricted)) {
                val person = Person(profile.id, profile.name)
                ModerationMenu(ReportTarget(ReportKind.Profile, profile.id, person), person)
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (profile.kind) {
                ProfileKind.Failed -> item { Note("Could not load this profile.") }
                ProfileKind.Missing -> item {
                    Notice("Profile not found", "This profile does not exist or the URL may be incorrect.")
                }
                ProfileKind.Private -> item {
                    Notice("Private profile", "This profile is not public. Sign in as the owner to view it.")
                }
                ProfileKind.Blocked -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Notice("You blocked ${profile.name}", "You don't see each other's profile, maps and comments.")
                        FormOutlinedButton(onClick = onUnblock, enabled = !busy) { Text("Unblock") }
                        if (problem != null) Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
                ProfileKind.RestrictedSignedOut -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Notice("Restricted profile", "Sign in to see who this is and request to follow them.")
                        FormButton(onClick = { onNavigate(profile.loginPath) }) { Text("Sign in") }
                    }
                }
                ProfileKind.Restricted -> {
                    item { Identity(profile, picture) }
                    item { FollowButton(profile.copy(requiresApproval = true), busy, problem, onFollow) }
                    item {
                        Note(
                            if (profile.follow == "pending") {
                                "Your follow request is pending. Maps are visible once it's approved."
                            } else {
                                "This profile is restricted. Maps are only visible to approved followers."
                            },
                        )
                    }
                }
                ProfileKind.Ok -> {
                    item { Identity(profile, picture) }
                    if (profile.followers != null && profile.following != null) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Stat(profile.followers, "Followers", dot = waiting) { onList(FollowKind.Followers) }
                                Stat(profile.following, "Following") { onList(FollowKind.Following) }
                            }
                        }
                    }
                    item {
                        if (profile.owner) {
                            FormOutlinedButton(onClick = { onNavigate("/profile") }) { Text("Edit profile") }
                        } else {
                            FollowButton(profile, busy, problem, onFollow)
                        }
                    }
                    if (profile.maps.isEmpty()) {
                        item { Note("No maps to show yet.") }
                    }
                    items(profile.maps, key = { it.id }) { map ->
                        FeedMapCard(map, now, picture, showOwner = false, onClick = { onNavigate(map.path) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Identity(profile: PublicProfile, picture: @Composable (String, Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(72.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                profile.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimary,
            )
            // Gravatar answers with nothing for a person without a picture, which leaves the letter.
            if (profile.avatarUrl != null) picture(profile.avatarUrl, Modifier.size(72.dp).clip(CircleShape))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                profile.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (profile.bio != null) {
                Text(profile.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A number that opens its list, with a dot while follow requests wait (`ProfileOverviewStatButton` on the web). */
@Composable
private fun Stat(value: Int, label: String, dot: Boolean = false, onClick: () -> Unit) {
    val number = "%,d".format(value)
    Column(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClickLabel = "Show ${label.lowercase()}", onClick = onClick)
            .clearAndSetSemantics { contentDescription = if (dot) "$label: $number, pending follow requests" else "$label: $number" }
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(number, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            if (dot) Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FollowButton(profile: PublicProfile, busy: Boolean, problem: String?, onFollow: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val label = followLabel(profile)
        if (profile.canFollow && profile.follow != null) {
            FormOutlinedButton(onClick = onFollow, enabled = !busy) { Text(label) }
        } else {
            FormButton(onClick = onFollow, enabled = !busy) { Text(label) }
        }
        if (problem != null) {
            Text(problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Notice(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        Note(text)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

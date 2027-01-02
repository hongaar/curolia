package com.curolia.app.ui.whatsnew

import java.time.LocalDate
import com.curolia.app.ui.edit.readPicked
import com.curolia.app.ui.edit.fitPicture
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.curolia.app.ui.notifications.timeAgo
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.activity.compose.BackHandler
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.form.askBeforeLeaving
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface WhatsNewState {
    data object Loading : WhatsNewState
    data object Failed : WhatsNewState
    /** @property editing the line of news an admin is writing or changing, which takes the screen. */
    data class Loaded(val feed: Feed, val editing: NewsDraft? = null) : WhatsNewState
}

/** The What's new screen with its data. */
@Composable
fun WhatsNewRoute(source: WhatsNewSource, onBack: () -> Unit, onNavigate: (path: String) -> Unit) {
    var state by remember { mutableStateOf<WhatsNewState>(WhatsNewState.Loading) }
    var attempt by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun editing() = (state as? WhatsNewState.Loaded)?.editing
    fun edit(draft: NewsDraft?) {
        (state as? WhatsNewState.Loaded)?.let { state = it.copy(editing = draft) }
    }

    /** Saves or deletes the line that is open, then reads the feed again. */
    fun finish(work: suspend () -> Unit, done: String, failed: String) {
        val draft = editing() ?: return
        edit(draft.copy(work = true, problem = null))
        scope.launch {
            val worked = withContext(Dispatchers.IO) { runCatching { work() }.isSuccess }
            if (worked) {
                Toast.makeText(context, done, Toast.LENGTH_SHORT).show()
                attempt++
            } else {
                editing()?.let { edit(it.copy(work = false, problem = failed)) }
            }
        }
    }

    // Android's own photo picker, which needs no permission to read the photo that is chosen.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val draft = editing()
        if (uri == null || draft == null) return@rememberLauncherForActivityResult
        edit(draft.copy(work = true, problem = null))
        scope.launch {
            val address = withContext(Dispatchers.IO) {
                val picked = readPicked(context, uri) ?: return@withContext null
                val photo = fitPicture(context, picked, MAX_NEWS_IMAGE_SIDE) ?: return@withContext null
                runCatching { source.uploadNewsImage(photo) }.getOrNull()
            }
            editing()?.let {
                edit(if (address != null) it.copy(imageUrl = address, work = false) else it.copy(work = false, problem = "Could not upload the image."))
            }
        }
    }

    LaunchedEffect(attempt) {
        state = WhatsNewState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { WhatsNewState.Loaded(source.feed()) }.getOrDefault(WhatsNewState.Failed)
        }
    }

    WhatsNewScreen(
        state = state,
        now = Instant.now(),
        onBack = onBack,
        onRetry = { attempt++ },
        onViewAllNews = {
            scope.launch {
                val news = withContext(Dispatchers.IO) { runCatching { source.allNews() }.getOrNull() }
                val shown = state
                if (news == null) {
                    Toast.makeText(context, "Could not load older news.", Toast.LENGTH_SHORT).show()
                } else if (shown is WhatsNewState.Loaded) {
                    state = WhatsNewState.Loaded(shown.feed.copy(news = news, canViewAllNews = false))
                }
            }
        },
        onNavigate = onNavigate,
        onEditNews = { entry -> edit(newsDraft(entry, LocalDate.now())) },
        editing = NewsEditing(
            onDraft = ::edit,
            onPickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onSave = { editing()?.let { draft -> finish({ source.saveNews(draft) }, if (draft.id != null) "Entry updated" else "Entry added", "Could not save the entry.") } },
            onDelete = { editing()?.id?.let { id -> finish({ source.deleteNews(id) }, "Entry deleted", "Could not delete the entry.") } },
            onClose = { edit(null) },
        ),
        picture = { url, modifier ->
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
        },
    )
}

/**
 * Android's version of `apps/web/src/pages/whats-new-page.tsx`: who is signed in, the app's own
 * news and the recently updated public maps, in one column.
 *
 * @param picture Draws a picture from its address; a slot, so the screen's pictures need no network.
 */
@Composable
fun WhatsNewScreen(
    state: WhatsNewState,
    now: Instant,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onViewAllNews: () -> Unit,
    onNavigate: (path: String) -> Unit,
    picture: @Composable (url: String, modifier: Modifier) -> Unit,
    /** An admin adds a line of news (null) or changes one. */
    onEditNews: (NewsEntry?) -> Unit = {},
    editing: NewsEditing = NewsEditing({}, {}, {}, {}, {}),
) {
    val draft = (state as? WhatsNewState.Loaded)?.editing
    // What the form for news held when it opened.
    val first = remember(draft != null, draft?.id) { draft }
    BackHandler(enabled = draft != null && LocalScreenInFront.current, onBack = editing.onClose)
    val unsaved = draft != null && first != null && (draft.day != first.day || draft.text != first.text || draft.imageUrl != first.imageUrl)
    val leave = askBeforeLeaving(unsaved, editing.onClose)
    val closeNews = { leave(editing.onClose) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        IconButton(onClick = if (draft != null) closeNews else onBack, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
        }
        when {
            draft != null -> NewsEditor(draft, editing, closeNews, picture)
            state is WhatsNewState.Loading -> Note("Loading what's new")
            state is WhatsNewState.Failed -> Column {
                Note("Could not load your feed.")
                TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
            }
            state is WhatsNewState.Loaded -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val feed = state.feed
                if (feed.person != null) {
                    item(key = "person") { PersonRow(feed.person, onClick = { onNavigate(feed.person.path) }) }
                }
                item(key = "news") {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.weight(1f)) { Heading("What's new") }
                        if (feed.admin) {
                            IconButton(onClick = { onEditNews(null) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.Add, contentDescription = "Add changelog entry", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (feed.news.isEmpty()) {
                    item(key = "no-news") { Note("No updates yet.", padded = false) }
                } else {
                    item(key = "news-list") { News(feed.news, picture, onEditNews.takeIf { feed.admin }) }
                }
                if (feed.canViewAllNews) {
                    item(key = "all-news") { TextButton(onClick = onViewAllNews) { Text("View all") } }
                }
                item(key = "maps") { Heading("Recently updated maps") }
                if (feed.maps.isEmpty()) {
                    item(key = "no-maps") {
                        Note("Follow public profiles or explore public maps to fill this feed.", padded = false)
                    }
                }
                items(feed.maps, key = { it.id }) { map -> FeedMapCard(map, now, picture, onClick = { onNavigate(map.path) }) }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun Note(text: String, padded: Boolean = true) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = if (padded) Modifier.padding(16.dp) else Modifier,
    )
}

@Composable
private fun Modifier.card(): Modifier {
    val shape = RoundedCornerShape(12.dp)
    return fillMaxWidth()
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}

@Composable
private fun PersonRow(person: FeedPerson, onClick: () -> Unit) {
    Row(
        Modifier.card().clickable(onClick = onClick).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                person.name.trimStart('@').take(1).uppercase(),
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                "Signed in as ${person.name}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text("View my profile", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun News(entries: List<NewsEntry>, picture: @Composable (String, Modifier) -> Unit, onEdit: ((NewsEntry) -> Unit)?) {
    val dates = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Column(Modifier.card().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        entries.forEach { entry ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.date.format(dates),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (onEdit != null) {
                        IconButton(onClick = { onEdit(entry) }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit changelog entry",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Text(entry.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                if (entry.imageUrl != null) {
                    picture(
                        entry.imageUrl,
                        Modifier.padding(top = 4.dp).fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)),
                    )
                }
            }
        }
    }
}

/** A map as a card: cover, icon, name, description and a line with its pins and last change. */
@Composable
internal fun FeedMapCard(
    map: FeedMap,
    now: Instant,
    picture: @Composable (String, Modifier) -> Unit,
    showOwner: Boolean = true,
    onClick: () -> Unit,
) {
    Column(Modifier.card().clickable(onClick = onClick)) {
        if (map.coverUrl != null) {
            picture(map.coverUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(map.emoji ?: "🗺️", fontSize = 20.sp)
                Text(
                    map.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (map.description != null) {
                Text(
                    map.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                (if (showOwner) "${map.owner} · " else "") + "${pinCount(map.pins)} · Updated ${timeAgo(map.updatedAt, now)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

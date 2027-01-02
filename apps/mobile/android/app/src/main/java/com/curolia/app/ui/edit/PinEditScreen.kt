package com.curolia.app.ui.edit

import com.curolia.app.ui.form.FieldName
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormField
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.Hint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import com.curolia.app.ui.pin.PinPhoto
import androidx.activity.compose.BackHandler
import com.curolia.app.data.Changes
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.map.LngLat
import com.curolia.app.ui.map.SlidingSheet
import com.curolia.app.ui.map.mapStyle
import com.curolia.app.ui.mapsettings.MAX_COVER_SIDE
import org.json.JSONObject
import com.curolia.app.ui.map.FormSheets
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.SheetForm
import com.curolia.app.ui.map.TAG_FAILED
import com.curolia.app.ui.tags.TagDraft
import com.curolia.app.ui.tags.TagSource
import com.curolia.app.ui.tags.save
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.curolia.app.ui.theme.AppAppearance

sealed interface PinEditState {
    data object Loading : PinEditState
    data object Failed : PinEditState

    /**
     * [saving] while the draft is on its way and [deleting] while the pin is being removed;
     * [problem] is why that could not be done.
     */
    data class Editing(
        val tags: List<PinTag>,
        val draft: PinDraft,
        /** Where the pin is. */
        val at: LngLat = LngLat(0.0, 0.0),
        /** What that place is called. */
        val place: PinPlace = PinPlace(),
        /** Only a map's owner can change the map's cover. */
        val ownsMap: Boolean = false,
        val saving: Boolean = false,
        val deleting: Boolean = false,
        /** The map to choose a new place on is open, and [moving] while the pin goes there. */
        val placing: Boolean = false,
        val moving: Boolean = false,
        val problem: String? = null,
        /** The pin's links, the address typed for a new one, and [linking] while one is added or removed. */
        val links: PinLinks = PinLinks(),
        val linkDraft: String = "",
        val linking: Boolean = false,
        val linkProblem: String? = null,
        /** The pin's photos; [photoWork] says what is being done to them, as the person reads it. */
        val photos: PinPhotos = PinPhotos(),
        val photoWork: String? = null,
        val photoProblem: String? = null,
    ) : PinEditState {
        /** Nothing can be changed while the pin is on its way to the database. */
        val busy get() = saving || deleting || moving || linking || photoWork != null
    }
}

/** The screen that changes a pin, with its data. */
@Composable
fun PinEditRoute(
    id: String,
    /** Where to go once the pin is deleted: its map. */
    mapPath: String,
    /** The look of the pin's map, for the map a new place is chosen on. */
    style: String,
    ownsMap: Boolean,
    /** Leaves work to the web app, here naming the place a pin moves to. */
    onAsk: (what: String, data: JSONObject, done: (Boolean) -> Unit) -> Unit,
    source: PinEditSource,
    /** Adds a tag to the pin's map, for "New tag…". */
    tagSource: TagSource? = null,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var tagForm by remember(id) { mutableStateOf<SheetForm.Tag?>(null) }
    var state by remember(id) { mutableStateOf<PinEditState>(PinEditState.Loading) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    var mapId by remember(id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    /** Asks for the address of a pin whose place is not known, as the web form does. */
    suspend fun findPlace() {
        val editing = state as? PinEditState.Editing ?: return
        if (knowsPlace(editing.place.geocode, editing.at)) return
        state = editing.copy(place = editing.place.copy(looking = true))
        val found = withContext(Dispatchers.IO) { runCatching { source.lookUp(editing.at, editing.place) }.getOrDefault(editing.place) }
        // Not when the pin was moved meanwhile.
        (state as? PinEditState.Editing)?.takeIf { it.at == editing.at }?.let { state = it.copy(place = found) }
    }

    LaunchedEffect(id, attempt) {
        state = PinEditState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching {
                source.load(id)?.let {
                    mapId = it.mapId
                    PinEditState.Editing(it.tags, it.draft, it.at, it.place, ownsMap, links = it.links, photos = it.photos)
                } ?: PinEditState.Failed
            }.getOrDefault(PinEditState.Failed)
        }
        findPlace()
    }

    /** Reads the photos again after they changed, and says what did not work. */
    suspend fun photosChanged(problem: String?) {
        val photos = mapId?.let { map -> withContext(Dispatchers.IO) { runCatching { source.photos(map, id) }.getOrNull() } }
        Changes.pinsChanged()
        (state as? PinEditState.Editing)?.let {
            state = it.copy(photos = photos ?: it.photos, photoWork = null, photoProblem = problem)
        }
    }

    // Android's own photo picker, which needs no permission to read the photos that are chosen.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MOST_PHOTOS_AT_ONCE)) { chosen ->
        val editing = state as? PinEditState.Editing
        val map = mapId
        if (chosen.isEmpty() || editing == null || map == null) return@rememberLauncherForActivityResult
        scope.launch {
            var failed = 0
            // One by one, as on the web, so that they keep the order they were chosen in.
            chosen.forEachIndexed { index, uri ->
                (state as? PinEditState.Editing)?.let {
                    val work = if (chosen.size == 1) "Uploading…" else "Uploading ${index + 1} of ${chosen.size}…"
                    state = it.copy(photoWork = work, photoProblem = null)
                }
                val added = withContext(Dispatchers.IO) {
                    runCatching {
                        val picked = readPicked(context, uri) ?: error("The photo cannot be read")
                        source.addPhoto(map, id, picked, editing.photos.nextOrder + index)
                    }.isSuccess
                }
                if (added) Log.i("CuroliaEdit", "Photo added") else failed += 1
            }
            photosChanged(
                when (failed) {
                    0 -> null
                    1 -> "Could not upload a photo. Please try again."
                    else -> "Could not upload $failed photos. Please try again."
                },
            )
        }
    }

    /** Does [work] to the photos, for which the form waits, and reads them again. */
    fun changePhotos(doing: String, done: String, failed: String, photos: (PinPhotos) -> PinPhotos = { it }, work: suspend () -> Unit) {
        val before = (state as? PinEditState.Editing)?.takeIf { !it.busy } ?: return
        state = before.copy(photos = photos(before.photos), photoWork = doing, photoProblem = null)
        scope.launch {
            val saved = withContext(Dispatchers.IO) { runCatching { work() } }
            if (saved.isSuccess) {
                Log.i("CuroliaEdit", done)
            } else {
                Log.w("CuroliaEdit", failed, saved.exceptionOrNull())
                (state as? PinEditState.Editing)?.let { state = it.copy(photos = before.photos) }
            }
            photosChanged(if (saved.isSuccess) null else failed)
        }
    }

    val photoActions = PhotoActions(
        onAdd = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemove = { photo ->
            mapId?.let { map ->
                changePhotos("Removing…", "Photo removed", "Could not remove the photo.") {
                    val wasMapCover = source.removePhoto(map, photo)
                    // The map's own cover is a copy of the photo, which has to go too.
                    if (wasMapCover) withContext(Dispatchers.Main) { onAsk("removeMapCover", JSONObject()) {} }
                }
            }
        },
        onCover = { photo ->
            changePhotos("Saving…", "Cover chosen", "Could not set the pin cover.") { source.setCover(id, photo?.photo?.id) }
        },
        onMapCover = { photo ->
            mapId?.let { map ->
                changePhotos("Saving…", "Map cover chosen", "Could not set map cover photo.") {
                    val picture = fitPicture(context, source.readPhoto(photo), MAX_COVER_SIDE) ?: error("The photo cannot be read")
                    source.mapCovers.set(map, picture, photo.photo.id)
                    withContext(Dispatchers.Main) { onAsk("mapChanged", JSONObject()) {} }
                }
            }
        },
        onOrder = { ids ->
            val hidden = (state as? PinEditState.Editing)?.photos?.hidden.orEmpty()
            changePhotos("Saving…", "Photos reordered", "Could not reorder photos.", { it.inOrder(ids) }) { source.setOrder(ids + hidden) }
        },
    )

    val dark = AppAppearance.dark()

    /** Reads the links again after one was added or removed, or says that it did not work. */
    fun linksChanged(worked: Boolean, problem: String) {
        scope.launch {
            val links = if (worked) withContext(Dispatchers.IO) { runCatching { source.links(id) }.getOrNull() } else null
            val now = state as? PinEditState.Editing ?: return@launch
            state = if (links != null) {
                Changes.pinsChanged()
                now.copy(links = links, linking = false, linkDraft = if (now.linkDraft.isBlank()) "" else now.linkDraft)
            } else {
                now.copy(linking = false, linkProblem = problem)
            }
        }
    }

    PinEditScreen(
        tagForm = tagForm,
        onTagForm = { tagForm = it },
        // As on the web: the new tag is put on the pin at once.
        onSaveTag = { draft, done ->
            val map = mapId
            if (map == null || tagSource == null) {
                done(TAG_FAILED)
            } else {
                scope.launch {
                    val added = withContext(Dispatchers.IO) { runCatching { tagSource.save(map, null, draft) to tagSource.tags(map) }.getOrNull() }
                    if (added != null) {
                        Log.i("CuroliaTags", "Tag added")
                        (state as? PinEditState.Editing)?.let { state = it.copy(tags = added.second, draft = it.draft.copy(tagIds = it.draft.tagIds + added.first)) }
                    }
                    done(TAG_FAILED.takeIf { added == null })
                }
            }
        },
        state = state,
        photo = { photo, modifier -> AsyncImage(model = photo.url, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier) },
        photoActions = photoActions,
        onLinkDraft = { text -> (state as? PinEditState.Editing)?.let { state = it.copy(linkDraft = text, linkProblem = null) } },
        onAddLink = {
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            val url = editing.linkDraft.trim()
            if (url.isEmpty()) return@PinEditScreen
            state = editing.copy(linking = true, linkProblem = null)
            onAsk("addLink", JSONObject().put("url", url).put("order", editing.links.nextOrder)) { added ->
                (state as? PinEditState.Editing)?.let { if (added) state = it.copy(linkDraft = "") }
                linksChanged(added, "Could not add link. Check the address.")
            }
        },
        onRemoveLink = { linkId ->
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            state = editing.copy(linking = true, linkProblem = null)
            scope.launch {
                val removed = withContext(Dispatchers.IO) { runCatching { source.removeLink(linkId) }.isSuccess }
                linksChanged(removed, "Could not remove link.")
            }
        },
        placeMap = { start, onCenter -> PlaceMapView(mapStyle(style, dark), start, onCenter, Modifier.fillMaxSize()) },
        onPlacing = { open -> (state as? PinEditState.Editing)?.let { state = it.copy(placing = open, problem = null) } },
        onMove = { to ->
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            state = editing.copy(moving = true, problem = null)
            onAsk("movePin", JSONObject().put("lat", to.lat).put("lng", to.lng)) { moved ->
                val now = state as? PinEditState.Editing ?: return@onAsk
                if (moved) {
                    Log.i("CuroliaEdit", "Pin moved")
                    Changes.pinsChanged()
                    state = now.copy(at = to, place = PinPlace(looking = true), placing = false, moving = false)
                    scope.launch {
                        val place = withContext(Dispatchers.IO) { runCatching { source.place(id) }.getOrNull() } ?: PinPlace()
                        (state as? PinEditState.Editing)?.takeIf { it.at == to }?.let { state = it.copy(place = place) }
                        findPlace()
                    }
                } else {
                    state = now.copy(moving = false, problem = "Could not move the pin.")
                }
            }
        },
        onDraft = { draft -> (state as? PinEditState.Editing)?.let { state = it.copy(draft = draft, problem = null) } },
        onBack = onBack,
        onRetry = { attempt++ },
        onPlaceName = { pattern -> (state as? PinEditState.Editing)?.let { state = it.copy(place = it.place.copy(pattern = pattern)) } },
        onDelete = {
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            state = editing.copy(deleting = true, problem = null)
            scope.launch {
                val deleted = withContext(Dispatchers.IO) { runCatching { source.delete(id) }.isSuccess }
                if (deleted) {
                    Changes.pinsChanged()
                    onNavigate(mapPath)
                } else {
                    state = editing.copy(deleting = false, problem = "Could not delete this pin.")
                }
            }
        },
        onSave = {
            val editing = state as? PinEditState.Editing ?: return@PinEditScreen
            val problem = draftProblem(editing.draft)
            if (problem != null) {
                state = editing.copy(problem = problem)
                return@PinEditScreen
            }
            state = editing.copy(saving = true, problem = null)
            scope.launch {
                val saved = withContext(Dispatchers.IO) { runCatching { source.save(id, editing.draft, editing.place) }.isSuccess }
                if (saved) {
                    Changes.pinsChanged()
                    onBack()
                } else {
                    state = editing.copy(saving = false, problem = "Could not save pin.")
                }
            }
        },
    )
}

/**
 * Android's version of the pin form in `apps/web/src/components/pins/pin-form-dialog.tsx`, for
 * a pin that exists: its title, days, text, tags, photos and links, moving it, how its place is
 * named, and deleting it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinEditScreen(
    state: PinEditState,
    /** Draws a photo cut to fill its place; the screen itself loads nothing. */
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    photoActions: PhotoActions,
    /** Draws the map a new place is chosen on, starting at a spot and telling where its middle is. */
    placeMap: @Composable (start: LngLat, onCenter: (LngLat) -> Unit) -> Unit,
    onPlacing: (open: Boolean) -> Unit,
    onMove: (to: LngLat) -> Unit,
    onLinkDraft: (String) -> Unit,
    onAddLink: () -> Unit,
    onRemoveLink: (id: String) -> Unit,
    onDraft: (PinDraft) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    /** The pattern of the place's name that was chosen. */
    onPlaceName: (pattern: String) -> Unit,
    onDelete: () -> Unit,
    onSave: () -> Unit,
    /** The form for a new tag, which "New tag…" opens; [onSaveTag] adds the tag and tells why it failed, or null. */
    tagForm: SheetForm.Tag? = null,
    onTagForm: (SheetForm.Tag?) -> Unit = {},
    onSaveTag: (draft: TagDraft, done: (String?) -> Unit) -> Unit = { _, done -> done(null) },
) {
    var confirming by remember { mutableStateOf(false) }
    // The photo whose menu is open, by its id.
    var photoMenu by remember { mutableStateOf<String?>(null) }
    if (state is PinEditState.Editing && state.placing) {
        PlacePicker(state, placeMap, onBack = { onPlacing(false) }, onMove = onMove)
        return
    }
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                "Edit pin",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (state is PinEditState.Editing) {
                TextButton(onClick = onSave, enabled = !state.busy) { Text(if (state.saving) "Saving…" else "Save") }
            }
        }
        when (state) {
            PinEditState.Loading -> Message("Loading…")
            PinEditState.Failed -> Column {
                Message("This pin could not be loaded.")
                TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
            }
            is PinEditState.Editing -> {
                val draft = state.draft
                val scroll = rememberScrollState()
                var viewport by remember { mutableStateOf<Rect?>(null) }
                Column(
                    Modifier.onGloballyPositioned { viewport = it.boundsInWindow() }.verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.problem != null) {
                        Text(state.problem, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    }
                    FormField(
                        value = draft.title,
                        onValueChange = { onDraft(draft.copy(title = it)) },
                        label = { Text("Title") },
                        singleLine = true,
                        enabled = !state.busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // In the order of the web's form, so that a field is in the same place on both.
                    FormField(
                        value = draft.description,
                        onValueChange = { onDraft(draft.copy(description = it)) },
                        label = { Text("Description") },
                        supportingText = { Text("Markdown: **bold**, *italic*, lists and links.") },
                        enabled = !state.busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                    )
                    PlaceNameField(state.place, enabled = !state.busy, onPlaceName)
                    MoreRow("Move pin", "Choose another place on the map.", enabled = !state.busy) { onPlacing(true) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayField("Start date", draft.date, { onDraft(draft.copy(date = it)) }, Modifier.weight(1f))
                        DayField("End date", draft.endDate, { onDraft(draft.copy(endDate = it)) }, Modifier.weight(1f))
                    }
                    PhotosEditor(state, photo, photoActions, scroll, viewport = { viewport }, onMenu = { photoMenu = it })
                    LinksEditor(state, onLinkDraft, onAddLink, onRemoveLink)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FieldName("Tags")
                        if (state.tags.isEmpty()) Hint("No tags yet.")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (tag in state.tags) {
                                val chosen = tag.id in draft.tagIds
                                TagChoice(tag, chosen) {
                                    onDraft(draft.copy(tagIds = if (chosen) draft.tagIds - tag.id else draft.tagIds + tag.id))
                                }
                            }
                        }
                        FormOutlinedButton(onClick = { onTagForm(SheetForm.newTag()) }, enabled = !state.busy) { Text("New tag…") }
                    }
                    TextButton(
                        onClick = { confirming = true },
                        enabled = !state.busy,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(if (state.deleting) "Deleting…" else "Delete pin") }
                }
            }
        }
    }
        // Not while the photos are being changed, which would be a second change at once.
        val editing = (state as? PinEditState.Editing)?.takeIf { !it.busy }
        val chosen = editing?.photos?.photos?.firstOrNull { it.photo.id == photoMenu }
        BackHandler(enabled = chosen != null && LocalScreenInFront.current) { photoMenu = null }
        SlidingSheet(chosen) { item -> if (editing != null) PhotoMenuSheet(editing, item, photoActions) { photoMenu = null } }
    }
    if (confirming) {
        DeleteQuestion(
            onDismiss = { confirming = false },
            onDelete = {
                confirming = false
                onDelete()
            },
        )
    }
    // Over the form, as the web's tag dialog is.
    BackHandler(enabled = tagForm != null && LocalScreenInFront.current) { onTagForm(null) }
    Box(Modifier.fillMaxSize()) {
        FormSheets(tagForm, { onTagForm(it as? SheetForm.Tag) }, onNewMap = { _, _, done -> done(null) }, onSaveTag = { _, draft, done -> onSaveTag(draft, done) })
    }
}

/** How many photos can be chosen in one go. */
private const val MOST_PHOTOS_AT_ONCE = 10

/**
 * The pin's links, each with a cross to remove it, and a field to add one. A link is added or
 * removed at once, as on the web, not when the form is saved.
 */
@Composable
private fun LinksEditor(state: PinEditState.Editing, onDraft: (String) -> Unit, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Links")
        for (link in state.links.links) {
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(link.title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(link.domain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                }
                IconButton(onClick = { onRemove(link.id) }, enabled = !state.busy) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove ${link.domain}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FormField(
                value = state.linkDraft,
                onValueChange = onDraft,
                label = { Text("Add a link") },
                placeholder = { Text("https://example.com/page") },
                singleLine = true,
                enabled = !state.busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAdd, enabled = !state.busy && state.linkDraft.isNotBlank()) {
                Text(if (state.linking) "Wait…" else "Add")
            }
        }
        if (state.linkProblem != null) {
            Text(state.linkProblem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** A row that leads somewhere else, with a line about where. */
@Composable
private fun MoreRow(title: String, about: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The map a pin's new place is chosen on: the map moves under a marker that stays in the middle,
 * and the button sends the pin there. Android's back button goes back to the form.
 */
@Composable
private fun PlacePicker(
    state: PinEditState.Editing,
    placeMap: @Composable (start: LngLat, onCenter: (LngLat) -> Unit) -> Unit,
    onBack: () -> Unit,
    onMove: (LngLat) -> Unit,
) {
    var center by remember { mutableStateOf(state.at) }
    val inFront = LocalScreenInFront.current
    BackHandler(enabled = inFront && !state.moving, onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !state.moving) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to the form", tint = MaterialTheme.colorScheme.onBackground)
            }
            Text(
                "Move pin",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            placeMap(state.at) { center = it }
            // The marker's tip, not its middle, is on the spot.
            Icon(
                Icons.Filled.Place,
                contentDescription = "The pin's new place",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp).offset(y = (-20).dp),
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                state.problem ?: "Move the map until the marker is on the right place.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FormButton(onClick = { onMove(center) }, enabled = !state.moving, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.moving) "Moving…" else "Move pin here")
            }
        }
    }
}

/** Asks before a pin is deleted, in the web form's words. */
@Composable
private fun DeleteQuestion(onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete pin?") },
        text = { Text("This removes the pin from your map. This cannot be undone.") },
        confirmButton = {
            TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Delete pin")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


/**
 * A day to pick from a calendar, with a cross to clear it. It is the form's own field, which
 * cannot be typed in: a tap anywhere on it opens the calendar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayField(name: String, day: String?, onDay: (String?) -> Unit, modifier: Modifier) {
    var picking by remember { mutableStateOf(false) }
    val taps = remember { MutableInteractionSource() }
    LaunchedEffect(taps) {
        taps.interactions.collect { if (it is PressInteraction.Release) picking = true }
    }
    FormField(
        value = shortDay(day).orEmpty(),
        onValueChange = {},
        modifier = modifier,
        label = { Text(name, maxLines = 1) },
        readOnly = true,
        singleLine = true,
        interactionSource = taps,
        trailingIcon = if (day != null) {
            {
                IconButton(onClick = { onDay(null) }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Clear the ${name.lowercase()}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
    )
    if (picking) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = dayToMillis(day))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    millisToDay(picker.selectedDateMillis)?.let(onDay)
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(picker) }
    }
}

/**
 * How the pin's place is written out, chosen from the names its address allows ("Location label"
 * on the web). Like [DayField] it is the form's own field, and a tap opens the choices.
 */
@Composable
private fun PlaceNameField(place: PinPlace, enabled: Boolean, onChoose: (pattern: String) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    val usable = enabled && !place.looking && place.names.isNotEmpty()
    val canOpen by rememberUpdatedState(usable)
    val taps = remember { MutableInteractionSource() }
    LaunchedEffect(taps) {
        taps.interactions.collect { if (it is PressInteraction.Release && canOpen) choosing = true }
    }
    Box {
        FormField(
            value = place.name.orEmpty(),
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Place name" },
            label = { Text("Place name") },
            readOnly = true,
            enabled = usable,
            interactionSource = taps,
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            supportingText = when {
                place.looking -> { { Text("Looking up address…") } }
                place.names.isEmpty() -> { { Text("No address was found here.") } }
                else -> null
            },
        )
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
            for ((pattern, name) in place.names) {
                DropdownMenuItem(
                    text = { Text(name) },
                    trailingIcon = if (pattern == place.pattern) { { Icon(Icons.Filled.Check, contentDescription = "Chosen") } } else null,
                    onClick = {
                        choosing = false
                        onChoose(pattern)
                    },
                )
            }
        }
    }
}

/** A tag to put on the pin or take off it; a chosen one is filled and checked. */
@Composable
private fun TagChoice(tag: PinTag, chosen: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val ink = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    Row(
        Modifier
            .clip(shape)
            .background(if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = if (chosen) "Take the tag off" else "Put the tag on", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (chosen) Icon(Icons.Filled.Check, contentDescription = "Chosen", tint = ink, modifier = Modifier.size(16.dp))
        if (tag.emoji != null) Text(tag.emoji, style = MaterialTheme.typography.labelLarge)
        Text(tag.name, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

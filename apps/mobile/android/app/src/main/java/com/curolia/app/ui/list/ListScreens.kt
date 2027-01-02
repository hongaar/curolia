package com.curolia.app.ui.list

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.curolia.app.BuildConfig
import com.curolia.app.data.Changes
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.about.AboutSheet
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.map.AccountSheet
import com.curolia.app.ui.map.CommentIcon
import com.curolia.app.ui.map.ListSheet
import com.curolia.app.ui.map.SlidingSheet
import com.curolia.app.ui.moderation.ModerationMenu
import com.curolia.app.ui.moderation.Person
import com.curolia.app.ui.moderation.ReportKind
import com.curolia.app.ui.moderation.ReportTarget
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.FormSheets
import com.curolia.app.ui.map.MapsSheet
import com.curolia.app.ui.map.NEW_MAP_FAILED
import com.curolia.app.ui.map.PinTag
import com.curolia.app.ui.map.SheetForm
import com.curolia.app.ui.map.TAG_FAILED
import com.curolia.app.ui.map.saveTag
import com.curolia.app.ui.tags.TagDraft
import com.curolia.app.ui.tags.TagSource
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import org.json.JSONObject
import com.curolia.app.ui.map.PanelIcon
import com.curolia.app.ui.map.PhotosIcon
import com.curolia.app.ui.map.PickedPlace
import com.curolia.app.ui.map.Place
import com.curolia.app.ui.map.PlaceSource
import com.curolia.app.ui.map.RoundButton
import com.curolia.app.ui.map.SheetRow
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.TagFilterButton
import com.curolia.app.ui.map.TagFilters
import com.curolia.app.ui.map.TagsSheet
import com.curolia.app.ui.map.ViewTabs
import com.curolia.app.ui.map.cornerButtonBottom
import com.curolia.app.ui.map.markerColors
import com.curolia.app.ui.map.pinDates
import com.curolia.app.ui.map.plainText
import com.curolia.app.ui.pin.MarkdownText
import com.curolia.app.ui.pin.PhotoViewer
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.search.PinText
import com.curolia.app.ui.search.SearchCommand
import com.curolia.app.ui.search.SearchFinding
import com.curolia.app.ui.search.SearchPanel
import com.curolia.app.ui.search.SearchPlace
import com.curolia.app.ui.search.SearchSource
import com.curolia.app.ui.search.SearchState
import com.curolia.app.ui.search.address
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ListState {
    data object Loading : ListState
    data object Failed : ListState
    data class Loaded(val pins: List<ListPin>) : ListState
}

/** Room under the list for the switch between the views, which floats over it. */
private val UNDER_TABS = 84.dp

/** Room above the map's title for the toolbar, which floats over the list (the web's `--toolbar-h` and the blog's padding). */
private val UNDER_TOOLBAR = 76.dp

/** Room between the lists and the sides of the screen, as on the web. */
private val SIDE = 12.dp

private val DAY_BEFORE_MONTH = Regex("""(\d) (\p{L})""")

/** Where the phone keeps each map's order between visits, as the web keeps it in the browser. */
private const val SORTS = "list-sorts"

/** The blog or the gallery of a map with its data. */
@Composable
fun ListRoute(
    view: MapView,
    map: ListMap,
    source: ListSource,
    maps: List<MapChoice> = emptyList(),
    account: ListAccount = ListAccount(),
    /** Whether the person may change the map, and so its tags. */
    canEdit: Boolean = false,
    tagSource: TagSource? = null,
    searchSource: SearchSource? = null,
    places: PlaceSource? = null,
    /** Leaves work to the app's router: opening the person's profile, signing out and making a new map. */
    onAsk: (what: String, data: JSONObject, done: (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    onNavigate: (path: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    // Every tag of the map, also those no pin carries yet, for people who may change them.
    var mapTags by remember(map.id) { mutableStateOf<List<PinTag>>(emptyList()) }
    LaunchedEffect(map.id, canEdit, Changes.pins, Changes.tags) {
        if (!canEdit || tagSource == null) return@LaunchedEffect
        withContext(Dispatchers.IO) { runCatching { tagSource.tags(map.id) }.getOrNull() }?.let { mapTags = it }
    }
    // Pins that were read before are shown at once and read again behind that.
    var state by remember(map.id) { mutableStateOf<ListState>(source.remembered(map.id)?.let(ListState::Loaded) ?: ListState.Loading) }
    var attempt by remember(map.id) { mutableIntStateOf(0) }
    val context = LocalContext.current
    val kept = remember(context) { context.getSharedPreferences(SORTS, Context.MODE_PRIVATE) }
    var sort by remember(map.id) { mutableStateOf(parseListSort(kept.getString(map.id, null))) }

    LaunchedEffect(map.id, attempt, Changes.pins) {
        // After a pin changed, what was read is out of date and is not shown meanwhile.
        if (state !is ListState.Loaded || source.remembered(map.id) == null) state = ListState.Loading
        val read = withContext(Dispatchers.IO) {
            runCatching<ListState> { ListState.Loaded(source.pins(map.id)) }.getOrDefault(ListState.Failed)
        }
        // What is shown stays when reading it again fails.
        if (read is ListState.Loaded || state !is ListState.Loaded) state = read
    }

    // Read again when the person comes back from a pin, where they may have reacted or commented.
    var summaries by remember(map.id) { mutableStateOf(emptyMap<String, PinSummary>()) }
    val inFront = LocalScreenInFront.current
    LaunchedEffect(map.id, view, inFront) {
        if (view != MapView.Blog || !inFront) return@LaunchedEffect
        withContext(Dispatchers.IO) { runCatching { source.summaries(map.id) }.getOrNull() }?.let { summaries = it }
    }

    var search by remember(map.id) { mutableStateOf<SearchState?>(null) }
    val searched = SearchPlace(view, map.views, map.path, member = maps.any { it.id == map.id }, signedIn = account.signedIn)
    val pins = (state as? ListState.Loaded)?.pins
    SearchFinding(
        query = search?.query,
        openId = map.id,
        at = searched,
        maps = maps,
        pins = remember(pins) { pins.orEmpty().map { PinText(it.id, it.slug, it.name, it.title, it.description, it.tags) } },
        mapName = map.name,
        source = searchSource,
        // A place opens on the map, so it needs that view (`resolvePlaceSearchView` on the web).
        places = places?.takeIf { MapView.Map in map.views }?.let { it::search },
    ) { change -> search = search?.let(change) }

    ListScreen(
        search = search,
        onSearch = { typed -> search = typed?.let { (search ?: SearchState()).copy(query = it) } },
        onFoundPlace = { place ->
            PickedPlace.leave(map.id, place)
            onNavigate("${map.path}/map")
        },
        onCommand = { command -> command.address(searched)?.let(onNavigate) },
        view = view,
        map = map,
        maps = maps,
        account = account,
        onProfile = { onAsk("openProfile", JSONObject()) {} },
        onSignOut = { onAsk("signOut", JSONObject()) {} },
        state = state,
        onNavigate = onNavigate,
        onRetry = { attempt++ },
        onLink = { address ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
        },
        photo = { photo, modifier, whole ->
            AsyncImage(
                model = photo.url,
                contentDescription = "Photo",
                contentScale = if (whole) ContentScale.Fit else ContentScale.Crop,
                modifier = modifier,
            )
        },
        sort = sort,
        onSort = {
            sort = it
            kept.edit().putString(map.id, it.stored).apply()
        },
        summaries = summaries,
        filter = TagFilters.of(map.id),
        onFilter = { TagFilters.choose(map.id, it) },
        canEdit = canEdit,
        mapTags = mapTags,
        onNewMap = { name, icon, done -> onAsk("newMap", JSONObject().put("name", name).put("icon", icon)) { ok -> done(NEW_MAP_FAILED.takeIf { !ok }) } },
        onSaveTag = { tag, draft, done -> if (tagSource != null) scope.launch { done(saveTag(tagSource, map.id, tag, draft)) } else done(TAG_FAILED) },
    )
}

/** The lists that open from the header. */
enum class ListMenu { Order, Tags, Maps, Account, About }

/**
 * Android's version of `apps/web/src/pages/blog-page.tsx` and `gallery-page.tsx`: the map's pins
 * as stories to read, or as cards with their cover photo. The header orders them ([sort]) and
 * keeps the pins with the chosen tags ([filter]), which the map shares.
 */
@Composable
fun ListScreen(
    view: MapView,
    map: ListMap,
    state: ListState,
    onNavigate: (path: String) -> Unit,
    onRetry: () -> Unit,
    onLink: (String) -> Unit,
    /** Draws a photo, whole or cut to fill its place; the screen itself loads nothing. */
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    sort: ListSort = ListSort(),
    onSort: (ListSort) -> Unit = {},
    /** What plugins add to the blog's stories, by pin. */
    summaries: Map<String, PinSummary> = emptyMap(),
    filter: Set<String> = emptySet(),
    onFilter: (Set<String>) -> Unit = {},
    /** The list that is open from the start, for pictures of this screen. */
    opened: ListMenu? = null,
    /** The person's maps to switch to, as on the map. */
    maps: List<MapChoice> = emptyList(),
    /** Who is signed in, for the account button and its menu. */
    account: ListAccount = ListAccount(),
    onProfile: () -> Unit = {},
    onSignOut: () -> Unit = {},
    /** The pin and the place of the photo that is open from the start, for pictures of this screen. */
    openPhoto: Pair<String, Int>? = null,
    /** Whether the person may change the map's tags; they then choose from [mapTags], every tag of the map. */
    canEdit: Boolean = false,
    mapTags: List<PinTag> = emptyList(),
    /** The form that is open from the start, for pictures of this screen. */
    openForm: SheetForm? = null,
    onNewMap: (name: String, icon: String, done: (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
    onSaveTag: (tag: PinTag?, draft: TagDraft, done: (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
    /** The open search, as on the map, and what is typed in it, or null to close it. */
    search: SearchState? = null,
    onSearch: (String?) -> Unit = {},
    onFoundPlace: (Place) -> Unit = {},
    /** Opens the address of a command; the screen does the others itself. */
    onCommand: (SearchCommand) -> Unit = {},
) {
    // A photo of the blog that is open over the whole screen.
    var viewing by remember(map.id) { mutableStateOf(openPhoto) }
    var menu by remember { mutableStateOf(opened) }
    var form by remember { mutableStateOf(openForm) }
    val onForm: (SheetForm?) -> Unit = {
        // A form takes the place of the list it was opened from.
        if (it != null) menu = null
        form = it
    }
    val onPin: (ListPin) -> Unit = { onNavigate("${map.path}/pin/${it.slug}") }
    val all = (state as? ListState.Loaded)?.pins.orEmpty()
    // Only tags that pins carry count, so a filter never leaves the list empty. Who may change the
    // tags sees them all, as on the web, or a tag without pins could not be changed here.
    val tags = remember(all, mapTags, canEdit) { if (canEdit && mapTags.isNotEmpty()) mapTags else tagsOf(all) }
    val chosen = remember(filter, tags) { filter.intersect(tags.map { it.id }.toSet()) }
    val grid = remember(map.id) { ScrollState(0) }
    val stories = remember(map.id) { LazyListState() }
    val density = LocalDensity.current.density
    val toolbar = remember(map.id) { ToolbarScroll(density) }
    // A list that got shorter can be at its top again without being scrolled there.
    LaunchedEffect(toolbar) {
        snapshotFlow { if (view == MapView.Gallery) grid.value > 0 else stories.canScrollBackward }.collect { if (!it) toolbar.scrolledTo(0f) }
    }
    BackHandler(enabled = LocalScreenInFront.current && (search != null || menu != null || form != null)) {
        when {
            search != null -> onSearch(null)
            form != null -> form = null
            else -> menu = null
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).nestedScroll(toolbar)) {
            val pins = remember(all, sort, chosen) { orderedPins(pinsWithTags(all, chosen), sort) }
            // The gallery's grid already keeps its distance from the sides.
            val header: @Composable () -> Unit = {
                ListHeader(
                    inset = if (view == MapView.Gallery && pins.isNotEmpty()) 0.dp else SIDE,
                    map = map,
                    sort = sort.takeIf { all.size > 1 },
                    onOrder = { menu = ListMenu.Order },
                    onDirection = { onSort(sort.copy(newestFirst = !sort.newestFirst)) },
                    onOwner = onNavigate,
                    photo = photo,
                )
            }
            when {
                state == ListState.Loading -> Column { header(); Message("Loading…") }
                state == ListState.Failed -> Column {
                    header()
                    Message("The pins could not be loaded.")
                    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
                }
                all.isEmpty() -> Column { header(); Message("No pins on this map yet.") }
                view == MapView.Gallery -> Gallery(pins, grid, header, onPin, photo)
                else -> Blog(pins, summaries, stories, header, onPin, onPhoto = { pin, index -> viewing = pin.id to index }, onLink, photo)
            }
            // The keyboard would push the bottom controls up into the search results.
            if (search == null) {
                ViewTabs(view, map.path, onNavigate, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), map.views)
                // Beside the view tabs, in the spots of the map's lowest buttons, so that nothing jumps between the views.
                BoxWithConstraints(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    val bottom = cornerButtonBottom(maxWidth)
                    Box(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = bottom)) {
                        RoundButton(Icons.Filled.Search, "Search") { onSearch("") }
                    }
                    if (tags.isNotEmpty() || canEdit) {
                        Box(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = bottom)) {
                            TagFilterButton("Filter by tag", chosen.size) { menu = ListMenu.Tags }
                        }
                    }
                }
            }
        }
        if (search == null) ListToolbar(
            toolbar.state,
            map,
            account,
            onOpen = toolbar::open,
            onHome = { onNavigate("${map.path}/map") },
            onMaps = { menu = ListMenu.Maps },
            onAccount = { if (account.signedIn) menu = ListMenu.Account else onNavigate("/login") },
            photo = { url, modifier -> photo(PinPhoto("account", url), modifier, false) },
            // Someone else's map has no settings to open.
            onSettings = if (account.signedIn && maps.any { it.id == map.id }) ({ onNavigate("${map.path}/settings") }) else null,
        )
        SlidingSheet(menu) { open ->
            when (open) {
            ListMenu.Order -> ListSheet("Order", onClose = { menu = null }) {
                items(ListOrder.entries) { order ->
                    SheetRow(
                        order.label,
                        checked = order == sort.order,
                        onClick = {
                            menu = null
                            if (order != sort.order) onSort(sort.orderedBy(order))
                        },
                    ) {}
                }
            }
            ListMenu.Tags -> TagsSheet(
                tags,
                chosen,
                onFilter,
                onNew = if (canEdit) ({ onForm(SheetForm.newTag()) }) else null,
                onEdit = if (canEdit) ({ onForm(SheetForm.edit(it)) }) else null,
            ) { menu = null }
            ListMenu.Maps -> MapsSheet(map.id, map.name, maps, onNavigate, onNew = { onForm(SheetForm.NewMap) }) { menu = null }
            ListMenu.Account -> AccountSheet(account.person, account.unread, onNavigate, onProfile, onAbout = { menu = ListMenu.About }, onSignOut) { menu = null }
            ListMenu.About -> AboutSheet(BuildConfig.VERSION_NAME, onNavigate) { menu = null }
            }
        }
        FormSheets(form, onForm, onNewMap, onSaveTag)
        if (search != null) {
            val close = { onSearch(null) }
            SearchPanel(
                search,
                markerColors(),
                onSearch,
                onCommand = { command ->
                    close()
                    when (command.id) {
                        "new-map" -> form = SheetForm.NewMap
                        "about" -> menu = ListMenu.About
                        "sign-out" -> onSignOut()
                        else -> onCommand(command)
                    }
                },
                onMap = { found -> close(); if (found.id != map.id) onNavigate(found.path) },
                onPerson = { found -> close(); onNavigate(found.path) },
                // Every pin opens on its page, as a tap on its card does.
                onPin = { found -> close(); found.mapPath?.let { onNavigate("$it/pin/${found.slug}") } },
                onPlace = { found -> close(); onFoundPlace(found) },
                photo = { url, modifier -> photo(PinPhoto("person", url), modifier, false) },
            )
        }
        viewing?.let { (pinId, index) ->
            val photos = all.firstOrNull { it.id == pinId }?.photos.orEmpty()
            if (index in photos.indices) PhotoViewer(photos, index, photo, onClose = { viewing = null })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListHeader(
    inset: Dp,
    map: ListMap,
    /** The order to show and change, or null when there is nothing to order. */
    sort: ListSort?,
    onOrder: () -> Unit,
    onDirection: () -> Unit,
    /** Opens the profile of the map's owner, by its address. */
    onOwner: (String) -> Unit,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = UNDER_TOOLBAR, bottom = 32.dp)) {
        Text(
            map.name,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (map.description != null) {
            Text(
                map.description,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        if (map.owner != null) OwnerCard(map.owner, map.id, onOwner, photo)
        if (sort != null) {
            // The web's sentence, in pieces that wrap between words.
            FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                SortWords("Pins are listed in")
                SortChoice(sort.order.label.lowercase(), "Change the order", onOrder)
                SortWords("order,")
                SortChoice(if (sort.order == ListOrder.Alphabetical) sort.directionLabel else sort.directionLabel.lowercase(), "Change the direction", onDirection)
            }
        }
    }
}

/** Reports someone else's map or blocks who made it, from their card here and from beside the name on the map. */
@Composable
internal fun OwnerMenu(mapId: String, ownerId: String, ownerName: String, ink: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val person = Person(ownerId, ownerName)
    ModerationMenu(ReportTarget(ReportKind.Map, mapId, person), person, ink = ink)
}

/** Who made the map, on someone else's map (`BlogAuthorCard` on the web). */
@Composable
private fun OwnerCard(owner: ListOwner, mapId: String, onOpen: (String) -> Unit, photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .padding(top = 20.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = "Open profile") { onOpen(owner.path) }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            // Stays in view when the address has no picture: Gravatar knows only some people.
            Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            if (owner.avatar != null) photo(PinPhoto("owner", owner.avatar), Modifier.fillMaxSize(), false)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val heading = MaterialTheme.typography.titleLarge
            Text("AUTHOR", style = heading.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.05.em), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(owner.name, style = heading.copy(fontSize = 16.sp, lineHeight = 24.sp), color = MaterialTheme.colorScheme.onSurface)
            if (owner.bio != null) Text(owner.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (owner.id != null) OwnerMenu(mapId, owner.id, owner.name)
    }
}

@Composable
private fun SortWords(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A word of the header's sentence that can be changed. */
@Composable
private fun SortChoice(label: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = action, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground,
            textDecoration = TextDecoration.Underline,
        )
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
    }
}

/** The pins as cards in two columns, each as tall as its cover photo and text ask. */
@Composable
private fun Gallery(
    pins: List<ListPin>,
    scroll: ScrollState,
    header: @Composable () -> Unit,
    onPin: (ListPin) -> Unit,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
) {
    MasonryGrid(
        items = pins,
        key = { it.id },
        columns = 2,
        gap = 12.dp,
        below = 16.dp,
        side = SIDE,
        bottom = UNDER_TABS,
        scroll = scroll,
        header = header,
    ) { pin -> GalleryCard(pin, onClick = { onPin(pin) }, photo) }
}

/** The web's `PinCard` at the width it has on a phone: cover, title, tags, text, and the day beside the number of photos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GalleryCard(pin: ListPin, onClick: () -> Unit, photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit) {
    val shape = RoundedCornerShape(25.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(2.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick),
    ) {
        if (pin.cover != null) {
            BoxWithConstraints {
                // A wide photo is cut at the sides rather than shown as a thin strip.
                val height = (maxWidth / pin.cover.shape.coerceIn(0.62f, 1.55f)).coerceAtLeast(160.dp)
                photo(pin.cover, Modifier.fillMaxWidth().height(height).background(MaterialTheme.colorScheme.surfaceVariant), false)
            }
        }
        Column(
            Modifier.padding(start = 14.dp, end = 14.dp, top = if (pin.cover != null) 12.dp else 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                pin.name,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 22.5.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (pin.tags.isNotEmpty()) Tags(pin)
            if (pin.description != null) {
                Text(
                    remember(pin.description) { plainText(pin.description) },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // A day stays on one line with its month.
            val days = pinDates(pin.date, pin.endDate, shortMonth = true)?.replace(DAY_BEFORE_MONTH, "$1\u00A0$2")
            val photos = photoCount(pin.photos.size)
            if (days != null || photos != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        days.orEmpty(),
                        // Two lines of about the same length when the days do not fit on one.
                        style = MaterialTheme.typography.bodySmall.copy(lineBreak = LineBreak.Heading),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (photos != null) {
                        Row(
                            Modifier.clearAndSetSemantics { contentDescription = photos },
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(PhotosIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Text(pin.photos.size.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tags(pin: ListPin) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (tag in pin.tags) TagChip(tag)
    }
}

/** The pins as stories under each other: days, title, tags, text and photos, as on the web. */
@Composable
private fun Blog(
    pins: List<ListPin>,
    summaries: Map<String, PinSummary>,
    scroll: LazyListState,
    header: @Composable () -> Unit,
    onPin: (ListPin) -> Unit,
    /** A tapped photo, by its place among the pin's photos. */
    onPhoto: (ListPin, Int) -> Unit,
    onLink: (String) -> Unit,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
) {
    LazyColumn(state = scroll, contentPadding = PaddingValues(bottom = UNDER_TABS)) {
        item { header() }
        items(pins, key = { it.id }) { pin ->
            Column(Modifier.padding(start = SIDE, end = SIDE, bottom = 48.dp)) {
                pinDates(pin.date, pin.endDate)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.05.em),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Text(
                    pin.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.clickable(onClickLabel = "Open pin") { onPin(pin) },
                )
                if (pin.tags.isNotEmpty()) Box(Modifier.padding(top = 12.dp)) { Tags(pin) }
                if (pin.description != null) {
                    MarkdownText(pin.description, onLink, Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (pin.photos.isNotEmpty()) {
                    Box(Modifier.padding(top = 20.dp)) { PhotoRows(pin.photos, photo, onPhoto = { onPhoto(pin, it) }) }
                }
                summaries[pin.id]?.let { Summary(it) }
                FormButton(
                    onClick = { onPin(pin) },
                    colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.padding(top = 20.dp),
                ) {
                    Text("Pin details")
                    Icon(PanelIcon, contentDescription = null, modifier = Modifier.padding(start = 8.dp).size(16.dp))
                }
            }
        }
    }
}

/** The number of each reaction and of the comments in one line, with thin lines between (`CardMeta` on the web). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(summary: PinSummary) {
    val items: List<@Composable () -> Unit> =
        summary.reactions.map { reaction ->
            @Composable {
                Text(reaction.emoji, style = MaterialTheme.typography.bodyMedium)
                Text(reaction.count.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } + listOfNotNull(summary.commentCount).map { count ->
            @Composable {
                Icon(CommentIcon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Text(count, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    FlowRow(
        Modifier.padding(top = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        for ((index, item) in items.withIndex()) {
            if (index > 0) Box(Modifier.size(1.dp, 12.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { item() }
        }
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

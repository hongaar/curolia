package com.curolia.app.ui.map

import android.net.Uri
import android.content.Intent
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import com.curolia.app.ui.list.ListOwner
import com.curolia.app.ui.list.OwnerMenu
import com.curolia.app.ui.form.FormButton
import com.curolia.app.ui.form.FormOutlinedButton
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Edit
import com.curolia.app.ui.tags.TagDraft
import com.curolia.app.ui.tags.TagSource
import com.curolia.app.ui.tags.save
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.animate
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.verticalScroll
import com.curolia.app.BuildConfig
import com.curolia.app.ui.about.AboutSheet
import com.curolia.app.ui.pin.LeftPage
import com.curolia.app.ui.search.FoundPerson
import com.curolia.app.ui.search.FoundPin
import com.curolia.app.ui.search.FoundPlaceCard
import com.curolia.app.ui.search.SearchCommand
import com.curolia.app.ui.search.SearchPanel
import com.curolia.app.ui.search.SearchPlace
import com.curolia.app.ui.search.SearchSource
import com.curolia.app.ui.search.SearchState
import com.curolia.app.ui.search.address
import com.curolia.app.ui.search.searchCommands
import com.curolia.app.ui.search.searchMaps
import com.curolia.app.ui.pin.PinDetail
import com.curolia.app.ui.pin.PinDetails
import com.curolia.app.ui.pin.PinPhoto
import com.curolia.app.ui.pin.PinSource
import com.curolia.app.ui.pin.loadCovers
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.curolia.app.data.Changes
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.min
import coil3.compose.AsyncImage
import androidx.compose.material.icons.filled.Add
import com.curolia.app.nav.LocalScreenInFront
import org.json.JSONObject
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.outlined.Info
import com.curolia.app.R
import com.curolia.app.ui.theme.AppAppearance
import com.curolia.app.ui.theme.CuroliaTheme
import com.curolia.app.ui.theme.DarkColors
import com.curolia.app.ui.theme.LightColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** The map screen with its data: loads the open map's pins and tags and draws them with MapLibre. */
@Composable
fun MapRoute(
    open: OpenMap,
    maps: List<MapChoice>,
    source: MapSource,
    places: PlaceSource,
    /** Whether the person may add pins to this map. */
    canAdd: Boolean = false,
    /** Reads the open pin's details for its sheet. */
    pinSource: PinSource? = null,
    /** Finds pins of the person's other maps, and people. */
    searchSource: SearchSource? = null,
    /** Whether maps with dated pins get the timeline panel (the web's flag `timelineView`). */
    timeline: Boolean = false,
    /** Whether someone is signed in, and so has an account menu. */
    signedIn: Boolean = true,
    /** The person's name and the address of their picture, as the web's account menu shows them. */
    person: String? = null,
    avatar: String? = null,
    /** How many notifications the person has not opened. */
    unread: Int = 0,
    /** Something lies over the whole map, such as the welcome tour, so Android's own location button must go (see [LocateButton]). */
    covered: Boolean = false,
    /** Leaves work to the web app: making a pin and naming its place, and signing out. */
    onAsk: (what: String, data: JSONObject, done: (Boolean) -> Unit) -> Unit = { _, _, done -> done(false) },
    /** Adds and changes the map's tags, for people who may. */
    tagSource: TagSource? = null,
    /** The Explore chips of the plugins the person has on, and where their results come from. */
    exploreSetup: ExploreSetup? = null,
    exploreSource: ExploreSource? = null,
    /** Who made the map, when it is someone else's. */
    owner: ListOwner? = null,
    onNavigate: (path: String) -> Unit,
) {
    var form by remember(open.id) { mutableStateOf<SheetForm?>(null) }
    val scope = rememberCoroutineScope()
    val explore = remember(open.id, exploreSetup) { exploreSetup?.takeIf { it.categories.isNotEmpty() }?.let(::ExploreModel) }
    if (explore != null && exploreSource != null) ExploreFetching(explore, exploreSource)
    var pins by remember(open.id) { mutableStateOf<List<MapPin>>(emptyList()) }
    var tags by remember(open.id) { mutableStateOf<List<PinTag>>(emptyList()) }
    val filter = TagFilters.of(open.id)
    var group by remember(open.id) { mutableStateOf<List<MapPin>?>(null) }
    var pinId by remember(open.id) { mutableStateOf<String?>(null) }
    var menu by remember(open.id) { mutableStateOf<MapMenu?>(null) }
    var fits by remember(open.id) { mutableIntStateOf(0) }
    var search by remember(open.id) { mutableStateOf<SearchState?>(null) }
    var framing by remember(open.id) { mutableStateOf<Framing?>(null) }
    var own by remember { mutableStateOf<LngLat?>(null) }
    var adding by remember(open.id) { mutableStateOf<AddingPin?>(null) }
    var markerMenu by remember(open.id) { mutableStateOf<MarkerMenu?>(null) }
    var removing by remember(open.id) { mutableStateOf<RemovingPin?>(null) }
    val working = rememberCoroutineScope()
    var covers by remember(open.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val context = LocalContext.current
    var timelineOpen by remember { mutableStateOf(TimelineChoice.open(context)) }
    val photoSide = with(LocalDensity.current) { PHOTO_MARKER_FACE.dp.roundToPx() }
    // The cover photos as they are now; read again after a pin changed.
    val photos = remember(open.id, Changes.pins) {
        MarkerPhotos(context, photoSide) {
            withContext(Dispatchers.IO) { runCatching { source.covers(open.id) }.getOrDefault(emptyMap()) }
        }
    }
    // The timeline shows the same photos, once it is opened.
    LaunchedEffect(photos, timelineOpen) {
        if (timelineOpen) covers = photos.addresses()
    }
    // The sheet of a pin with photos starts with its cover.
    LaunchedEffect(photos, pinId) {
        if (pinId != null) covers = photos.addresses()
    }
    // Where the map rests. Not state: nothing is drawn from it.
    val rest = remember { arrayOfNulls<Pair<LngLat, Double>>(1) }
    // A place picked from the search, which stays named over the map until it is closed.
    var place by remember(open.id) { mutableStateOf<Place?>(null) }
    var placing by remember(open.id) { mutableStateOf<AddingPin?>(null) }
    val member = maps.any { it.id == open.id }
    val query = search?.query
    LaunchedEffect(query, pins, maps) {
        if (query == null) return@LaunchedEffect
        // The open map's pins are found on the phone, at once; the rest is asked for once the typing stops, as on the web.
        val here = searchPins(pins, query).map { FoundPin(it.id, it.slug, open.id, it.name, open.name, open.path, it.look.copy(photo = null)) }
        val wait = query.trim().isNotEmpty()
        search = search?.copy(
            commands = searchCommands(SearchPlace(MapView.Map, open.views, open.path, member, signedIn), query),
            maps = searchMaps(maps, query, open.id),
            pins = here,
            looking = wait,
        )
        if (!wait) return@LaunchedEffect
        delay(SEARCH_PAUSE_MILLIS)
        coroutineScope {
            val others = maps.filter { it.id != open.id }
            val people = async(Dispatchers.IO) { runCatching { searchSource?.people(query) }.getOrNull().orEmpty() }
            val elsewhere = async(Dispatchers.IO) { runCatching { searchSource?.pins(others, query, open.id) }.getOrNull().orEmpty() }
            val found = async(Dispatchers.IO) { runCatching { places.search(query) }.getOrDefault(emptyList()) }
            search = search?.copy(people = people.await(), pins = here + elsewhere.await(), places = found.await(), looking = false)
        }
    }
    // A pin changed on another screen is read again; the map keeps its place.
    LaunchedEffect(open.id, Changes.pins) {
        val version = Changes.pins
        pins = withContext(Dispatchers.IO) { runCatching { withPhotoKeys(source.pins(open.id), version) }.getOrDefault(emptyList()) }
    }
    // A new tag changes no pin, so only the tags are read again.
    LaunchedEffect(open.id, Changes.pins, Changes.tags) {
        withContext(Dispatchers.IO) { runCatching { source.tags(open.id) }.getOrNull() }?.let { tags = it }
    }
    val shown = remember(pins, filter) { filterByTags(pins, filter) }
    val pin = shown.firstOrNull { it.id == pinId }
    // Through the pins that show, as on the web; worked out only for a map that draws its route.
    val route = remember(shown, open.route != null) { if (open.route != null) pinRoute(shown) else emptyList() }
    // Tag filters do not count, so the handle stays put while filtering.
    val hasTimeline = timeline && remember(pins) { hasTimeline(pins) }
    val timelineShown = hasTimeline && timelineOpen
    val items = remember(shown, covers, timelineShown) { if (timelineShown) timelineItems(shown, covers) else emptyList() }
    // The sheet starts with what the map knows of the pin and gets the rest when it is read.
    var detail by remember(open.id) { mutableStateOf<PinDetail?>(null) }
    LaunchedEffect(pin?.id, Changes.pins) {
        val id = pin?.id
        // A pin that was read before is shown at once and read again behind it.
        if (detail?.id != id) detail = id?.let { pinSource?.remembered(it) }
        if (id == null || pinSource == null) return@LaunchedEffect
        detail = withContext(Dispatchers.IO) { runCatching { pinSource.pin(id) }.getOrNull() } ?: detail
        detail?.takeIf { it.id == id }?.let { shown ->
            launch(Dispatchers.IO) {
                pinSource.readNeighbors(shown)
                loadCovers(context, pinSource, shown)
            }
        }
        // People who may change the map get weather the web app has not stored yet, as on the web.
        val read = detail?.takeIf { it.id == id && it.weather == null && canAdd }
        if (read != null) {
            val weather = withContext(Dispatchers.IO) { runCatching { pinSource.freshWeather(read) }.getOrNull() }
            if (weather != null && detail?.id == id) detail = detail?.copy(weather = weather)
        }
        // People with the Points of interest plugin get what stands at a pin it has not looked at yet.
        val asked = detail?.takeIf { it.id == id } ?: return@LaunchedEffect
        val place = withContext(Dispatchers.IO) { runCatching { pinSource.freshPlaceDetails(asked) }.getOrNull() }
        if (place != null && detail?.id == id) detail = detail?.copy(placeDetails = place)
    }
    fun openPin(other: MapPin) {
        // A tag filter may be hiding it. Asked anew and not taken from `shown`: Compose keeps the
        // callbacks that call this function, and those would go on with the pins of the first drawing.
        if (filterByTags(pins, TagFilters.of(open.id)).none { it.id == other.id }) TagFilters.choose(open.id, emptySet())
        pinId = other.id
    }
    // Back from a pin's page, the sheet shows the pin the person swiped to there.
    val left = LeftPage.pinId
    LaunchedEffect(left) {
        if (left == null) return@LaunchedEffect
        LeftPage.pinId = null
        if (pinId != null && left != pinId) pins.firstOrNull { it.id == left }?.let(::openPin)
    }
    val reacting = rememberCoroutineScope()
    val dark = AppAppearance.dark()
    val colors = MarkerColors(
        fill = MaterialTheme.colorScheme.primary.toArgb(),
        badge = MaterialTheme.colorScheme.onBackground.toArgb(),
        onBadge = MaterialTheme.colorScheme.background.toArgb(),
    )
    // While the pin's page covers the map, the back button is that page's. An open timeline is part
    // of the map and stays open until next time, so the back button leaves it alone.
    BackHandler(
        enabled = LocalScreenInFront.current &&
            (markerMenu != null || adding != null || search != null || form != null || menu != null || group != null || pin != null || place != null || explore?.active != null),
    ) {
        when {
            explore?.selected != null -> explore.selected = null
            markerMenu != null -> markerMenu = null
            adding != null -> if (adding?.sending != true) adding = null
            search != null -> search = null
            form != null -> form = null
            place != null && menu == null && group == null && pin == null -> if (placing?.sending != true) place = null
            menu != null -> menu = null
            group != null -> group = null
            pin != null -> pinId = null
            else -> explore?.active?.let(explore::toggle)
        }
    }

    MapScreen(
        open = open,
        onNavigate = onNavigate,
        canAdd = canAdd,
        adding = adding,
        onAdding = { start ->
            pinId = null
            adding = if (start) AddingPin() else null
        },
        onAddHere = {
            val (center, zoom) = rest[0] ?: run {
                adding = (adding ?: AddingPin()).copy(problem = "The map is still loading. Try again in a moment.")
                return@MapScreen
            }
            val moving = adding?.moving
            if (moving != null) {
                adding = AddingPin(sending = true, moving = moving)
                onAsk("moveMarker", JSONObject().put("pin", moving.id).put("lat", center.lat).put("lng", center.lng)) { moved ->
                    if (moved) Log.i("CuroliaMap", "Marker moved")
                    adding = if (moved) null else AddingPin(problem = "Could not move the pin.", moving = moving)
                }
                return@MapScreen
            }
            adding = AddingPin(sending = true)
            // The web app makes the pin, names its place and opens the form to fill it in.
            onAsk("addPin", JSONObject().put("lat", center.lat).put("lng", center.lng).put("zoom", zoom)) { added ->
                if (added) {
                    Log.i("CuroliaMap", "Pin added")
                    Changes.pinsChanged()
                    adding = null
                } else {
                    adding = AddingPin(problem = "Could not add a pin here.")
                }
            }
        },
        explore = explore,
        onExploreEntry = { entry ->
            val at = entry.at
            if (entry.kind == ExploreKind.Cluster && at != null) {
                // Closer in, the places of a cluster come apart.
                framing = Framing(listOf(Spot("explore", at.lng, at.lat)), (rest[0]?.second ?: PLACE_ZOOM) + 2, (framing?.serial ?: 0) + 1)
            } else {
                pinId = null
                explore?.selected = entry
            }
        },
        onExploreSave = { entry ->
            if (explore != null && exploreSource != null && !explore.saving) {
                explore.saving = true
                explore.problem = null
                working.launch {
                    val saved = withContext(Dispatchers.IO) { runCatching { exploreSource.save(open.id, entry) }.getOrNull() }
                    explore.saving = false
                    if (saved == null) {
                        explore.problem = "Could not save pin"
                    } else {
                        Log.i("CuroliaMap", "Explore pin saved")
                        explore.selected = null
                        Changes.pinsChanged()
                        // Its sheet opens once the map has read the new pin.
                        pinId = saved
                        Toast.makeText(context, "Pin saved", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        },
        // With the pin as it is now, so that the check marks follow its tags.
        markerMenu = markerMenu?.let { menu ->
            val now = pins.firstOrNull { it.id == menu.pin.id } ?: menu.pin
            when (menu) {
                is MarkerMenu.Actions -> menu.copy(pin = now)
                is MarkerMenu.Tags -> menu.copy(pin = now)
            }
        },
        onMarkerChoice = { choice ->
            val marked = markerMenu?.pin
            if (marked != null) {
                when (choice) {
                    MarkerChoice.Close -> markerMenu = null
                    MarkerChoice.Open -> {
                        markerMenu = null
                        pinId = marked.id
                    }
                    MarkerChoice.Edit -> {
                        markerMenu = null
                        onNavigate("${open.path}/pin/${marked.slug}/edit")
                    }
                    MarkerChoice.Move -> {
                        markerMenu = null
                        pinId = null
                        // The pin goes under the marker in the middle, from where the map moves it.
                        framing = Framing(listOf(marked.spot), rest[0]?.second ?: OWN_POSITION_ZOOM, (framing?.serial ?: 0) + 1)
                        adding = AddingPin(moving = marked)
                    }
                    MarkerChoice.SetTags -> markerMenu = MarkerMenu.Tags(marked)
                    is MarkerChoice.Tag -> tags.firstOrNull { it.id == choice.id }?.let { tag ->
                        // Shown at once; what is stored takes its place when the pins are read again.
                        val before = pins
                        pins = pins.map { if (it.id == marked.id) it.withTag(tag, choice.on) else it }
                        markerMenu = MarkerMenu.Tags(marked)
                        working.launch {
                            val stored = withContext(Dispatchers.IO) { runCatching { source.tagPin(marked.id, tag.id, choice.on) }.isSuccess }
                            if (stored) {
                                Log.i("CuroliaMap", "Tag ${if (choice.on) "set" else "taken off"}")
                                Changes.pinsChanged()
                            } else {
                                pins = before
                                if (markerMenu is MarkerMenu.Tags) markerMenu = MarkerMenu.Tags(marked, problem = "Could not update tags.")
                            }
                        }
                    }
                    MarkerChoice.Remove -> {
                        markerMenu = null
                        removing = RemovingPin(marked)
                    }
                }
            }
        },
        group = group,
        colors = colors,
        onPickPin = { picked ->
            group = null
            pinId = picked.id
        },
        onCloseGroup = { group = null },
        pin = pin,
        // Until the pin is read, its cover is the photo its marker shows, so the sheet does not jump.
        pinDetail = detail?.takeIf { it.id == pin?.id } ?: pin?.let { pinSource?.remembered(it.id) ?: it.known(covers[it.id]) },
        neighborPin = { slug -> pins.firstOrNull { it.slug == slug }?.let { pinSource?.remembered(it.id) ?: it.known(covers[it.id]) } },
        onReact = { emoji ->
            val before = detail
            val reactions = before?.reactions
            if (before != null && reactions != null && pinSource != null) {
                // Shown at once; what is stored takes its place, also when storing failed.
                detail = before.copy(reactions = reactions.toggled(emoji))
                reacting.launch {
                    val stored = withContext(Dispatchers.IO) { runCatching { pinSource.react(before, emoji) }.getOrNull() }
                    if (detail?.id == before.id) detail = detail?.copy(reactions = stored ?: reactions)
                }
            }
        },
        onClosePin = { pinId = null },
        onNeighborPin = { slug -> pins.firstOrNull { it.slug == slug }?.let(::openPin) },
        timeline = if (hasTimeline) {
            MapTimeline(timelineShown, items, if (pins.isEmpty()) "No pins yet. Add one and it shows up here." else "No pins match the current filters.")
        } else {
            null
        },
        onTimeline = {
            timelineOpen = it
            TimelineChoice.keep(context, it)
        },
        // A pin chosen on the timeline opens its sheet, as one tapped on the map does.
        onTimelinePin = { id -> pinId = id },
        photo = { url, modifier -> AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier) },
        maps = maps,
        tags = tags,
        filter = filter,
        onFilter = { TagFilters.choose(open.id, it) },
        menu = menu,
        onMenu = { menu = it },
        form = form,
        onForm = {
            // A form takes the place of the list it was opened from.
            if (it != null) menu = null
            form = it
        },
        onNewMap = { name, icon, done -> onAsk("newMap", JSONObject().put("name", name).put("icon", icon)) { ok -> done(NEW_MAP_FAILED.takeIf { !ok }) } },
        onSaveTag = { tag, draft, done -> if (tagSource != null) scope.launch { done(saveTag(tagSource, open.id, tag, draft)) } else done(TAG_FAILED) },
        signedIn = signedIn,
        person = person,
        avatar = avatar,
        unread = unread,
        owner = owner,
        // The web app knows the address of the person's own page.
        onProfile = { onAsk("openProfile", JSONObject()) {} },
        // The web app signs out, as it knows what else to forget; its router then leaves the map.
        onSignOut = { onAsk("signOut", JSONObject()) {} },
        onFit = { fits += 1 },
        search = search,
        onSearch = { typed -> search = typed?.let { (search ?: SearchState()).copy(query = it) } },
        onFoundPin = { found ->
            search = null
            if (found.mapId == open.id) {
                place = null
                pins.firstOrNull { it.id == found.id }?.let(::openPin)
            } else if (found.mapPath != null) {
                // A pin of another map opens on its own page.
                onNavigate("${found.mapPath}/pin/${found.slug}")
            }
        },
        onFoundPlace = { picked ->
            search = null
            pinId = null
            place = picked
            placing = null
            framing = picked.framing((framing?.serial ?: 0) + 1)
        },
        onFoundMap = { map ->
            search = null
            if (map.id != open.id) onNavigate(map.path)
        },
        onFoundPerson = { person ->
            search = null
            onNavigate(person.path)
        },
        onCommand = { command ->
            search = null
            when (command.id) {
                "about" -> menu = MapMenu.About
                "sign-out" -> onAsk("signOut", JSONObject()) {}
                else -> command.address(SearchPlace(MapView.Map, open.views, open.path, member, signedIn))?.let(onNavigate)
            }
        },
        place = place,
        placing = placing,
        onClosePlace = { place = null },
        onAddAtPlace = {
            place?.let { at ->
                placing = AddingPin(sending = true)
                // As "Add pin here": the pin is made and named, and the form opens to fill it in.
                onAsk("addPin", JSONObject().put("lat", at.lat).put("lng", at.lng).put("zoom", PLACE_ZOOM)) { added ->
                    if (added) {
                        Changes.pinsChanged()
                        place = null
                        placing = null
                    } else {
                        placing = AddingPin(problem = "Could not add a pin here.")
                    }
                }
            }
        },
        locate = { hidden ->
            LocateButton(hidden || covered) { spot ->
                own = spot
                framing = Framing(listOf(Spot("own", spot.lng, spot.lat)), OWN_POSITION_ZOOM, (framing?.serial ?: 0) + 1)
            }
        },
    ) { covered ->
        PinMapView(
            style = mapStyle(open.style, dark, open.labelsStyle),
            pins = shown,
            colors = colors,
            onPin = {
                pinId = it.id
                explore?.selected = null
            },
            onGroup = { group = it },
            // A tap on the map itself closes the open pin's sheet.
            onMap = { pinId = null },
            // As "Add pin" does, but with the pressed place already under the marker.
            onMarkerLongPress = if (adding == null && search == null && menu == null && group == null && markerMenu == null) {
                { pressed ->
                    Log.i("CuroliaMap", "Long press on a marker")
                    markerMenu = MarkerMenu.Actions(pressed)
                }
            } else {
                null
            },
            onLongPress = if (canAdd && adding == null && search == null && menu == null && group == null && markerMenu == null) {
                { place, zoom ->
                    Log.i("CuroliaMap", "Long press on the map")
                    // Known before the map has come to rest there.
                    rest[0] = place to zoom
                    pinId = null
                    adding = AddingPin()
                }
            } else {
                null
            },
            selected = pin,
            fits = fits,
            mapId = open.id,
            framing = framing,
            own = own,
            onRest = { center, zoom -> rest[0] = center to zoom },
            covered = covered,
            photos = photos,
            route = route,
            routeLook = open.route,
            darkMap = darkMap(open.style),
            terrain = open.terrain,
            explore = explore?.layer(),
            onExploreEntry = { entry ->
                pinId = null
                explore?.selected = entry
            },
            onView = if (explore?.active != null) ({ explore.view = it }) else null,
        )
    }
    removing?.let { asked ->
        RemovePinQuestion(
            asked,
            onCancel = { removing = null },
            onDelete = {
                removing = asked.copy(deleting = true, problem = null)
                working.launch {
                    val deleted = withContext(Dispatchers.IO) { runCatching { source.deletePin(asked.pin.id) }.isSuccess }
                    if (deleted) {
                        Log.i("CuroliaMap", "Pin removed")
                        if (pinId == asked.pin.id) pinId = null
                        removing = null
                        Changes.pinsChanged()
                    } else {
                        removing = asked.copy(deleting = false, problem = "Could not delete this pin.")
                    }
                }
            },
        )
    }
}

/** How long the typing must stop before places are looked up (`DEBOUNCE_MS` on the web). */
private const val SEARCH_PAUSE_MILLIS = 320L

/** How far in the map goes for the phone's own position. */
private const val OWN_POSITION_ZOOM = 14.0

/** The timeline of a map that has one: whether its panel is open, and what is on it. */
data class MapTimeline(val expanded: Boolean = false, val items: List<TimelineItem> = emptyList(), val empty: String = "")

/** The room at the bottom that the view switch takes, which the other controls stay clear of. */
internal val VIEW_TABS_ROOM = 72.dp

/**
 * How far above the bottom the lowest round button in a corner of the map, blog or gallery sits:
 * in line with the middle of the view switch, whose lower edge is [tabsBottom] above the bottom.
 * On a screen of this [width] without room for both beside each other, it sits above the switch.
 */
@Composable
internal fun cornerButtonBottom(width: Dp, tabsBottom: Dp = 12.dp): Dp {
    // The switch is its text, which grows with the phone's text size, and the room around that.
    val text = LocalDensity.current.fontScale
    val tabsWidth = 104.dp + 106.dp * text
    val tabsHeight = 28.dp + 20.dp * text
    val beside = (width - tabsWidth) / 2 >= 12.dp + ROUND_BUTTON_SIZE + 4.dp
    return tabsBottom + if (beside) (tabsHeight - ROUND_BUTTON_SIZE) / 2 else tabsHeight + 12.dp
}

/** The timeline's panel is this high at most, and never more than this part of the screen. */
private val TIMELINE_MOST = 200.dp
private const val TIMELINE_PART = 0.3f

/**
 * A new pin's place is being chosen; [sending] while it is made, [problem] when that failed.
 * With [moving], it is that pin's new place instead ("Move marker" in the marker's menu).
 */
data class AddingPin(val sending: Boolean = false, val problem: String? = null, val moving: MapPin? = null)

/** The lists that open from the map's controls. */
enum class MapMenu { Maps, Tags, Account, About, Credits }

/**
 * Android's version of the map in `apps/web/src/pages/map-page.tsx`: the map with the controls
 * over it. The map itself is passed in, so pictures of this screen can use a stand-in.
 * [group] is a tapped group of pins that zooming cannot pull apart; they are listed to pick from.
 * [pin] is the open pin, shown in a sheet over the lower half with the details of its page.
 * Dragging the sheet up, or its handle, opens the pin's own page, which is the sheet's full height.
 * The name of the map opens the list of [maps] to switch to; [tags] can be chosen as [filter].
 * The button at the bottom left opens [search] in a bar over the top, as on the web's phone layout.
 * With [canAdd], "Add pin" puts a marker in the middle ([adding]); the map moves under it.
 * A map with a [timeline] has its handle at the bottom center. Open, the panel takes the lower
 * part of the screen and the map the rest; a chosen pin is then marked on the line instead of
 * opening the sheet.
 */
@Composable
fun MapScreen(
    open: OpenMap,
    onNavigate: (path: String) -> Unit,
    /** Who made the map, when it is someone else's: a menu beside its name reports it or blocks them. */
    owner: ListOwner? = null,
    canAdd: Boolean = false,
    adding: AddingPin? = null,
    onAdding: (start: Boolean) -> Unit = {},
    onAddHere: () -> Unit = {},
    /** The menu a long press on a marker opened, and what was chosen in it. */
    markerMenu: MarkerMenu? = null,
    onMarkerChoice: (MarkerChoice) -> Unit = {},
    /** The Explore chips and what they found; null when the person has no plugin with a chip on. */
    explore: ExploreModel? = null,
    onExploreEntry: (ExploreEntry) -> Unit = {},
    onExploreSave: (ExploreEntry) -> Unit = {},
    group: List<MapPin>? = null,
    colors: MarkerColors? = null,
    onPickPin: (MapPin) -> Unit = {},
    onCloseGroup: () -> Unit = {},
    pin: MapPin? = null,
    /** The open pin's own details, once they have been read; the sheet starts with what the map knows. */
    pinDetail: PinDetail? = null,
    /** A tapped reaction on the open pin's sheet, by its emoji. */
    onReact: (String) -> Unit = {},
    onClosePin: () -> Unit = {},
    /** Previous or next on the sheet: opens that pin of the map, by its slug. */
    onNeighborPin: (slug: String) -> Unit = {},
    /** What is known of the pin before or after the open one, by its slug, to show while it is swiped in. */
    neighborPin: (slug: String) -> PinDetail? = { null },
    timeline: MapTimeline? = null,
    onTimeline: (expanded: Boolean) -> Unit = {},
    onTimelinePin: (id: String) -> Unit = {},
    /** Draws a pin's photo on the timeline and the sheet; the screen itself loads nothing. */
    photo: @Composable (url: String, Modifier) -> Unit = { _, _ -> },
    maps: List<MapChoice> = emptyList(),
    tags: List<PinTag> = emptyList(),
    filter: Set<String> = emptySet(),
    onFilter: (Set<String>) -> Unit = {},
    menu: MapMenu? = null,
    onMenu: (MapMenu?) -> Unit = {},
    /** The form that is open: a new map, or a tag. Only people who may change the map ([canAdd]) get the tag's. */
    form: SheetForm? = null,
    onForm: (SheetForm?) -> Unit = {},
    onNewMap: (name: String, icon: String, done: (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
    onSaveTag: (tag: PinTag?, draft: TagDraft, done: (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
    signedIn: Boolean = true,
    person: String? = null,
    avatar: String? = null,
    unread: Int = 0,
    onProfile: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onFit: () -> Unit = {},
    search: SearchState? = null,
    /** What is typed in the search, or null to close it. */
    onSearch: (String?) -> Unit = {},
    onFoundPin: (FoundPin) -> Unit = {},
    onFoundPlace: (Place) -> Unit = {},
    onFoundMap: (MapChoice) -> Unit = {},
    onFoundPerson: (FoundPerson) -> Unit = {},
    onCommand: (SearchCommand) -> Unit = {},
    /** A place picked from the search, named in a card over the top; [placing] while a pin is made there. */
    place: Place? = null,
    placing: AddingPin? = null,
    onClosePlace: () -> Unit = {},
    onAddAtPlace: () -> Unit = {},
    /** The "My location" button, which needs to know when a sheet covers it (see [LocateButton]). */
    locate: @Composable (covered: Boolean) -> Unit = {},
    /** Draws the map; [covered] is how much of its lower part the open pin's sheet hides. */
    map: @Composable (covered: Dp) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The open category's card stands where the timeline would.
        val exploring = explore?.category?.takeIf { search == null && adding == null }
        val expanded = timeline?.expanded == true && adding == null && exploring == null
        val below = VIEW_TABS_ROOM + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
        // What the open timeline takes from the map, and how far it lifts the controls.
        // The panel slides up from the bottom and down again, and the map and its controls move with it.
        val docked = min(TIMELINE_MOST, maxHeight * TIMELINE_PART) + below
        val dock by animateDpAsState(
            if (expanded) docked else 0.dp,
            animationSpec = tween(SHEET_SLIDE_MILLIS),
            label = "timeline",
        )
        val lift = (dock - below).coerceAtLeast(0.dp)
        val sheetHeight = maxHeight * PIN_SHEET_PART
        val exploreDetailHeight = maxHeight * EXPLORE_DETAIL_PART
        val explorePanelMost = maxHeight * EXPLORE_PANEL_PART
        Box(Modifier.fillMaxSize().padding(bottom = dock)) {
            map(
                when {
                    pin != null -> (sheetHeight - dock).coerceAtLeast(0.dp)
                    // About what the details of a result hide.
                    explore?.selected != null -> exploreDetailHeight
                    else -> 0.dp
                },
            )
        }
        if (dock > 0.dp && timeline != null) {
            TimelineDock(
                timeline.items,
                timeline.empty,
                activeId = pin?.id,
                colors = colors,
                below = below,
                onSelect = onTimelinePin,
                photo = photo,
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = docked - dock).fillMaxWidth().height(docked),
            )
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Straight on the map, as on the web's phone map, in the colors that suit the map below it.
                Image(
                    painterResource(if (darkMap(open.style)) R.drawable.logo_dark else R.drawable.logo),
                    contentDescription = "Curolia",
                    modifier = Modifier.size(40.dp),
                )
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    MapNameButton(open.name, open.emoji, Modifier.weight(1f, fill = false)) { onMenu(MapMenu.Maps) }
                    // Someone else's map has no settings to open.
                    if (signedIn && maps.any { it.id == open.id }) MapSettingsButton(inkOnMap(open.style)) { onNavigate("${open.path}/settings") }
                    if (owner?.id != null) OwnerMenu(open.id, owner.id, owner.name, inkOnMap(open.style))
                }
                // Signed out, on someone's public map, there is no account to show.
                AccountButton(avatar.takeIf { signedIn }, if (signedIn) unread else 0, photo) { if (signedIn) onMenu(MapMenu.Account) else onNavigate("/login") }
            }
            // The card of a place found with the search takes the same spot.
            if (explore != null && search == null && adding == null && (place == null || pin != null)) {
                ExploreChips(explore, Modifier.align(Alignment.TopStart).padding(top = ROUND_BUTTON_SIZE + 8.dp))
            }
            // The keyboard would push the bottom controls up into the search results.
            if (search == null && adding == null) {
                ViewTabs(MapView.Map, open.path, onNavigate, Modifier.align(Alignment.BottomCenter), open.views)
            }
        }
        if (adding != null) AddPinHere(adding, onCancel = { onAdding(false) }, onAddHere = onAddHere)
        if (timeline != null && search == null && adding == null && pin == null && exploring == null) {
            TimelineHandle(
                expanded,
                onTimeline,
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    // Open, its lower edge is the panel's upper edge.
                    .padding(bottom = if (expanded) VIEW_TABS_ROOM + lift - 1.dp else VIEW_TABS_ROOM),
            )
        }
        if (pin == null && search == null && adding == null && exploring == null) {
            // In line with the view switch, or above the timeline when that is open.
            val bottom = if (expanded) VIEW_TABS_ROOM + lift + 12.dp else cornerButtonBottom(maxWidth)
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 12.dp, bottom = bottom),
            ) {
                CreditsButton(open.style) { onMenu(MapMenu.Credits) }
                RoundButton(Icons.Filled.Search, "Search") { onSearch("") }
            }
            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 12.dp, bottom = bottom),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canAdd) RoundButton(Icons.Filled.Add, "Add pin") { onAdding(true) }
                // Without tags there is nothing to filter by, but someone who may change the map can make the first.
                if (tags.isNotEmpty() || canAdd) {
                    TagFilterButton("Tag filters", filter.size) { onMenu(MapMenu.Tags) }
                }
                RoundButton(FitIcon, "Fit pins", onFit)
                locate(menu != null || group != null || form != null || markerMenu != null || explore?.selected != null)
            }
        }
        if (explore != null) {
            SlidingSheet(exploring.takeIf { pin == null }) { category ->
                ExplorePanel(explore, category, most = explorePanelMost, below = VIEW_TABS_ROOM, onEntry = onExploreEntry)
            }
        }
        // Over the timeline too, when that is open.
        // It stays for the last pin while it slides away.
        var sheetPin by remember(open.id) { mutableStateOf<PinDetail?>(null) }
        if (pin != null) sheetPin = pinDetail?.takeIf { it.id == pin.id } ?: pin.known()
        sheetPin?.let { shown ->
            PinSheet(
                shown,
                closing = pin == null,
                onClosed = { sheetPin = null },
                height = sheetHeight,
                full = maxHeight,
                onOpen = { onNavigate("${open.path}/pin/${shown.slug}") },
                onClose = onClosePin,
                onEdit = if (canAdd) ({ onNavigate("${open.path}/pin/${shown.slug}/edit") }) else null,
                onNeighbor = onNeighborPin,
                neighbor = neighborPin,
                onReact = onReact,
                photo = photo,
            )
        }
        SlidingSheet(group.takeIf { colors != null }) { group -> if (colors != null) GroupSheet(group, colors, onPickPin, onCloseGroup) }
        SlidingSheet(markerMenu) { marked -> MarkerSheet(marked, tags, canAdd, onMarkerChoice) }
        if (explore != null) {
            SlidingSheet(explore.selected) { entry ->
                ExploreDetail(entry, canSave = canAdd, saving = explore.saving, problem = explore.problem, onSave = { onExploreSave(entry) }) { explore.selected = null }
            }
        }
        SlidingSheet(menu) { menu ->
            when (menu) {
            MapMenu.Maps -> MapsSheet(open.id, open.name, maps, onNavigate, onNew = { onForm(SheetForm.NewMap) }) { onMenu(null) }
            MapMenu.Tags -> TagsSheet(
                tags,
                filter,
                onFilter,
                onNew = if (canAdd) ({ onForm(SheetForm.newTag()) }) else null,
                onEdit = if (canAdd) ({ onForm(SheetForm.edit(it)) }) else null,
            ) { onMenu(null) }
            MapMenu.Account -> AccountSheet(person, unread, onNavigate, onProfile, onAbout = { onMenu(MapMenu.About) }, onSignOut) { onMenu(null) }
            MapMenu.About -> AboutSheet(BuildConfig.VERSION_NAME, onNavigate) { onMenu(null) }
            MapMenu.Credits -> CreditsSheet(open) { onMenu(null) }
            }
        }
        if (place != null && search == null && adding == null && pin == null && menu == null && group == null) {
            FoundPlaceCard(place, onClosePlace, onAddAtPlace.takeIf { canAdd }, adding = placing?.sending == true, problem = placing?.problem)
        }
        FormSheets(form, onForm, onNewMap, onSaveTag)
        if (search != null && colors != null) SearchPanel(search, colors, onSearch, onCommand, onFoundMap, onFoundPerson, onFoundPin, onFoundPlace, photo)
    }
}

/** What the forms say when their work did not go through. */
internal const val NEW_MAP_FAILED = "Could not create the map. Try again."
internal const val TAG_FAILED = "Could not save the tag. Try again."

/** Saves a tag's form off the main thread; gives why it failed, or null when it worked. */
internal suspend fun saveTag(source: TagSource, mapId: String, tag: PinTag?, draft: TagDraft): String? =
    withContext(Dispatchers.IO) { runCatching { source.save(mapId, tag, draft) } }.fold(
        onSuccess = {
            Log.i("CuroliaTags", if (tag == null) "Tag added" else "Tag changed")
            null
        },
        onFailure = {
            Log.w("CuroliaTags", "Could not save the tag", it)
            TAG_FAILED
        },
    )

/**
 * A marker over the middle of the map and, at the bottom, the button that puts a new pin there.
 */
@Composable
private fun BoxScope.AddPinHere(adding: AddingPin, onCancel: () -> Unit, onAddHere: () -> Unit) {
    // The marker's tip, not its middle, is on the spot.
    Icon(
        Icons.Filled.Place,
        contentDescription = if (adding.moving != null) "The pin's new place" else "The new pin's place",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.align(Alignment.Center).size(44.dp).offset(y = (-20).dp),
    )
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp)
            .fillMaxWidth()
            .floating(RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            adding.problem ?: "Move the map until the marker is on the right place.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (adding.problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FormOutlinedButton(onClick = onCancel, enabled = !adding.sending) { Text("Cancel") }
            FormButton(onClick = onAddHere, enabled = !adding.sending, modifier = Modifier.weight(1f)) {
                Text(
                    when {
                        adding.moving != null -> if (adding.sending) "Moving…" else "Move pin here"
                        else -> if (adding.sending) "Adding…" else "Add pin here"
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

/** How long a sheet takes to slide up or down. */
private const val SHEET_SLIDE_MILLIS = 220

/**
 * Where a [ListSheet] stands: it slides up from the bottom when [open] gets a value and down again
 * when that becomes null, whichever way it was closed. The sheet is drawn for the last value meanwhile.
 */
@Composable
internal fun <T : Any> BoxScope.SlidingSheet(open: T?, sheet: @Composable BoxScope.(T) -> Unit) {
    var last by remember { mutableStateOf(open) }
    if (open != null) last = open
    AnimatedVisibility(
        visible = open != null,
        modifier = Modifier.matchParentSize(),
        enter = slideInVertically(tween(SHEET_SLIDE_MILLIS)) { it },
        exit = slideOutVertically(tween(SHEET_SLIDE_MILLIS)) { it },
    ) {
        Box(Modifier.fillMaxSize()) { last?.let { sheet(it) } }
    }
}

/** A list to pick from, in a sheet over the bottom half at most, or [maxHeight] of the screen. A tap beside it closes it. */
@Composable
internal fun BoxScope.ListSheet(title: String, onClose: () -> Unit, maxHeight: Float = 0.5f, rows: LazyListScope.() -> Unit) {
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClickLabel = "Close", onClick = onClose),
    )
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(maxHeight)
            .wrapContentHeight(Alignment.Bottom)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 8.dp), content = rows)
    }
}

/** One row of a [ListSheet]: something in front, a name, and a check mark when it is the chosen one. */
@Composable
internal fun SheetRow(
    name: String,
    onClick: () -> Unit,
    checked: Boolean = false,
    /** A second, smaller line under the name. */
    detail: String? = null,
    /** What stands at the end of the row, such as a badge. */
    trail: (@Composable () -> Unit)? = null,
    lead: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        lead()
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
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
        if (checked) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
        trail?.invoke()
    }
}

/** The pins of a group that cannot be pulled apart. */
@Composable
private fun BoxScope.GroupSheet(
    pins: List<MapPin>,
    colors: MarkerColors,
    onPick: (MapPin) -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current.density
    ListSheet(if (pins.size == 1) "1 pin here" else "${pins.size} pins here", onClose) {
        items(pins, key = { it.id }) { pin ->
            SheetRow(pin.name, onClick = { onPick(pin) }) {
                val face = remember(pin.look, colors, density) { markerBitmap(pin.look, colors, density).asImageBitmap() }
                // The picture has room for a badge around the face; pull the rows together again.
                Image(face, contentDescription = null, modifier = Modifier.requiredSize(MARKER_IMAGE_SIDE.dp).size(40.dp))
            }
        }
    }
}

/** The maps to switch to, as in the web app's map picker. On someone else's map it only leads home. */
@Composable
internal fun BoxScope.MapsSheet(
    openId: String,
    openName: String,
    maps: List<MapChoice>,
    onNavigate: (String) -> Unit,
    /** Opens the form for a new map, as the web's "New map…" below the person's own maps. */
    onNew: (() -> Unit)? = null,
    onClose: () -> Unit,
) {
    val go = { path: String ->
        onClose()
        onNavigate(path)
    }
    val own = maps.any { it.id == openId }
    ListSheet(if (own) "Maps" else openName, onClose) {
        if (own) {
            items(maps, key = { it.id }) { map ->
                SheetRow(map.name, checked = map.id == openId, onClick = { if (map.id == openId) onClose() else go(map.path) }) {
                    Text(map.emoji, style = MaterialTheme.typography.titleMedium)
                }
            }
            if (onNew != null) {
                item {
                    SheetRow("New map…", onClick = onNew) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            item {
                SheetRow("Back to my maps", onClick = { go(maps.firstOrNull()?.path ?: "/") }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Whether the map drawn in [style] is dark, whatever the theme: satellite always is, the street map never. */
@Composable
private fun darkMap(style: String): Boolean = when (style) {
    "satellite" -> true
    "street" -> false
    else -> MaterialTheme.colorScheme.background.luminance() < 0.5f
}

/** Where the map comes from, in place of MapLibre's own logo and button. */
@Composable
private fun CreditsButton(style: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = darkMap(style)
    // As wide as the search button below it, so that the two line up; the icon itself stays small.
    Box(modifier.size(ROUND_BUTTON_SIZE).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(20.dp).background((if (dark) Color.Black else Color.White).copy(alpha = 0.5f), CircleShape))
        Icon(
            Icons.Outlined.Info,
            contentDescription = "Map credits",
            tint = (if (dark) Color.White else Color.Black).copy(alpha = 0.75f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Who the map is from and the address that says more, as in the web's About dialog. */
internal data class MapCredit(val name: String, val detail: String, val address: String)

/** [terrain] and [labels] are the street map's hills and the satellite map's place names, which have sources of their own. */
internal fun mapCredits(style: String, terrain: Boolean = false, labels: Boolean = false): List<MapCredit> {
    val vector = style != "satellite" || labels
    return listOfNotNull(
        MapCredit("Esri", "Satellite imagery © Esri", "https://www.esri.com/en-us/legal/terms/full-master-agreement").takeIf { style == "satellite" },
        MapCredit("OpenStreetMap", "© OpenStreetMap contributors", "https://www.openstreetmap.org/copyright").takeIf { vector },
        MapCredit("OpenFreeMap", "Map tiles and styles", "https://openfreemap.org").takeIf { vector },
        MapCredit("OpenMapTiles", "Map design © OpenMapTiles", "https://www.openmaptiles.org/").takeIf { vector },
        MapCredit("Mapterhorn", "Terrain heights", "https://mapterhorn.com/attribution").takeIf { terrain },
        MapCredit("MapLibre", "Draws the map", "https://maplibre.org"),
    )
}

@Composable
private fun BoxScope.CreditsSheet(open: OpenMap, onClose: () -> Unit) {
    val browser = LocalUriHandler.current
    ListSheet("About this map", onClose) {
        items(mapCredits(open.style, terrain = open.terrain != null, labels = open.labelsStyle != null), key = { it.name }) { credit ->
            SheetRow(credit.name, detail = credit.detail, onClick = { browser.openUri(credit.address) }) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The web app's account menu on a phone, with the same rows in the same order. */
@Composable
internal fun BoxScope.AccountSheet(person: String?, unread: Int, onNavigate: (String) -> Unit, onProfile: () -> Unit, onAbout: () -> Unit, onSignOut: () -> Unit, onClose: () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val go = { path: String ->
        onClose()
        onNavigate(path)
    }
    // A short menu shows all of its rows: half of a small screen would hide "Sign out".
    ListSheet(person ?: "Account", onClose, maxHeight = 0.85f) {
        item {
            SheetRow(
                "Profile",
                onClick = {
                    onClose()
                    onProfile()
                },
            ) { Icon(Icons.Filled.Person, contentDescription = null, tint = tint) }
        }
        item {
            SheetRow("Notifications", onClick = { go("/notifications") }, trail = if (unread > 0) ({ UnreadBadge(unread) }) else null) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = tint)
            }
        }
        item { SheetRow("Settings", onClick = { go("/settings") }) { Icon(Icons.Filled.Settings, contentDescription = null, tint = tint) } }
        item { SheetRow("Plugins", onClick = { go("/plugins") }) { Icon(Icons.Filled.Build, contentDescription = null, tint = tint) } }
        item { SheetRow("What's new", onClick = { go("/whats-new") }) { Icon(Icons.Filled.Star, contentDescription = null, tint = tint) } }
        item { SheetRow("About", onClick = onAbout) { Icon(Icons.Filled.Info, contentDescription = null, tint = tint) } }
        item {
            SheetRow(
                "Sign out",
                onClick = {
                    onClose()
                    onSignOut()
                },
            ) { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = tint) }
        }
    }
}

/**
 * The map's tags, as the web's tag menu. Pins with any of the chosen tags stay on the map.
 * People who may change the map get a pencil on each tag ([onEdit]) and "New tag…" ([onNew]).
 */
@Composable
internal fun BoxScope.TagsSheet(
    tags: List<PinTag>,
    filter: Set<String>,
    onFilter: (Set<String>) -> Unit,
    onNew: (() -> Unit)? = null,
    onEdit: ((PinTag) -> Unit)? = null,
    onClose: () -> Unit,
) {
    ListSheet("Filter by tag", onClose) {
        if (tags.isEmpty()) {
            item {
                Text(
                    "No tags yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
            }
        }
        items(tags, key = { it.id }) { tag ->
            val chosen = tag.id in filter
            SheetRow(
                tag.name,
                checked = chosen,
                onClick = { onFilter(if (chosen) filter - tag.id else filter + tag.id) },
                trail = if (onEdit != null) {
                    {
                        IconButton(onClick = { onEdit(tag) }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit tag ${tag.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                } else {
                    null
                },
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(tag.color?.let { Color(it) } ?: MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center,
                ) {
                    if (tag.emoji != null) Text(tag.emoji, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (filter.isNotEmpty()) {
            item {
                SheetRow("Show all pins", onClick = { onFilter(emptySet()) }) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (onNew != null) {
            item {
                SheetRow("New tag…", onClick = onNew) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** How far the pin sheet must be dragged before it opens the pin's page or closes. */
private val SHEET_DRAG = 56.dp

/** The pin sheet takes this part of the screen (see **Phone bottom sheets** in AGENTS.md). */
private const val PIN_SHEET_PART = 0.5f

/** About the part of the screen the details of an Explore result take. */
private const val EXPLORE_DETAIL_PART = 0.3f

/** How long the sheet takes to come up, to grow to the whole screen and to go. */
private const val SHEET_MILLIS = 220

/**
 * The open pin over the lower half of the map, with the details of the pin's page. It slides up
 * when it opens. Dragged up it grows with the finger, and let go far enough it grows to the whole
 * screen and the pin's page takes over; so do its handle and a tap on a photo. Dragged down it
 * goes with the finger and closes; closed in any other way ([closing]) it slides down too, and then
 * calls [onClosed]. The map above it stays usable, and a tap there closes the sheet.
 */
@Composable
private fun BoxScope.PinSheet(
    pin: PinDetail,
    closing: Boolean,
    onClosed: () -> Unit,
    /** How high the sheet is at rest, and how high the whole screen is. */
    height: Dp,
    full: Dp,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onEdit: (() -> Unit)?,
    onNeighbor: (slug: String) -> Unit,
    neighbor: (slug: String) -> PinDetail?,
    onReact: (String) -> Unit,
    photo: @Composable (url: String, Modifier) -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val density = LocalDensity.current
    val threshold = with(density) { SHEET_DRAG.toPx() }
    val rest = with(density) { height.toPx() }
    val room = with(density) { (full - height).toPx() }
    val scope = rememberCoroutineScope()
    // How far the sheet is from its place at rest: below it while it comes up or is dragged
    // down, above it (less than nothing) while it is dragged up.
    // Plain state, set as the finger moves: a drag that is still being handed over must not
    // stop the slide that follows it, which left the sheet where the finger let go.
    var moved by remember { mutableFloatStateOf(rest) }
    suspend fun slideTo(to: Float) = animate(moved, to, animationSpec = tween(SHEET_MILLIS)) { value, _ -> moved = value }
    LaunchedEffect(closing) {
        slideTo(if (closing) rest else 0f)
        if (closing) onClosed()
    }
    val openNow by rememberUpdatedState(onOpen)
    val closeNow by rememberUpdatedState(onClose)
    val inFront by rememberUpdatedState(LocalScreenInFront.current)
    fun open() {
        scope.launch {
            slideTo(-room)
            openNow()
            // The sheet stays whole until the pin's page covers it, so nothing jumps in between;
            // back from the page, it is at its half again.
            withTimeoutOrNull(SHEET_BACK_MILLIS) { snapshotFlow { inFront }.first { !it } }
            delay(SHEET_BACK_MILLIS)
            moved = 0f
        }
    }
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(height + with(density) { (-moved).coerceAtLeast(0f).toDp() })
            .offset { IntOffset(0, moved.coerceAtLeast(0f).roundToInt()) }
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { by -> moved = (moved + by).coerceIn(-room, rest) },
                onDragStopped = {
                    when {
                        moved < -threshold -> open()
                        moved > threshold -> {
                            slideTo(rest)
                            closeNow()
                        }
                        else -> slideTo(0f)
                    }
                },
            )
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        // Laid out at its own height and cut off at the sheet's; the page shows the rest.
        val context = LocalContext.current
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), enabled = false), propagateMinConstraints = true) {
            PinDetails(
                pin,
                onBack = null,
                onClose = onClose,
                onEdit = onEdit,
                onPin = onNeighbor,
                neighbor = neighbor,
                grown = { if (room > 0f) -moved / room else 0f },
                onLink = { open() },
                // The way there opens at once, as on the web's sheet.
                onDirections = { address -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) } },
                photo = { item, modifier, _ -> photo(item.url, modifier) },
                onPhoto = { open() },
                ground = MaterialTheme.colorScheme.surface,
                onReact = onReact,
            )
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(width = 72.dp, height = 24.dp)
                .clickable(onClickLabel = "Open pin", onClick = ::open)
                .semantics { contentDescription = "Open pin" },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    // On a cover photo the handle is light, as the buttons beside it.
                    .background(if (pin.cover != null) MaterialTheme.colorScheme.surface.copy(alpha = 0.92f) else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/** How long the pin's page takes to cover the map, after which the sheet goes back to its half unseen. */
private const val SHEET_BACK_MILLIS = 400L

/** What the map knows of a pin, for the sheet until the pin's own details have been read. */
private fun MapPin.known(cover: String? = null) = PinDetail(
    id, slug, title, date, endDate, description, tags = tags,
    // A pin with photos keeps the cover's room from the start, also before its address is known.
    photos = if (hasPhoto) listOf(PinPhoto("", cover.orEmpty())) else emptyList(),
)

/** A tag in its own color, as on the web's pin. */
@Composable
internal fun TagChip(tag: PinTag) {
    val fill = tag.color?.let { Color(it) } ?: MaterialTheme.colorScheme.secondary
    // Like the web: dark text on light tag colors, light text on dark ones.
    val ink = when {
        tag.color == null -> MaterialTheme.colorScheme.onSecondary
        // The theme's background is the dark one of the pair in dark mode, and the light one otherwise.
        needsDarkText(tag.color) != needsDarkText(MaterialTheme.colorScheme.background.toArgb()) -> MaterialTheme.colorScheme.background
        else -> MaterialTheme.colorScheme.onBackground
    }
    Text(
        listOfNotNull(tag.emoji, tag.name).joinToString(" "),
        style = MaterialTheme.typography.labelMedium,
        color = ink,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(fill).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
internal fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape): Modifier =
    shadow(6.dp, shape)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)

/** A small number on a button or at the end of a row. */
@Composable
private fun CountBadge(count: String, modifier: Modifier = Modifier) {
    Text(
        count,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        textAlign = TextAlign.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 18.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/** How many notifications are unread, on the account button and in its menu. */
@Composable
private fun UnreadBadge(unread: Int, modifier: Modifier = Modifier) {
    val spoken = if (unread == 1) "1 unread notification" else "$unread unread notifications"
    CountBadge(if (unread > 9) "9+" else unread.toString(), modifier.semantics { contentDescription = spoken })
}

/** The size of the round buttons over the map. */
internal val ROUND_BUTTON_SIZE = 44.dp

@Composable
internal fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.floating(CircleShape).clickable(onClick = onClick).size(ROUND_BUTTON_SIZE), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface)
    }
}

/** The map's name at the top of the map, the blog and the gallery, which opens the list of maps. */
@Composable
internal fun MapNameButton(name: String, emoji: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .floating(RoundedCornerShape(50))
            .clickable(onClickLabel = "Select map", onClick = onClick)
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emoji != null) Text(emoji)
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** The person's picture, or a drawn person without one, with the number of unread notifications on its corner. */
@Composable
internal fun AccountButton(avatar: String?, unread: Int, photo: @Composable (String, Modifier) -> Unit, onClick: () -> Unit) {
    Box {
        if (avatar != null) {
            // The person's own picture, as on the web's account button.
            Box(
                Modifier.floating(CircleShape).clickable(onClickLabel = "Account", onClick = onClick).size(ROUND_BUTTON_SIZE).semantics { contentDescription = "Account" },
                contentAlignment = Alignment.Center,
            ) {
                // Stays in view when the address has no picture: Gravatar knows only some people.
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                photo(avatar, Modifier.fillMaxSize().clip(CircleShape))
            }
        } else {
            RoundButton(Icons.Filled.Person, "Account", onClick)
        }
        if (unread > 0) UnreadBadge(unread, Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp))
    }
}

/** The gear right of the map's name. It has no background of its own, so that it reads as part of the name. */
@Composable
internal fun MapSettingsButton(ink: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(ROUND_BUTTON_SIZE)) {
        Icon(Icons.Filled.Settings, contentDescription = "Map settings", tint = ink)
    }
}

/** What is drawn right on the map is dark or light as the map asks: only its automatic style follows the theme. */
@Composable
private fun inkOnMap(style: String): Color = (if (darkMap(style)) DarkColors else LightColors).cardForeground

/** Opens the tags to filter by, with the number of chosen ones on its corner; the map's and the lists'. */
@Composable
internal fun TagFilterButton(label: String, chosen: Int, onClick: () -> Unit) {
    Box {
        RoundButton(TagIcon, label, onClick)
        if (chosen > 0) CountBadge(chosen.toString(), Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp))
    }
}

/** The views a map has turned on, from the web app's list such as `map,gallery`; all of them without one. */
fun parseViews(text: String?): Set<MapView> =
    text?.split(',')?.mapNotNull { name -> MapView.entries.firstOrNull { it.segment == "/$name" } }?.toSet()?.ifEmpty { null } ?: MapView.entries.toSet()

/** The ways to look at a map, as the web's addresses name them. */
enum class MapView(val label: String, val segment: String) {
    Map("Map", "/map"),
    Blog("Blog", "/blog"),
    Gallery("Gallery", "/gallery"),
}

/** The switch between the map, its blog and its gallery, which floats at the bottom of each. */
@Composable
internal fun ViewTabs(
    selected: MapView,
    mapPath: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** The views this map has turned on; a map with one view has no switch. */
    views: Set<MapView> = MapView.entries.toSet(),
) {
    if ((views + selected).size < 2) return
    Row(modifier.floating(RoundedCornerShape(50)).padding(4.dp)) {
        for (view in MapView.entries.filter { it in views || it == selected }) {
            ViewTab(view.label, selected = view == selected) { if (view != selected) onNavigate(mapPath + view.segment) }
        }
    }
}

@Composable
private fun ViewTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

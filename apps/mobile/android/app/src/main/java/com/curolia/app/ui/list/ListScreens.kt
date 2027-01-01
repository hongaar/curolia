package com.curolia.app.ui.list

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.data.Changes
import com.curolia.app.nav.LocalScreenInFront
import com.curolia.app.ui.map.ListSheet
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.SheetRow
import com.curolia.app.ui.map.TagFilters
import com.curolia.app.ui.map.TagIcon
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.TagsSheet
import com.curolia.app.ui.map.ViewTabs
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.Icons
import com.curolia.app.ui.map.MapsSheet
import com.curolia.app.ui.map.RoundButton
import com.curolia.app.ui.map.MapChoice
import com.curolia.app.ui.map.pinDates
import com.curolia.app.ui.pin.MarkdownText
import com.curolia.app.ui.pin.PhotoGrid
import com.curolia.app.ui.pin.PinPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ListState {
    data object Loading : ListState
    data object Failed : ListState
    data class Loaded(val pins: List<ListPin>) : ListState
}

/** Room under the list for the switch between the views, which floats over it. */
private val UNDER_TABS = 84.dp

/** Where the phone keeps each map's order between visits, as the web keeps it in the browser. */
private const val SORTS = "list-sorts"

/** The blog or the gallery of a map with its data. */
@Composable
fun ListRoute(view: MapView, map: ListMap, source: ListSource, maps: List<MapChoice> = emptyList(), onNavigate: (path: String) -> Unit) {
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

    ListScreen(
        view = view,
        map = map,
        maps = maps,
        state = state,
        onNavigate = onNavigate,
        onRetry = { attempt++ },
        onLink = { address ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
        },
        photo = { photo, modifier, _ ->
            AsyncImage(model = photo.url, contentDescription = "Photo", contentScale = ContentScale.Crop, modifier = modifier)
        },
        sort = sort,
        onSort = {
            sort = it
            kept.edit().putString(map.id, it.stored).apply()
        },
        filter = TagFilters.of(map.id),
        onFilter = { TagFilters.choose(map.id, it) },
    )
}

/** The lists that open from the header. */
enum class ListMenu { Order, Tags, Maps }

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
    /** Draws a photo; the screen itself loads nothing. */
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    sort: ListSort = ListSort(),
    onSort: (ListSort) -> Unit = {},
    filter: Set<String> = emptySet(),
    onFilter: (Set<String>) -> Unit = {},
    /** The list that is open from the start, for pictures of this screen. */
    opened: ListMenu? = null,
    /** The person's maps to switch to, as on the map. */
    maps: List<MapChoice> = emptyList(),
) {
    var menu by remember { mutableStateOf(opened) }
    val onPin: (ListPin) -> Unit = { onNavigate("${map.path}/pin/${it.slug}") }
    val all = (state as? ListState.Loaded)?.pins.orEmpty()
    val tags = remember(all) { tagsOf(all) }
    // Only tags that pins carry count, so a filter never leaves the list empty.
    val chosen = remember(filter, tags) { filter.intersect(tags.map { it.id }.toSet()) }
    BackHandler(enabled = LocalScreenInFront.current && menu != null) { menu = null }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val pins = remember(all, sort, chosen) { orderedPins(pinsWithTags(all, chosen), sort) }
            // The gallery's grid already keeps its distance from the sides.
            val header: @Composable () -> Unit = {
                ListHeader(
                    inset = if (view == MapView.Gallery && pins.isNotEmpty()) 0.dp else 16.dp,
                    map = map,
                    onMaps = { menu = ListMenu.Maps },
                    // Someone else's map has no settings to open.
                    onSettings = if (maps.any { it.id == map.id }) ({ onNavigate("${map.path}/settings") }) else null,
                    sort = sort.takeIf { all.size > 1 },
                    onOrder = { menu = ListMenu.Order },
                    onDirection = { onSort(sort.copy(newestFirst = !sort.newestFirst)) },
                    chosenTags = chosen.size.takeIf { tags.isNotEmpty() },
                    onTags = { menu = ListMenu.Tags },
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
                view == MapView.Gallery -> Gallery(pins, header, onPin, photo)
                else -> Blog(pins, header, onPin, onLink, photo)
            }
            ViewTabs(view, map.path, onNavigate, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp), map.views)
        }
        when (menu) {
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
            ListMenu.Tags -> TagsSheet(tags, chosen, onFilter) { menu = null }
            ListMenu.Maps -> MapsSheet(map.id, map.name, maps, onNavigate) { menu = null }
            null -> Unit
        }
    }
}

@Composable
private fun ListHeader(
    inset: Dp,
    map: ListMap,
    /** Opens the list of maps to switch to. */
    onMaps: () -> Unit,
    /** Opens the map's settings, or null when the person has none to open. */
    onSettings: (() -> Unit)?,
    /** The order to show and change, or null when there is nothing to order. */
    sort: ListSort?,
    onOrder: () -> Unit,
    onDirection: () -> Unit,
    /** How many tags are chosen, or null when the map's pins have no tags. */
    chosenTags: Int?,
    onTags: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = 20.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // The map's name opens the list of maps, as it does on the map.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Select map", onClick = onMaps),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        map.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // At the top right, as on the map.
            if (onSettings != null) RoundButton(Icons.Filled.Settings, "Map settings", onSettings)
        }
        if (map.description != null) {
            Text(map.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (sort != null || chosenTags != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The tags' button is measured first, so a long order never squeezes it.
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sort != null) {
                        // No arrow on it: the three must fit beside each other on a narrow phone.
                        HeaderChoice(sort.order.label, "Change the order", onOrder)
                        HeaderChoice(sort.directionLabel, "Change the direction", onDirection)
                    }
                }
                if (chosenTags != null) {
                    HeaderChoice(
                        // Just the number once tags are chosen, so that the row fits a narrow phone.
                        if (chosenTags == 0) "Tags" else chosenTags.toString(),
                        "Filter by tag",
                        onTags,
                        chosen = chosenTags > 0,
                        lead = { Icon(TagIcon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
    }
}

/** One of the header's choices, as a small pill that opens or changes it. */
@Composable
private fun HeaderChoice(
    label: String,
    action: String,
    onClick: () -> Unit,
    chosen: Boolean = false,
    lead: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(50)
    val ink = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
    CompositionLocalProvider(LocalContentColor provides ink) {
        Row(
            Modifier
                .clip(shape)
                .background(if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                .border(1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                .clickable(onClickLabel = action, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            lead()
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** The pins as cards in two columns, each as tall as its cover photo asks. */
@Composable
private fun Gallery(
    pins: List<ListPin>,
    header: @Composable () -> Unit,
    onPin: (ListPin) -> Unit,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = UNDER_TABS),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 10.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) { header() }
        items(pins, key = { it.id }) { pin -> GalleryCard(pin, onClick = { onPin(pin) }, photo) }
    }
}

@Composable
private fun GalleryCard(pin: ListPin, onClick: () -> Unit, photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick),
    ) {
        if (pin.cover != null) {
            photo(
                pin.cover,
                Modifier.fillMaxWidth().aspectRatio(pin.cover.shape.coerceIn(0.66f, 1.8f)).background(MaterialTheme.colorScheme.surfaceVariant),
                false,
            )
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                pin.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val facts = listOfNotNull(pinDates(pin.date, pin.endDate), photoCount(pin.photos.size))
            if (facts.isNotEmpty()) {
                Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The pins as stories under each other: title, days, tags, text and photos. */
@Composable
private fun Blog(
    pins: List<ListPin>,
    header: @Composable () -> Unit,
    onPin: (ListPin) -> Unit,
    onLink: (String) -> Unit,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = UNDER_TABS)) {
        item { header() }
        items(pins, key = { it.id }) { pin ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open pin") { onPin(pin) }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        pin.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    pinDates(pin.date, pin.endDate)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (pin.tags.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (tag in pin.tags) TagChip(tag)
                    }
                }
                if (pin.description != null) MarkdownText(pin.description, onLink)
                // A tap on a photo opens the pin, where photos open over the whole screen.
                if (pin.photos.isNotEmpty()) PhotoGrid(pin.photos, photo, onPhoto = { onPin(pin) })
            }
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

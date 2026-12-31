package com.curolia.app.ui.list

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.curolia.app.ui.map.MapView
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.ViewTabs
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

/** The blog or the gallery of a map with its data. */
@Composable
fun ListRoute(view: MapView, map: ListMap, source: ListSource, onNavigate: (path: String) -> Unit) {
    var state by remember(map.id) { mutableStateOf<ListState>(ListState.Loading) }
    var attempt by remember(map.id) { mutableIntStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(map.id, attempt) {
        state = ListState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { ListState.Loaded(source.pins(map.id)) }.getOrDefault(ListState.Failed)
        }
    }

    ListScreen(
        view = view,
        map = map,
        state = state,
        onNavigate = onNavigate,
        onRetry = { attempt++ },
        onLink = { address ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
        },
        photo = { photo, modifier, _ ->
            AsyncImage(model = photo.url, contentDescription = "Photo", contentScale = ContentScale.Crop, modifier = modifier)
        },
    )
}

/**
 * Android's version of `apps/web/src/pages/blog-page.tsx` and `gallery-page.tsx`: the map's pins
 * as stories to read, or as cards with their cover photo.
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
) {
    var newestFirst by rememberSaveable(map.id) { mutableStateOf(false) }
    val sort = ListSort(newestFirst = newestFirst)
    val onPin: (ListPin) -> Unit = { onNavigate("${map.path}/pin/${it.slug}") }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // The gallery's grid already keeps its distance from the sides.
        val header: @Composable () -> Unit = {
            ListHeader(if (view == MapView.Gallery && state is ListState.Loaded && state.pins.isNotEmpty()) 0.dp else 16.dp, map, sort.directionLabel.takeIf { state is ListState.Loaded && state.pins.size > 1 }) { newestFirst = !newestFirst }
        }
        when (state) {
            ListState.Loading -> Column { header(); Message("Loading…") }
            ListState.Failed -> Column {
                header()
                Message("The pins could not be loaded.")
                TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
            }
            is ListState.Loaded -> {
                val pins = remember(state.pins, sort) { orderedPins(state.pins, sort) }
                when {
                    pins.isEmpty() -> Column { header(); Message("No pins on this map yet.") }
                    view == MapView.Gallery -> Gallery(pins, header, onPin, photo)
                    else -> Blog(pins, header, onPin, onLink, photo)
                }
            }
        }
        ViewTabs(view, map.path, onNavigate, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
}

@Composable
private fun ListHeader(inset: Dp, map: ListMap, direction: String?, onDirection: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = 20.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            map.name,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (map.description != null) {
            Text(map.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (direction != null) {
            Text(
                direction,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClickLabel = "Change the order", onClick = onDirection)
                    .padding(vertical = 6.dp),
            )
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
                        fontWeight = FontWeight.SemiBold,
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

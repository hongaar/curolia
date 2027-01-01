package com.curolia.app.ui.pin

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.pinDates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LOG_TAG = "CuroliaPin"

sealed interface PinState {
    data object Loading : PinState
    data object Failed : PinState
    data class Loaded(val pin: PinDetail) : PinState
}

/** The pin's page with its data. */
@Composable
fun PinRoute(
    id: String,
    /** The address of the web screen that changes this pin, or null when the person may not. */
    editPath: String?,
    /** The start of every pin's address on this map, such as `/anna/italy/pin/`. */
    pinsPath: String,
    source: PinSource,
    onBack: () -> Unit,
    onNavigate: (path: String) -> Unit,
) {
    var state by remember(id) { mutableStateOf<PinState>(PinState.Loading) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(id, attempt) {
        state = PinState.Loading
        state = withContext(Dispatchers.IO) {
            runCatching { source.pin(id)?.let(PinState::Loaded) ?: PinState.Failed }
                .onFailure { Log.w("CuroliaPin", "Pin not loaded: ${it.javaClass.simpleName} ${it.message}") }
                .getOrDefault(PinState.Failed)
        }
    }

    PinScreen(
        state = state,
        onBack = onBack,
        onEdit = editPath?.let { path -> { onNavigate(path) } },
        onRetry = { attempt++ },
        onPin = { slug -> onNavigate(pinsPath + slug) },
        onLink = { address ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) }
        },
        photo = { photo, modifier, whole ->
            AsyncImage(
                model = photo.url,
                contentDescription = "Photo",
                contentScale = if (whole) ContentScale.Fit else ContentScale.Crop,
                modifier = modifier,
                // The Android check reads these lines to see that a photo arrived.
                onSuccess = { Log.i(LOG_TAG, "Photo shown") },
                onError = { Log.w(LOG_TAG, "Photo not shown: ${it.result.throwable.message}") },
            )
        },
    )
}

/** Android's version of `apps/web/src/pages/pin-detail-page.tsx`. */
@Composable
fun PinScreen(
    state: PinState,
    onBack: () -> Unit,
    /** Null when the person may not change the pin. */
    onEdit: (() -> Unit)?,
    onRetry: () -> Unit,
    /** Opens another pin of the map, by its slug. */
    onPin: (String) -> Unit,
    onLink: (String) -> Unit,
    /** Draws a photo, whole or cut to fill its place; the screen itself loads nothing. */
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    /** The photo that is open over the whole screen at first, by its place in the list. */
    openPhoto: Int? = null,
) {
    var viewing by rememberSaveable(state) { mutableStateOf(openPhoto) }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Spacer(Modifier.weight(1f))
                if (onEdit != null && state is PinState.Loaded) {
                    TextButton(onClick = onEdit) { Text("Edit") }
                }
            }
            when (state) {
                PinState.Loading -> Message("Loading…")
                PinState.Failed -> Column {
                    Message("This pin could not be loaded.")
                    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
                }
                is PinState.Loaded -> PinBody(state.pin, onPin, onLink, photo, onPhoto = { viewing = it })
            }
        }
        val open = viewing
        if (state is PinState.Loaded && open != null && open in state.pin.photos.indices) {
            PhotoViewer(state.pin.photos, open, photo, onClose = { viewing = null })
        }
    }
}

/**
 * One photo over the whole screen; a swipe goes to the next. Android's back button closes it
 * before it leaves the pin. Dark in both themes, like the web's.
 */
@Composable
private fun PhotoViewer(
    photos: List<PinPhoto>,
    start: Int,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val pager = rememberPagerState(initialPage = start) { photos.size }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // A photo that is zoomed into takes the swipes, so the pager waits until it is whole again.
        var zoomedIn by remember { mutableStateOf(false) }
        HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 16.dp, userScrollEnabled = !zoomedIn) { page ->
            Zoomable(
                shown = pager.settledPage == page,
                onZoomed = { if (pager.settledPage == page) zoomedIn = it },
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            ) { photo(photos[page], Modifier.fillMaxSize(), true) }
        }
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close photo", tint = Color.White)
            }
            if (photos.size > 1) {
                Text(
                    "${pager.currentPage + 1} of ${photos.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * Lets two fingers zoom into what it holds, one finger move it around once it is zoomed, and a
 * double tap zoom in and out again. A page that is swiped away ([shown] false) becomes whole again.
 */
@Composable
private fun Zoomable(shown: Boolean, onZoomed: (Boolean) -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    var zoom by remember { mutableStateOf(PhotoZoom()) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(shown) { if (!shown) zoom = PhotoZoom() }
    LaunchedEffect(zoom.zoomedIn) { onZoomed(zoom.zoomedIn) }
    Box(
        modifier
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { zoom = if (zoom.zoomedIn) PhotoZoom() else PhotoZoom(DOUBLE_TAP_ZOOM) })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        // One finger on a whole photo is a swipe to the next, which the pager takes.
                        if (event.changes.count { it.pressed } > 1 || zoom.zoomedIn) {
                            val pan = event.calculatePan()
                            zoom = zoom.changed(event.calculateZoom(), pan.x, pan.y, size.width.toFloat(), size.height.toFloat())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.x
                translationY = zoom.y
            },
    ) { content() }
}

@Composable
private fun PinBody(
    pin: PinDetail,
    onPin: (String) -> Unit,
    onLink: (String) -> Unit,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    onPhoto: (Int) -> Unit,
) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                pin.name,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            for (line in listOfNotNull(pinDates(pin.date, pin.endDate), pin.place)) {
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (pin.trip != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TripRow(pin.trip, onPin)
                TripTimeline(pin.trip.stops, pin.trip.number - 1, onPin)
            }
        }
        if (pin.tags.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (tag in pin.tags) TagChip(tag)
            }
        }
        if (pin.description != null) MarkdownText(pin.description, onLink)
        if (pin.photos.isNotEmpty()) PhotoGrid(pin.photos, photo, onPhoto)
        if (pin.links.isNotEmpty()) LinkList(pin.links, onLink)
        if (pin.footer != null) {
            Text(pin.footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The pins before and after this one in order of their days, with this pin's number between them. */
@Composable
private fun TripRow(trip: TripPlace, onPin: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TripStopButton(trip.previous, "Previous pin", Icons.AutoMirrored.Filled.KeyboardArrowLeft, before = true, onPin, Modifier.weight(1f))
        Text(
            "${trip.number} of ${trip.count}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TripStopButton(trip.next, "Next pin", Icons.AutoMirrored.Filled.KeyboardArrowRight, before = false, onPin, Modifier.weight(1f))
    }
}

@Composable
private fun TripStopButton(
    stop: TripStop?,
    label: String,
    icon: ImageVector,
    before: Boolean,
    onPin: (String) -> Unit,
    modifier: Modifier,
) {
    if (stop == null) return Box(modifier)
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = label) { onPin(stop.slug) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (before) Arrangement.Start else Arrangement.End,
    ) {
        if (before) Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stop.name,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!before) Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The pin's links: name, site and, when the page gave one, a short description. */
@Composable
private fun LinkList(links: List<PinLink>, onLink: (String) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
    ) {
        for ((index, link) in links.withIndex()) {
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Open link") { onLink(link.url) }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    link.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(link.domain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                if (link.description != null) {
                    Text(
                        link.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private const val PHOTOS_IN_A_ROW = 3

/** The first photo large, in its own shape, and the others as squares, three in a row. */
@Composable
internal fun PhotoGrid(
    photos: List<PinPhoto>,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    onPhoto: (Int) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val waiting = MaterialTheme.colorScheme.surfaceVariant
    fun Modifier.tile(index: Int) = clip(shape).background(waiting).clickable(onClickLabel = "Open photo") { onPhoto(index) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val first = photos.first()
        // A very tall photo would push everything else off the screen.
        photo(first, Modifier.fillMaxWidth().aspectRatio(first.shape.coerceIn(0.8f, 2.2f)).tile(0), false)
        for ((row, items) in photos.drop(1).chunked(PHOTOS_IN_A_ROW).withIndex()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((column, item) in items.withIndex()) {
                    photo(item, Modifier.weight(1f).aspectRatio(1f).tile(1 + row * PHOTOS_IN_A_ROW + column), false)
                }
                repeat(PHOTOS_IN_A_ROW - items.size) { Box(Modifier.weight(1f)) }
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

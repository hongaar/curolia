package com.curolia.app.ui.pin

import com.curolia.app.ui.emoji.EmojiGroup
import com.curolia.app.ui.emoji.EmojiSheet
import com.curolia.app.ui.map.SlidingSheet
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
import android.content.Context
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
import androidx.compose.foundation.ScrollState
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
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Scale
import com.curolia.app.ui.map.TagChip
import com.curolia.app.ui.map.pinDates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.animate
import com.curolia.app.data.Changes
import com.curolia.app.nav.LocalPeekBelow
import com.curolia.app.nav.LocalScreenBelow
import com.curolia.app.nav.LocalScreenInFront
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.withContext

private const val LOG_TAG = "CuroliaPin"

sealed interface PinState {
    data object Loading : PinState
    data object Failed : PinState
    data class Loaded(val pin: PinDetail) : PinState
}

/**
 * The pin whose page was left last. The map reads it (and then clears it), so that its sheet shows
 * the pin that was swiped to on the page, and not the one the page was opened for.
 */
internal object LeftPage {
    var pinId by mutableStateOf<String?>(null)
}

/**
 * Loads the cover of [pin] and of the pins beside it ahead, in the size they have on the whole
 * screen, so that they are there when the sheet is drawn up or a pin is swiped in.
 */
internal fun loadCovers(context: Context, source: PinSource, pin: PinDetail) {
    val width = context.resources.displayMetrics.widthPixels
    val beside = listOfNotNull(pin.trip?.previous, pin.trip?.next).mapNotNull { source.remembered(pin, it.slug) }
    for (cover in (listOf(pin) + beside).mapNotNull { it.cover }) {
        val request = ImageRequest.Builder(context).data(cover.url).size(width, (width / GROWN_COVER_SHAPE).roundToInt()).scale(Scale.FILL).build()
        SingletonImageLoader.get(context).enqueue(request)
    }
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
    // What the trip knew of a pin that was swiped to before it was read.
    val swipedTo = remember { arrayOfNulls<PinDetail>(1) }
    val first = remember(id) { (source.remembered(id) ?: swipedTo[0]?.copy(id = id)).also { swipedTo[0] = null } }
    // A pin that was read before is shown at once and read again behind it.
    var state by remember(id) { mutableStateOf<PinState>(first?.let(PinState::Loaded) ?: PinState.Loading) }
    var attempt by remember(id) { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Stores a change to the pin's comments and shows them as they are stored then.
    fun commentsAfter(done: String, change: (PinDetail) -> PinComments?) {
        val before = (state as? PinState.Loaded)?.pin ?: return
        scope.launch {
            val stored = withContext(Dispatchers.IO) { runCatching { change(before) }.getOrNull() } ?: return@launch
            // The Android check reads this line.
            Log.i(LOG_TAG, done)
            val shown = (state as? PinState.Loaded)?.pin
            if (shown?.id == before.id) state = PinState.Loaded(shown.copy(comments = stored))
        }
    }

    // Blocking someone takes their comments and reactions away.
    LaunchedEffect(id, attempt, Changes.pins) {
        if (state !is PinState.Loaded) state = PinState.Loading
        val onlyAhead = first != null && source.remembered(id) == null
        val read = withContext(Dispatchers.IO) {
            runCatching { source.pin(id)?.let(PinState::Loaded) ?: PinState.Failed }
                .onFailure { Log.w("CuroliaPin", "Pin not loaded: ${it.javaClass.simpleName} ${it.message}") }
                .getOrDefault(PinState.Failed)
        }
        // What is shown stays when reading it again fails.
        if (read is PinState.Loaded || state !is PinState.Loaded || onlyAhead) state = read
        (state as? PinState.Loaded)?.pin?.let { shown ->
            launch(Dispatchers.IO) {
                source.readNeighbors(shown)
                loadCovers(context, source, shown)
            }
        }
        // People who may change the pin get weather the web app has not stored yet, as on the web.
        val pin = (state as? PinState.Loaded)?.pin
        if (pin != null && pin.weather == null && editPath != null) {
            val weather = withContext(Dispatchers.IO) { runCatching { source.freshWeather(pin) }.getOrNull() }
            if (weather != null) state = PinState.Loaded(pin.copy(weather = weather))
        }
        // People with the Points of interest plugin get what stands at a pin it has not looked at yet.
        if (pin != null) {
            val details = withContext(Dispatchers.IO) { runCatching { source.freshPlaceDetails(pin) }.getOrNull() }
            val shown = (state as? PinState.Loaded)?.pin
            if (details != null && shown?.id == pin.id) state = PinState.Loaded(shown.copy(placeDetails = details))
        }
    }

    PinScreen(
        state = state,
        onBack = onBack,
        onLeaving = { LeftPage.pinId = id },
        neighbor = { slug -> (state as? PinState.Loaded)?.let { source.remembered(it.pin, slug) } },
        onEdit = editPath?.let { path -> { onNavigate(path) } },
        onRetry = { attempt++ },
        onPerson = onNavigate,
        onComment = { body -> commentsAfter("Comment stored") { pin -> source.comment(pin, body) } },
        onRemoveComment = { commentId -> commentsAfter("Comment removed") { pin -> source.removeComment(pin, commentId) } },
        onPin = { slug ->
            swipedTo[0] = (state as? PinState.Loaded)?.pin?.ahead(slug)
            onNavigate(pinsPath + slug)
        },
        onReact = { emoji ->
            val before = (state as? PinState.Loaded)?.pin
            val reactions = before?.reactions
            if (before != null && reactions != null) {
                // Shown at once; what is stored takes its place, also when storing failed.
                state = PinState.Loaded(before.copy(reactions = reactions.toggled(emoji)))
                scope.launch {
                    val stored = withContext(Dispatchers.IO) { runCatching { source.react(before, emoji) }.getOrNull() }
                    // The Android check reads this line.
                    if (stored != null) Log.i(LOG_TAG, "Reaction stored")
                    val shown = (state as? PinState.Loaded)?.pin
                    if (shown?.id == before.id) state = PinState.Loaded(shown.copy(reactions = stored ?: reactions))
                }
            }
        },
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
                onSuccess = { if (!photo.id.startsWith(LINK_PICTURE) && !photo.id.startsWith(COMMENT_PICTURE)) Log.i(LOG_TAG, "Photo shown") },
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
    /** A tapped reaction, by its emoji. */
    onReact: (String) -> Unit = {},
    onComment: (String) -> Unit = {},
    onRemoveComment: (String) -> Unit = {},
    /** The photo that is open over the whole screen at first, by its place in the list. */
    openPhoto: Int? = null,
    /** Called when the page starts to move aside, just before the screen below it shows. */
    onLeaving: () -> Unit = {},
    /** What is known of the pin before or after, by its slug. */
    neighbor: (slug: String) -> PinDetail? = { null },
    /** Opens a person's profile, by its address. */
    onPerson: (String) -> Unit = {},
    /** Whether the picker for a reaction with any emoji is open at first. */
    pickingEmoji: Boolean = false,
    /** The emoji of that picker; null reads the app's own. */
    emoji: List<EmojiGroup>? = null,
) {
    var viewing by rememberSaveable(state) { mutableStateOf(openPhoto) }
    var picking by rememberSaveable { mutableStateOf(pickingEmoji) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pull = rememberPullDown(full = with(LocalDensity.current) { maxHeight.toPx() }, onLeaving = onLeaving, onBack = onBack)
        // Over the blog or gallery the page slides up from the bottom and goes back down again.
        val scope = rememberCoroutineScope()
        val leave: () -> Unit = {
            if (pull.overList) {
                scope.launch { pull.leave() }
            } else {
                onLeaving()
                onBack()
            }
        }
        LaunchedEffect(pull) { pull.enter() }
        BackHandler(enabled = LocalScreenInFront.current, onBack = leave)
        Column(
            Modifier
                .fillMaxSize()
                .offset { IntOffset(0, pull.moved.roundToInt()) }
                .background(MaterialTheme.colorScheme.background)
                // A pin's cover photo lies under the status bar, as on the sheet drawn up to here.
                .windowInsetsPadding(
                    if (state is PinState.Loaded) WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal) else WindowInsets.safeDrawing,
                ),
        ) {
            when (state) {
                is PinState.Loaded -> {
                    // Another pin starts at its top.
                    val scroll = rememberSaveable(state.pin.id, saver = ScrollState.Saver) { ScrollState(0) }
                    // The whole page, so that a longer pin can be swiped in beside a short one.
                    Box(Modifier.fillMaxSize().nestedScroll(pull).verticalScroll(scroll), propagateMinConstraints = true) {
                        PinDetails(state.pin, leave, onClose = null, onEdit, onPin, onLink, photo, onPhoto = { viewing = it }, onReact = onReact, onComment = onComment, onRemoveComment = onRemoveComment, underStatusBar = true, neighbor = neighbor, scrolled = { scroll.value }, grown = { pull.grown }, onMoreReactions = { picking = true }, onPerson = onPerson)
                    }
                }
                else -> {
                    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = leave) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                    if (state == PinState.Loading) {
                        Message("Loading…")
                    } else {
                        Message("This pin could not be loaded.")
                        TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 4.dp)) { Text("Try again") }
                    }
                }
            }
        }
        val open = viewing
        if (state is PinState.Loaded && open != null && open in state.pin.photos.indices) {
            PhotoViewer(state.pin.photos, open, photo, onClose = { viewing = null })
        }
        // Any other emoji to react with, in a sheet like the app's menus.
        BackHandler(enabled = picking && LocalScreenInFront.current) { picking = false }
        SlidingSheet(if (picking) true else null) {
            val pick: (String) -> Unit = {
                picking = false
                onReact(reactionEmoji(it))
            }
            if (emoji != null) {
                EmojiSheet(pick, onClose = { picking = false }, title = "React with an emoji", groups = emoji)
            } else {
                EmojiSheet(pick, onClose = { picking = false }, title = "React with an emoji")
            }
        }
    }
}

/** How far the pin's page must be pulled down before it goes back. */
private val PULL_BACK = 72.dp
private const val PULL_MILLIS = 220

/** The kept screens a pin's page slides up over; over the map it grows from the sheet instead. */
private val LISTS_BELOW = setOf("blog", "gallery")

/**
 * Pulling the pin's page down from its top, the reverse of dragging the map's sheet up: the page
 * follows the finger and shows the screen below it, and let go far enough it slides down to the
 * half where the sheet is and goes back. Otherwise it springs back up.
 */
private class PullDown(
    private val full: Float,
    private val threshold: Float,
    private val peek: (Boolean) -> Boolean,
    /** Whether the page opened over the blog or gallery, which have no sheet to grow from. */
    val overList: Boolean,
    /** Whether the page has yet to come up: only when it opens, not when it comes back from the form. */
    enters: Boolean,
    private val back: () -> Unit,
) : NestedScrollConnection {
    /** Whether the screen below is the map with the pin's sheet, as [peek] said when asked to draw it. */
    private var sheetBelow by mutableStateOf(false)

    /** Whether the page is on its way out, so that a second tap on back does not go back twice. */
    private var leaving = false

    // Plain state, set as the finger moves, so that a late move cannot stop the slide after it.
    var moved by mutableFloatStateOf(if (enters) full else 0f)
        private set

    /** How large the cover is: on the way down to the map's sheet it shrinks to the size it has there. */
    val grown: Float get() = if (sheetBelow) (1f - moved / (full / 2)).coerceIn(0f, 1f) else 1f

    /** Over the blog or gallery the page comes up from the bottom. */
    suspend fun enter() {
        if (moved <= 0f) return
        peek(true)
        slideTo(0f)
        peek(false)
    }

    /** And goes back down to it, for the back arrow and Android's back button. */
    suspend fun leave() {
        if (leaving) return
        leaving = true
        peek(true)
        slideTo(full)
        back()
    }

    private fun moveTo(to: Float) {
        val next = to.coerceIn(0f, full)
        // The screen below is drawn only while some of it shows.
        if ((next > 0f) != (moved > 0f)) sheetBelow = peek(next > 0f)
        moved = next
    }

    private suspend fun slideTo(to: Float) = animate(moved, to, animationSpec = tween(PULL_MILLIS)) { value, _ -> moved = value }

    /** Pushing back up takes the pull back before the page scrolls. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (moved <= 0f || available.y >= 0f) return Offset.Zero
        val before = moved
        moveTo(before + available.y)
        return Offset(0f, (before + available.y).coerceAtLeast(0f) - before)
    }

    /** What the page did not scroll, at its top, pulls it down. */
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        moveTo(moved + available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (moved <= 0f || leaving) return Velocity.Zero
        if (moved > threshold) {
            leaving = true
            // Down to the map's sheet, which stands at half; off the screen where there is none.
            slideTo(if (sheetBelow) full / 2 else full)
            back()
        } else {
            slideTo(0f)
            peek(false)
        }
        return available
    }
}

@Composable
private fun rememberPullDown(full: Float, onLeaving: () -> Unit, onBack: () -> Unit): PullDown {
    val peekBelow = LocalPeekBelow.current
    val leaves by rememberUpdatedState(onLeaving)
    val peek = remember(peekBelow) {
        { show: Boolean ->
            if (show) leaves()
            peekBelow(show)
        }
    }
    val threshold = with(LocalDensity.current) { PULL_BACK.toPx() }
    val back by rememberUpdatedState(onBack)
    val read = LocalScreenBelow.current
    // Read once: the list is still drawn only just after the page opened over it.
    val below = remember { read() }
    val overList = below?.name in LISTS_BELOW
    val entered = remember { booleanArrayOf(false) }
    return remember(full, peek) {
        PullDown(full, threshold, peek, overList, enters = overList && below?.drawn == true && !entered[0]) { back() }.also { entered[0] = true }
    }
}

/**
 * One photo over the whole screen; a swipe goes to the next. Android's back button closes it
 * before it leaves the screen. Dark in both themes, like the web's.
 */
@Composable
internal fun PhotoViewer(
    photos: List<PinPhoto>,
    start: Int,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = LocalScreenInFront.current, onBack = onClose)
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
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

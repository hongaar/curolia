package com.curolia.app.ui.map

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.Orientation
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.filled.Person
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
import com.curolia.app.ui.theme.CuroliaTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The map screen with its data: loads the open map's pins and draws them with MapLibre. */
@Composable
fun MapRoute(open: OpenMap, source: MapPinsSource, onNavigate: (path: String) -> Unit) {
    var pins by remember(open.id) { mutableStateOf<List<MapPin>>(emptyList()) }
    var group by remember(open.id) { mutableStateOf<List<MapPin>?>(null) }
    var pinId by remember(open.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(open.id) {
        pins = withContext(Dispatchers.IO) { runCatching { source.pins(open.id) }.getOrDefault(emptyList()) }
    }
    val pin = pins.firstOrNull { it.id == pinId }
    val dark = isSystemInDarkTheme()
    val colors = MarkerColors(
        fill = MaterialTheme.colorScheme.primary.toArgb(),
        badge = MaterialTheme.colorScheme.onBackground.toArgb(),
        onBadge = MaterialTheme.colorScheme.background.toArgb(),
    )
    BackHandler(enabled = group != null || pin != null) {
        if (group != null) group = null else pinId = null
    }

    MapScreen(
        open = open,
        onNavigate = onNavigate,
        group = group,
        colors = colors,
        onPickPin = { picked ->
            group = null
            pinId = picked.id
        },
        onCloseGroup = { group = null },
        pin = pin,
        onClosePin = { pinId = null },
    ) {
        PinMapView(
            style = mapStyle(open.style, dark),
            pins = pins,
            colors = colors,
            onPin = { pinId = it.id },
            onGroup = { group = it },
            selected = pin,
        )
    }
}

/**
 * Android's version of the map in `apps/web/src/pages/map-page.tsx`: the map with the controls
 * over it. The map itself is passed in, so pictures of this screen can use a stand-in.
 * [group] is a tapped group of pins that zooming cannot pull apart; they are listed to pick from.
 * [pin] is the open pin, shown in a sheet over the lower half. Dragging the sheet up, or its
 * button, opens the pin's own page, which is the sheet's full height until that page is native.
 */
@Composable
fun MapScreen(
    open: OpenMap,
    onNavigate: (path: String) -> Unit,
    group: List<MapPin>? = null,
    colors: MarkerColors? = null,
    onPickPin: (MapPin) -> Unit = {},
    onCloseGroup: () -> Unit = {},
    pin: MapPin? = null,
    onClosePin: () -> Unit = {},
    map: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        map()
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    Row(
                        Modifier.floating(RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (open.emoji != null) Text(open.emoji)
                        Text(
                            open.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                RoundButton(Icons.Filled.Notifications, "Notifications") { onNavigate("/notifications") }
                RoundButton(Icons.Filled.Person, "Profile") { onNavigate("/profile") }
            }
            Row(Modifier.align(Alignment.BottomCenter).floating(RoundedCornerShape(50)).padding(4.dp)) {
                ViewTab("Map", selected = true) {}
                ViewTab("Blog", selected = false) { onNavigate("${open.path}/blog") }
                ViewTab("Gallery", selected = false) { onNavigate("${open.path}/gallery") }
            }
        }
        if (pin != null) {
            PinSheet(pin, onOpen = { onNavigate("${open.path}/pin/${pin.slug}") }, onClose = onClosePin)
        }
        if (group != null && colors != null) GroupSheet(group, colors, onPickPin, onCloseGroup)
    }
}

/** The pins of a group that cannot be pulled apart, in a sheet over the bottom half at most. */
@Composable
private fun BoxScope.GroupSheet(
    pins: List<MapPin>,
    colors: MarkerColors,
    onPick: (MapPin) -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current.density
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
            .fillMaxHeight(0.5f)
            .wrapContentHeight(Alignment.Bottom)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (pins.size == 1) "1 pin here" else "${pins.size} pins here",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            items(pins, key = { it.id }) { pin ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(pin) }.padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val face = remember(pin.look, colors, density) { markerBitmap(pin.look, colors, density).asImageBitmap() }
                    Image(face, contentDescription = null, modifier = Modifier.size(MARKER_IMAGE_SIDE.dp))
                    Text(
                        pin.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** How far the pin sheet must be dragged before it opens the pin's page or closes. */
private val SHEET_DRAG = 56.dp

/**
 * The open pin over the lower half of the map. Up opens the pin's page, down closes the sheet.
 * The map above it stays usable.
 */
@Composable
private fun BoxScope.PinSheet(pin: MapPin, onOpen: () -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val threshold = with(LocalDensity.current) { SHEET_DRAG.toPx() }
    var dragged by remember(pin.id) { mutableFloatStateOf(0f) }
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(0.5f)
            .offset { IntOffset(0, dragged.coerceAtLeast(0f).roundToInt()) }
            .shadow(12.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { dragged += it },
                onDragStopped = {
                    when {
                        dragged < -threshold -> onOpen()
                        dragged > threshold -> onClose()
                    }
                    dragged = 0f
                },
            )
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
    ) {
        Box(
            Modifier
                .padding(top = 8.dp)
                .align(Alignment.CenterHorizontally)
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                pin.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val dates = pinDates(pin.date, pin.endDate)
            if (dates != null) {
                Text(dates, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (pin.tags.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (tag in pin.tags) TagChip(tag)
                }
            }
            if (pin.description != null) {
                Text(
                    plainText(pin.description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        Text(
            "Open pin",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onOpen)
                .padding(vertical = 12.dp),
        )
    }
}

/** A tag in its own color, as on the web's pin. */
@Composable
private fun TagChip(tag: PinTag) {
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
private fun Modifier.floating(shape: androidx.compose.ui.graphics.Shape): Modifier =
    shadow(6.dp, shape)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.floating(CircleShape).clickable(onClick = onClick).size(44.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface)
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

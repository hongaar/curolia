package com.curolia.app.ui.edit

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import com.curolia.app.ui.form.FieldName
import com.curolia.app.ui.form.FormOutlinedButton
import com.curolia.app.ui.form.Hint
import com.curolia.app.ui.map.EllipsisIcon
import com.curolia.app.ui.map.GripIcon
import com.curolia.app.ui.map.MapIcon
import com.curolia.app.ui.pin.PinPhoto
import kotlin.math.roundToInt

/** What can be done to a pin's photos. All of it is saved at once, as on the web, not with the form. */
class PhotoActions(
    val onAdd: () -> Unit = {},
    val onRemove: (EditPhoto) -> Unit = {},
    /** Makes a photo the pin's cover; null goes back to the first photo. */
    val onCover: (EditPhoto?) -> Unit = {},
    val onMapCover: (EditPhoto) -> Unit = {},
    /** The ids of the photos in their new order. */
    val onOrder: (List<String>) -> Unit = {},
)

/** The list with the thing at [from] moved to [to]. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** The places of square tiles in rows of [columns], in pixels. */
data class TileGrid(val columns: Int, val side: Float, val gap: Float) {
    fun corner(index: Int) = Offset((index % columns) * (side + gap), (index / columns) * (side + gap))

    fun height(count: Int): Float {
        val rows = (count + columns - 1) / columns
        return if (rows == 0) 0f else rows * (side + gap) - gap
    }

    /** The place nearest to a tile whose corner is at [corner], among [count] places. */
    fun nearest(corner: Offset, count: Int): Int {
        val column = (corner.x / (side + gap)).roundToInt().coerceIn(0, columns - 1)
        val row = (corner.y / (side + gap)).roundToInt().coerceAtLeast(0)
        return (row * columns + column).coerceIn(0, count - 1)
    }
}

/** As many photos in a row as in the web's `photo-grid.module.css`. */
fun photoColumns(screenWidth: Float): Int = if (screenWidth < 640f) 3 else 5

/** The photo that is being dragged, where it came from and where its corner is now. */
private data class Lifted(val id: String, val from: Int, val corner: Offset)

/**
 * The pin's photos in rows as wide as the form, by the web's `PhotoGrid`: a handle to drag a
 * photo to another place, a menu with what else can be done to it, and labels on the covers.
 * Holding a finger on a photo lifts it too.
 *
 * @param scroll The form's own scrolling, which follows a photo dragged to the edge of [viewport],
 *   the part of the window the form is seen in.
 */
@Composable
fun PhotosEditor(
    state: PinEditState.Editing,
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    actions: PhotoActions,
    scroll: ScrollState,
    viewport: () -> Rect?,
) {
    val photos = state.photos.photos
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldName("Photos")
        if (photos.size > 1) {
            Hint("Drag the handle to reorder. The first photo is the cover, unless you choose another one from its menu.")
        }
        if (photos.isNotEmpty()) PhotoGrid(state, photo, actions, scroll, viewport)
        FormOutlinedButton(onClick = actions.onAdd, enabled = !state.busy) { Text(state.photoWork ?: "Add photos") }
        if (state.photoProblem != null) {
            Text(state.photoProblem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun PhotoGrid(
    state: PinEditState.Editing,
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    actions: PhotoActions,
    scroll: ScrollState,
    viewport: () -> Rect?,
) {
    val photos = state.photos.photos
    val ids = photos.map { it.photo.id }
    val movable = !state.busy && photos.size > 1
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var lifted by remember { mutableStateOf<Lifted?>(null) }
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // A drag that is cut short, by another finger that saves the form, puts the photo back.
    LaunchedEffect(movable) { if (!movable) lifted = null }

    // Which way the form goes along: up or down while the photo is at that edge of it, else not.
    val pull = lifted?.let { dragged ->
        val seen = viewport()
        val top = place?.takeIf { it.isAttached }
        if (seen == null || top == null) return@let 0
        val edge = with(density) { 72.dp.toPx() }
        val middle = top.positionInWindow().y + dragged.corner.y + top.size.width / photoColumns(with(density) { top.size.width.toDp().value }) / 2f
        if (middle < seen.top + edge) -1 else if (middle > seen.bottom - edge) 1 else 0
    } ?: 0
    LaunchedEffect(pull) {
        if (pull == 0) return@LaunchedEffect
        val perSecond = with(density) { 600.dp.toPx() }
        var before = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val done = scroll.dispatchRawDelta(pull * perSecond * (now - before) / 1_000_000_000f)
            before = now
            // The end of the form.
            if (done == 0f) break
            // The form moved under the finger, and the photo stays with the finger.
            lifted = lifted?.let { it.copy(corner = it.corner + Offset(0f, done)) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth().onGloballyPositioned { place = it }) {
        val columns = photoColumns(maxWidth.value)
        val gap = with(density) { 8.dp.toPx() }
        val grid = TileGrid(columns, (constraints.maxWidth - gap * (columns - 1)) / columns, gap)
        val side = with(density) { grid.side.toDp() }
        // The other photos make room while one is dragged over them.
        val order = lifted?.takeIf { it.id in ids }?.let { ids.moved(it.from, grid.nearest(it.corner, ids.size)) } ?: ids
        val currentIds by rememberUpdatedState(ids)
        val currentGrid by rememberUpdatedState(grid)
        val onOrder by rememberUpdatedState(actions.onOrder)

        fun lift(id: String) {
            val from = currentIds.indexOf(id)
            if (from < 0) return
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            lifted = Lifted(id, from, currentGrid.corner(from))
        }

        fun drag(by: Offset) {
            lifted = lifted?.let { it.copy(corner = it.corner + by) }
        }

        fun drop(keep: Boolean) {
            val dropped = lifted ?: return
            lifted = null
            val to = currentGrid.nearest(dropped.corner, currentIds.size)
            if (keep && to != dropped.from) onOrder(currentIds.moved(dropped.from, to))
        }

        Box(Modifier.fillMaxWidth().height(with(density) { grid.height(ids.size).toDp() })) {
            photos.forEachIndexed { index, item ->
                val id = item.photo.id
                key(id) {
                    val dragged = lifted?.takeIf { it.id == id }
                    val target = dragged?.corner ?: grid.corner(order.indexOf(id))
                    val slid by animateOffsetAsState(target, if (dragged != null) snap() else spring(), label = "photo")
                    PhotoTile(
                        state,
                        item,
                        index,
                        photo,
                        actions,
                        modifier = Modifier
                            .zIndex(if (dragged != null) 1f else 0f)
                            .offset { (if (dragged != null) target else slid).round() }
                            .size(side)
                            .shadow(if (dragged != null) 10.dp else 0.dp, TILE),
                        hold = if (!movable) {
                            Modifier
                        } else {
                            Modifier.pointerInput(id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { lift(id) },
                                    onDragEnd = { drop(true) },
                                    onDragCancel = { drop(false) },
                                ) { change, by ->
                                    change.consume()
                                    drag(by)
                                }
                            }
                        },
                        handle = if (!movable) {
                            Modifier
                        } else {
                            Modifier.pointerInput(id) {
                                detectDragGestures(
                                    onDragStart = { lift(id) },
                                    onDragEnd = { drop(true) },
                                    onDragCancel = { drop(false) },
                                ) { change, by ->
                                    change.consume()
                                    drag(by)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

private val TILE = RoundedCornerShape(12.dp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoTile(
    state: PinEditState.Editing,
    item: EditPhoto,
    index: Int,
    photo: @Composable (PinPhoto, Modifier) -> Unit,
    actions: PhotoActions,
    modifier: Modifier,
    hold: Modifier,
    handle: Modifier,
) {
    val ids = state.photos.photos.map { it.photo.id }
    val cover = item.photo.id == state.photos.coverId
    val mapCover = item.photo.id == state.photos.mapCoverId
    Box(modifier.clip(TILE).background(MaterialTheme.colorScheme.surfaceVariant)) {
        photo(item.photo, Modifier.fillMaxSize().then(hold))
        if (ids.size > 1) {
            // Dragging is out of reach for a screen reader, which gets the moves by name.
            val moves = if (state.busy) {
                emptyList()
            } else {
                listOf("Move earlier" to index - 1, "Move later" to index + 1).filter { it.second in ids.indices }.map { (name, to) ->
                    CustomAccessibilityAction(name) {
                        actions.onOrder(ids.moved(index, to))
                        true
                    }
                }
            }
            Box(
                Modifier.align(Alignment.TopStart).size(40.dp).then(handle).semantics {
                    contentDescription = "Drag photo ${index + 1} to reorder"
                    customActions = moves
                },
                contentAlignment = Alignment.Center,
            ) { RoundIcon(GripIcon) }
        }
        PhotoMenu(state, item, index, cover, mapCover, actions, Modifier.align(Alignment.TopEnd))
        if (cover || mapCover) {
            FlowRow(
                Modifier.align(Alignment.BottomStart).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (cover) Badge(Icons.Filled.Star, "Cover")
                if (mapCover) Badge(MapIcon, "Map cover")
            }
        }
    }
}

/** The web's `PhotoGridMenu`, with the same choices in the same cases. */
@Composable
private fun PhotoMenu(
    state: PinEditState.Editing,
    item: EditPhoto,
    index: Int,
    cover: Boolean,
    mapCover: Boolean,
    actions: PhotoActions,
    modifier: Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val label = "Options for photo ${index + 1}"
    Box(modifier) {
        Box(
            Modifier
                .size(40.dp)
                .clickable(enabled = !state.busy, onClickLabel = label) { open = true }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { RoundIcon(EllipsisIcon) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun Choice(text: String, icon: ImageVector, dangerous: Boolean = false, onClick: () -> Unit) {
                val color = if (dangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = { Text(text) },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    colors = MenuDefaults.itemColors(textColor = color, leadingIconColor = color),
                    onClick = {
                        open = false
                        onClick()
                    },
                )
            }
            val canReset = cover && item.chosen && index != 0
            val canBeMapCover = state.ownsMap && item.storagePath != null && !mapCover
            if (!cover) Choice("Use as pin cover", Icons.Filled.Star) { actions.onCover(item) }
            if (canReset) Choice("Use first photo as cover", Icons.Filled.Refresh) { actions.onCover(null) }
            if (canBeMapCover) Choice("Use as map cover", MapIcon) { actions.onMapCover(item) }
            if (!cover || canReset || canBeMapCover) HorizontalDivider()
            Choice("Remove photo", Icons.Filled.Delete, dangerous = true) { actions.onRemove(item) }
        }
    }
}

/** A small round icon on a corner of a photo; what can be tapped or dragged around it is larger. */
@Composable
private fun RoundIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(6.dp),
    )
}

/** What a photo is used for, written on it. */
@Composable
private fun Badge(icon: ImageVector, text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.68f)).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}

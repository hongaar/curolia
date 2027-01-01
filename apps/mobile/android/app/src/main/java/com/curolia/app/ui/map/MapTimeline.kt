package com.curolia.app.ui.map

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Whether the phone last left the timeline open, for all maps, as the web keeps it in the browser. */
object TimelineChoice {
    fun open(context: Context): Boolean = prefs(context).getBoolean(KEY, false)

    fun keep(context: Context, open: Boolean) = prefs(context).edit().putBoolean(KEY, open).apply()

    private fun prefs(context: Context) = context.getSharedPreferences("map-timeline", Context.MODE_PRIVATE)

    private const val KEY = "open"
}

/** The web's rem, which the timeline's gaps are counted in. */
private const val REM = 16

private val CARD_WIDTH = 140.dp
private val AXIS_HEIGHT = 18.dp

/** How far a finger moves on the handle before it counts as a swipe. */
private val SWIPE = 16.dp

/**
 * The tab that opens and closes the timeline by a tap or a swipe (`MapTimelineHandle` in
 * `packages/ui`). While closed it is a pill that floats over the map; while open it sits on
 * the panel's upper edge.
 */
@Composable
fun TimelineHandle(expanded: Boolean, onExpanded: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val shape = if (expanded) RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp) else RoundedCornerShape(50)
    val swipe = with(LocalDensity.current) { SWIPE.toPx() }
    val toggle by rememberUpdatedState(onExpanded)
    Row(
        modifier
            .shadow(if (expanded) 0.dp else 4.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .pointerInput(Unit) {
                var moved = 0f
                var done = false
                detectVerticalDragGestures(
                    onDragStart = {
                        moved = 0f
                        done = false
                    },
                ) { _, amount ->
                    moved += amount
                    if (!done && kotlin.math.abs(moved) >= swipe) {
                        done = true
                        toggle(moved < 0)
                    }
                }
            }
            .clickable(onClickLabel = if (expanded) "Close the timeline" else "Open the timeline", role = Role.Button) { onExpanded(!expanded) }
            .height(32.dp)
            .padding(start = 10.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
        )
        Text("Timeline", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * The panel below the map with the map's pins in order of their days on one line
 * (`PinTimeline` in `packages/ui`). [below] is the room at its end that the view switch and the
 * phone's own bar float over. A tap on a pin chooses it; [photo] draws its cover.
 */
@Composable
fun TimelineDock(
    items: List<TimelineItem>,
    /** What to say when there is nothing to show. */
    empty: String,
    activeId: String?,
    colors: MarkerColors?,
    below: Dp,
    onSelect: (id: String) -> Unit,
    photo: @Composable (url: String, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = below).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(empty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            return
        }
        val list = rememberLazyListState()
        // A pin chosen on the map comes into view on the line.
        LaunchedEffect(activeId) {
            val index = items.indexOfFirst { it.id == activeId }
            if (index >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) {
                list.animateScrollToItem(index)
            }
        }
        val lastOnLine = items.indexOfLast { !it.offLine }
        LazyRow(
            state = list,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxSize().padding(bottom = below),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                TimelineCard(
                    item,
                    active = item.id == activeId,
                    first = index == 0,
                    last = index == lastOnLine,
                    colors = colors,
                    onSelect = { onSelect(item.id) },
                    photo = photo,
                )
            }
        }
    }
}

@Composable
private fun TimelineCard(
    item: TimelineItem,
    active: Boolean,
    first: Boolean,
    last: Boolean,
    colors: MarkerColors?,
    onSelect: () -> Unit,
    photo: @Composable (url: String, Modifier) -> Unit,
) {
    val gap = if (item.offLine) 0.dp else (item.gap * REM).dp
    val own = item.look.fill?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outline
    val surface = MaterialTheme.colorScheme.surface
    val density = LocalDensity.current.density
    Column(
        Modifier
            .width(gap + CARD_WIDTH)
            .fillMaxHeight()
            .semantics { selected = active }
            .clickable(onClickLabel = if (active) "Open ${item.title}" else "Show ${item.title} on the map", onClick = onSelect),
    ) {
        Text(
            item.periodLabel.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = gap + 6.dp).height(20.dp),
        )
        val shape = RoundedCornerShape(8.dp)
        Box(
            Modifier
                .padding(start = gap + 6.dp, end = 6.dp, top = 4.dp)
                .weight(1f)
                .fillMaxWidth()
                .border(if (active) 3.dp else 1.dp, if (active) own else MaterialTheme.colorScheme.outlineVariant, shape)
                .clip(shape)
                .background(own.copy(alpha = 0.16f).compositeOver(surface)),
            contentAlignment = Alignment.Center,
        ) {
            if (item.photoUrl != null) {
                photo(item.photoUrl, Modifier.fillMaxSize())
            } else if (colors != null) {
                val face = remember(item.look, colors, density) { markerBitmap(item.look, colors, density).asImageBitmap() }
                Image(face, contentDescription = null, modifier = Modifier.requiredSize(MARKER_IMAGE_SIDE.dp))
            }
        }
        Text(
            item.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = gap + 6.dp, end = 6.dp, top = 6.dp).fillMaxWidth(),
        )
        Canvas(Modifier.fillMaxWidth().height(AXIS_HEIGHT)) {
            if (item.offLine) return@Canvas
            val y = size.height / 2
            val gapEnd = gap.toPx()
            val middle = gapEnd + (size.width - gapEnd) / 2
            val stroke = 2.dp.toPx()
            // The line starts at the first pin's dot and ends at the last pin with a date.
            if (!first && gapEnd > 0) {
                val dashes = if (item.gapShortened) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())) else null
                drawLine(line, Offset(0f, y), Offset(gapEnd, y), stroke, pathEffect = dashes)
            }
            drawLine(line, Offset(if (first) middle else gapEnd, y), Offset(if (last) middle else size.width, y), stroke)
            val dot = 6.dp.toPx() * if (active) 1.35f else 1f
            drawCircle(surface, dot, Offset(middle, y))
            drawCircle(own, dot - 2.dp.toPx(), Offset(middle, y))
        }
        Text(
            item.dateLabel.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = gap + 6.dp, end = 6.dp).fillMaxWidth().height(16.dp),
        )
    }
}

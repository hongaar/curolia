package com.curolia.app.ui.list

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeLayoutState
import androidx.compose.ui.layout.SubcomposeSlotReusePolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** How much lower a column may end than the shortest one and still take the next card, as a share of its width. */
private const val SAME_ROW_TOLERANCE = 0.6f

data class MasonryPosition(val column: Int, val top: Int)

/**
 * Places cards so that they read from left to right, then top to bottom, as well as their
 * different heights allow. The same rule as `masonryPositions` in
 * `packages/ui/src/components/map-card/masonry-layout.ts`, so change both together.
 */
class MasonryColumns(count: Int, columnWidth: Int) {
    private val ends = IntArray(count)
    private val tolerance = columnWidth * SAME_ROW_TOLERANCE

    val shortest: Int get() = ends.min()
    val longest: Int get() = ends.max()

    /** The place of the next card; [height] includes the gap below it. */
    fun place(height: Int): MasonryPosition {
        val limit = shortest + tolerance
        val column = ends.indexOfFirst { it <= limit }
        return MasonryPosition(column, ends[column]).also { ends[column] += height }
    }
}

/** The height a card had, for as long as it shows the same [item]. */
private class Measured(val item: Any, val height: Int)

/**
 * A scrolling grid of cards placed by [MasonryColumns], below a [header] over the full width.
 * Compose's own staggered grid always gives the next card to the shortest column, even when it is
 * shorter by one line of text, which puts cards out of order.
 *
 * Only the cards near the screen are composed. A card's place follows from the heights of the
 * cards before it, which are remembered, so a card that is scrolled away costs nothing.
 */
@Composable
fun <T : Any> MasonryGrid(
    items: List<T>,
    key: (T) -> String,
    columns: Int,
    /** Between the columns. */
    gap: Dp,
    /** Between the cards of a column. */
    below: Dp,
    side: Dp,
    bottom: Dp,
    scroll: ScrollState = rememberScrollState(),
    header: @Composable () -> Unit,
    card: @Composable (T) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewport = constraints.maxHeight
        // Cards are added and removed in steps, so most frames of a scroll lay out nothing.
        val step = (viewport / 4).coerceAtLeast(1)
        val scrolled by remember(step) { derivedStateOf { scroll.value / step * step } }
        val measured = remember(constraints.maxWidth, LocalDensity.current) { HashMap<String, Measured>() }
        val slots = remember { SubcomposeLayoutState(SubcomposeSlotReusePolicy(columns * 3)) }

        SubcomposeLayout(slots, Modifier.verticalScroll(scroll)) { outer ->
            val inset = side.roundToPx()
            val space = gap.roundToPx()
            val under = below.roundToPx()
            val width = outer.maxWidth - 2 * inset
            val columnWidth = (width - space * (columns - 1)) / columns
            val cardSize = Constraints.fixedWidth(columnWidth)

            val head = subcompose(HEADER, header).map { it.measure(Constraints.fixedWidth(width)) }
            val headHeight = head.maxOfOrNull { it.height } ?: 0
            val from = scrolled - step - headHeight
            val to = scrolled + viewport + 2 * step - headHeight

            val grid = MasonryColumns(columns, columnWidth)
            val shown = mutableListOf<Pair<MasonryPosition, List<Placeable>>>()
            var placed = 0
            for (item in items) {
                if (grid.shortest > to) break
                val id = key(item)
                fun measure() = subcompose(id) { card(item) }.map { it.measure(cardSize) }

                val known = measured[id]?.takeIf { it.item == item }?.height
                val fresh = if (known == null) measure() else null
                val height = known ?: fresh!!.maxOfOrNull { it.height } ?: 0
                if (known == null) measured[id] = Measured(item, height)

                val position = grid.place(height + under)
                placed++
                if (position.top + height >= from && position.top <= to) {
                    shown += position to (fresh ?: measure())
                }
            }
            // The cards further down are guessed to be as tall as the ones so far.
            val rest = if (placed == 0) 0 else (items.size - placed) * (grid.longest / placed)

            layout(outer.maxWidth, headHeight + grid.longest + rest + bottom.roundToPx()) {
                head.forEach { it.place(inset, 0) }
                for ((position, card) in shown) {
                    card.forEach { it.place(inset + position.column * (columnWidth + space), headHeight + position.top) }
                }
            }
        }
    }
}

private val HEADER = Any()

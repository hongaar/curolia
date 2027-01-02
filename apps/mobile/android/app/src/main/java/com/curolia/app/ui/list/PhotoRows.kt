package com.curolia.app.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.curolia.app.ui.pin.PinPhoto
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/** The room between two photos, beside and below each other. */
const val PHOTO_GAP = 12.0

/** A row of photos, as the widths over heights of its photos and the height they share. */
data class PhotoRow(val shapes: List<Double>, val height: Double) {
    val width: Double get() = widthAt(shapes, height)
}

/** How high a row may be: lower when the screen is wide, as `targetRowHeightForWidth` on the web. */
fun targetRowHeight(width: Double): Double = when {
    width >= 1200 -> width / 5
    width >= 600 -> width / 4
    width >= 300 -> width / 2.5
    else -> width / 2
}

private const val USUAL_SHAPE = 4.0 / 3

/** The height for a row that gives upright photos about the same surface as wide ones. */
fun areaBalancedRowHeight(shapes: List<Double>, target: Double): Double {
    if (shapes.isEmpty()) return target
    val mean = exp(shapes.sumOf { ln(it) } / shapes.size)
    return target * sqrt(USUAL_SHAPE / mean).coerceIn(0.8, 1.5)
}

private fun gaps(count: Int) = PHOTO_GAP * (count - 1).coerceAtLeast(0)

private fun widthAt(shapes: List<Double>, height: Double) = shapes.sum() * height + gaps(shapes.size)

private fun heightToFill(shapes: List<Double>, width: Double) = (width - gaps(shapes.size)) / shapes.sum()

/**
 * Photos in rows that fill the width, each photo whole and none much larger than the others.
 * The same rules, numbers and test cases as `computeRowsLayout` with `balanceArea` in
 * `packages/ui/src/components/pin-photo-gallery/pin-photo-gallery-layout.ts`, so change both together.
 */
fun photoRows(shapes: List<Double>, width: Double, target: Double = targetRowHeight(width)): List<PhotoRow> {
    if (width <= 0 || shapes.isEmpty()) return emptyList()
    if (shapes.size == 1) return listOf(sized(shapes, width, target, several = false, last = true))
    val rows = listOf(1.0, 0.9, 0.95, 1.05, 1.1)
        .map { target * it }
        .map { height -> height to withFullerLastRow(split(shapes, width, height), width, height) }
        .minBy { (height, rows) -> unevenness(rows, width, height) }
        .second
    return rows.mapIndexed { index, row -> sized(row, width, target, several = rows.size > 1, last = index == rows.lastIndex) }
}

/** As wide as the screen, but a last row with few photos is not blown up to fill it. */
private fun sized(row: List<Double>, width: Double, target: Double, several: Boolean, last: Boolean): PhotoRow {
    val fill = PhotoRow(row, heightToFill(row, width))
    if (several && (!last || row.size >= 3)) return fill
    val capped = PhotoRow(row, areaBalancedRowHeight(row, target))
    return if (capped.width <= width + 0.5) capped else fill
}

private fun split(shapes: List<Double>, width: Double, height: Double): List<List<Double>> {
    val rows = mutableListOf<List<Double>>()
    var row = emptyList<Double>()
    for ((index, shape) in shapes.withIndex()) {
        row = row + shape
        val left = shapes.size - index - 1
        val needed = (width - gaps(row.size)) / areaBalancedRowHeight(row, height)
        if (row.sum() < needed) continue
        // Closing the row now would leave one or two photos for a tall last row.
        if (left in 1..2 && row.sum() < needed * 1.12) continue
        rows += row
        row = emptyList()
    }
    if (row.isNotEmpty()) rows += row
    return rows
}

/** Moves photos from the row above into a last row that has too few. */
private fun withFullerLastRow(rows: List<List<Double>>, width: Double, height: Double): List<List<Double>> {
    val out = rows.toMutableList()
    while (out.size >= 2) {
        val last = out.last()
        if (last.size >= 3 && heightToFill(last, width) <= areaBalancedRowHeight(last, height) * 1.28) break
        val above = out[out.lastIndex - 1]
        if (above.size <= 3) break
        out[out.lastIndex] = listOf(above.last()) + last
        out[out.lastIndex - 1] = above.dropLast(1)
    }
    return out
}

private fun unevenness(rows: List<List<Double>>, width: Double, height: Double): Double {
    val heights = rows.map { heightToFill(it, width) / areaBalancedRowHeight(it, height) * height }
    val fewInLast = (3 - rows.last().size).coerceAtLeast(0) * 2_000.0
    val tallLast = if (heights.last() > height * 1.15) (heights.last() - height) * 40 else 0.0
    return fewInLast + tallLast + heights.max() - heights.min()
}

/** A pin's photos in the blog, and those after the cover in its details, as the web's `PinPhotoGallery` lays them out. */
@Composable
internal fun PhotoRows(
    photos: List<PinPhoto>,
    photo: @Composable (PinPhoto, Modifier, Boolean) -> Unit,
    onPhoto: (Int) -> Unit,
) {
    val frame = RoundedCornerShape(14.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val rows = remember(photos, maxWidth) { photoRows(photos.map { it.shape.toDouble() }, maxWidth.value.toDouble()) }
        Column(verticalArrangement = Arrangement.spacedBy(PHOTO_GAP.dp)) {
            var first = 0
            for (row in rows) {
                val start = first
                first += row.shapes.size
                Row(horizontalArrangement = Arrangement.spacedBy(PHOTO_GAP.dp)) {
                    for ((place, shape) in row.shapes.withIndex()) {
                        photo(
                            photos[start + place],
                            Modifier
                                .size((shape * row.height).dp, row.height.dp)
                                .clip(frame)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, frame)
                                .clickable(onClickLabel = "Open photo") { onPhoto(start + place) },
                            false,
                        )
                    }
                }
            }
        }
    }
}

package com.curolia.app.ui.pin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** A pin on the trip's line of dots: where it leads, its first tag's color and its day. */
data class TimelineStop(val slug: String, val name: String, val color: Int?, val date: String)

/**
 * Days between each stop and the one before it; 0 for the first stop and for stops on the same
 * day. An unreadable day counts as one day (`computeTripTimelineDayGaps` on the web).
 */
fun timelineDayGaps(dates: List<String>): List<Int> {
    val days = dates.map { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
    return days.mapIndexed { index, day ->
        val previous = days.getOrNull(index - 1)
        when {
            index == 0 -> 0
            day == null || previous == null -> 1
            else -> abs(ChronoUnit.DAYS.between(previous, day)).toInt()
        }
    }
}

/** The room a stop takes, the current one with its ring, and the least room between days. */
private const val STOP_ROOM = 11f
private const val CURRENT_STOP_ROOM = 17f
private const val DAY_GAP_ROOM = 12f

/** Where the timeline's stops stand: each one's middle, and the stretches of line between days. */
data class TimelineLayout(val middles: List<Float>, val lines: List<ClosedFloatingPointRange<Float>>)

/**
 * Lays the stops out over [width], as the web's `TripTimeline` does: stops of the same day stand
 * side by side, and between days is a line that grows with the number of days and never gets too
 * short to notice. A trip that does not fit shrinks everything by the same factor, and one
 * without any line stands in the middle. Lengths are in the unit of [width] times [unit].
 */
fun timelineLayout(gaps: List<Int>, current: Int, width: Float, unit: Float = 1f): TimelineLayout {
    val rooms = gaps.indices.map { (if (it == current) CURRENT_STOP_ROOM else STOP_ROOM) * unit }
    val gapRooms = gaps.map { if (it > 0) DAY_GAP_ROOM * unit else 0f }
    val needed = rooms.sum() + gapRooms.sum()
    val days = gaps.sum()
    val shrink = if (needed > width) width / needed else 1f
    val spare = (width - needed).coerceAtLeast(0f)
    var at = if (days == 0) spare / 2f else 0f
    val middles = mutableListOf<Float>()
    val lines = mutableListOf<ClosedFloatingPointRange<Float>>()
    for (index in gaps.indices) {
        if (gaps[index] > 0) {
            val length = gapRooms[index] * shrink + spare * gaps[index] / days
            lines += at..(at + length)
            at += length
        }
        val room = rooms[index] * shrink
        middles += at + room / 2f
        at += room
    }
    return TimelineLayout(middles, lines)
}

/** The stop whose middle is nearest to [x], or null without stops. */
fun nearestStop(middles: List<Float>, x: Float): Int? = middles.indices.minByOrNull { abs(middles[it] - x) }

/**
 * The trip as a line of dots, one for each pin with a day, in the color of its first tag
 * (`TripTimeline` in `packages/ui`), on the orange dotted line of the map's route. The open pin's dot is larger with a ring; a tap on another
 * opens that pin.
 */
@Composable
fun TripTimeline(
    stops: List<TimelineStop>,
    current: Int,
    onPin: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** The color behind the line, which keeps the dots apart from it. */
    ground: Color = MaterialTheme.colorScheme.background,
) {
    if (stops.size < 2) return
    val gaps = timelineDayGaps(stops.map { it.date })
    val surface = ground
    // The orange dotted line of the map's route.
    val line = MaterialTheme.colorScheme.tertiary
    val usual = MaterialTheme.colorScheme.primary
    val latest by rememberUpdatedState(stops to onPin)
    Canvas(
        modifier
            .fillMaxWidth()
            // Room for the ring of a current stop at either end.
            .padding(horizontal = 8.dp)
            .height(28.dp)
            .semantics { contentDescription = "Trip timeline" }
            .pointerInput(gaps, current) {
                detectTapGestures { tap ->
                    val (all, open) = latest
                    val layout = timelineLayout(gaps, current, size.width.toFloat(), density)
                    nearestStop(layout.middles, tap.x)?.let { if (it != current) open(all[it].slug) }
                }
            },
    ) {
        val layout = timelineLayout(gaps, current, size.width, density)
        val y = size.height / 2f
        for (stretch in layout.lines) {
            routeDots(line, stretch.start, stretch.endInclusive, y)
        }
        // The current stop last, so that it stays whole where a crowded trip overlaps.
        for (index in stops.indices.sortedBy { it == current }) {
            val color = stops[index].color?.let { Color(it) } ?: usual
            val middle = Offset(layout.middles[index], y)
            if (index == current) {
                drawCircle(lerp(surface, color, 0.4f), 10.dp.toPx(), middle)
                drawCircle(surface, 8.dp.toPx(), middle)
                drawCircle(color, 6.dp.toPx(), middle)
            } else {
                drawCircle(surface, 5.dp.toPx(), middle)
                drawCircle(color, 3.5.dp.toPx(), middle)
            }
        }
    }
}

/**
 * The orange dotted line of the map's route, as the pin's trip and the map's timeline draw it:
 * round dots of 3 dp, one every 6 dp (the web's `trip-timeline.module.css`, so change both together).
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.routeDots(color: Color, from: Float, to: Float, y: Float) {
    drawLine(
        color,
        Offset(from, y),
        Offset(to, y),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
        // A dash without length and a round end make a dot.
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.01f, 6.dp.toPx())),
    )
}

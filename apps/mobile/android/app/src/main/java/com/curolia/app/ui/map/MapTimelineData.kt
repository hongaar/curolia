package com.curolia.app.ui.map

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * One pin on the map's timeline, as `pinTimelineItems` in `apps/web/src/lib/pin-timeline.ts`
 * makes them. Change both together.
 */
data class TimelineItem(
    val id: String,
    val title: String,
    val look: MarkerLook,
    val dateLabel: String? = null,
    /** The pin's cover photo, when it is known. */
    val photoUrl: String? = null,
    /** Heading above the item, for the first one of a month. */
    val periodLabel: String? = null,
    /** Empty stretch of the line before the item, in the web's rem (16 dp). */
    val gap: Double = 0.0,
    /** The stretch before the item stands for more time than it shows. */
    val gapShortened: Boolean = false,
    /** Not on the line, because it has no date. */
    val offLine: Boolean = false,
)

private const val MOST_GAP = 7.0

/** From here on the line no longer shows how long the gap is. */
private const val SHORTENED_GAP_DAYS = 60L

/** Longer gaps in time get more room, but ever less so: years apart must stay scrollable. */
fun timelineGap(days: Long): Double = if (days > 0) min(MOST_GAP, ln(1.0 + days) / ln(2.0)) else 0.0

private fun day(text: String?): LocalDate? = text?.trim()?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun periodLabel(date: LocalDate, previous: LocalDate?, locale: Locale): String? {
    if (previous != null && previous.year == date.year && previous.month == date.month) return null
    val pattern = if (previous?.year == date.year) "LLLL" else "LLLL yyyy"
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}

/** Whether the map has a timeline at all: some pin has a date. Tag filters do not count. */
fun hasTimeline(pins: List<MapPin>): Boolean = pins.any { day(it.date) != null }

/** Oldest pin first; pins without a date follow at the end, off the line. */
fun timelineItems(pins: List<MapPin>, covers: Map<String, String>, locale: Locale = Locale.getDefault()): List<TimelineItem> {
    fun base(pin: MapPin) = TimelineItem(pin.id, pin.name, pin.look, photoUrl = covers[pin.id])
    var previousDate: LocalDate? = null
    var previousEnd: Long? = null
    val dated = pins.mapNotNull { pin -> day(pin.date)?.let { pin to it } }
        .sortedWith(compareBy({ it.second }, { it.first.id }))
        .map { (pin, date) ->
            val days = previousEnd?.let { date.toEpochDay() - it } ?: 0L
            val item = base(pin).copy(
                dateLabel = pinDates(pin.date?.trim()?.take(10), pin.endDate?.trim()?.take(10), locale, shortMonth = true),
                periodLabel = periodLabel(date, previousDate, locale),
                gap = timelineGap(days),
                gapShortened = days >= SHORTENED_GAP_DAYS,
            )
            previousDate = date
            previousEnd = max(previousEnd ?: Long.MIN_VALUE, (day(pin.endDate) ?: date).toEpochDay())
            item
        }
    val undated = pins.filter { day(it.date) == null }.mapIndexed { index, pin ->
        base(pin).copy(offLine = true, periodLabel = if (index == 0) "No date" else null)
    }
    return dated + undated
}

package com.curolia.app.ui.map

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as `apps/web/src/lib/pin-timeline.test.ts`. */
class MapTimelineDataTest {
    private fun pin(id: String, date: String?, endDate: String? = null, title: String? = id) =
        MapPin(id, id, title, 0.0, 0.0, date = date, endDate = endDate)

    @Test
    fun `longer gaps get more room, but ever less so`() {
        assertEquals(0.0, timelineGap(0), 0.0)
        assertEquals(0.0, timelineGap(-3), 0.0)
        assertEquals(1.0, timelineGap(1), 1e-9)
        assertEquals(3.0, timelineGap(7), 1e-9)
        assertEquals(7.0, timelineGap(4000), 0.0)
        assertTrue(timelineGap(30) > timelineGap(7))
    }

    @Test
    fun `orders pins by day and puts those without a day at the end`() {
        val items = timelineItems(
            listOf(pin("c", null), pin("b", "2026-03-04"), pin("a", "2026-03-02", "2026-03-03"), pin("d", null, title = null)),
            covers = mapOf("b" to "https://x/b.jpg"),
            locale = Locale.UK,
        )
        assertEquals(listOf("a", "b", "c", "d"), items.map { it.id })
        assertEquals("March 2026", items[0].periodLabel)
        assertEquals("2 – 3 Mar 2026", items[0].dateLabel)
        assertEquals(0.0, items[0].gap, 0.0)
        // The gap counts from the end of the days before.
        assertEquals(1.0, items[1].gap, 1e-9)
        assertEquals(null, items[1].periodLabel)
        assertEquals("https://x/b.jpg", items[1].photoUrl)
        assertTrue(items[2].offLine)
        assertEquals("No date", items[2].periodLabel)
        assertEquals(null, items[3].periodLabel)
        assertEquals("Untitled place", items[3].title)
    }

    @Test
    fun `names a new month, with its year only when that changes`() {
        val items = timelineItems(
            listOf(pin("a", "2025-12-30"), pin("b", "2026-01-02"), pin("c", "2026-04-20")),
            emptyMap(),
            Locale.UK,
        )
        assertEquals(listOf("December 2025", "January 2026", "April"), items.map { it.periodLabel })
        assertFalse(items[1].gapShortened)
        assertTrue(items[2].gapShortened)
    }

    @Test
    fun `a map has a timeline once a pin has a day`() {
        assertFalse(hasTimeline(listOf(pin("a", null))))
        assertTrue(hasTimeline(listOf(pin("a", null), pin("b", "2026-03-04"))))
    }
}

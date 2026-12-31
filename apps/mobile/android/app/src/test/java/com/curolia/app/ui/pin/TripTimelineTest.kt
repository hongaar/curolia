package com.curolia.app.ui.pin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTimelineTest {
    @Test
    fun `gaps count the days since the stop before`() {
        assertEquals(listOf(0, 0, 2, 5), timelineDayGaps(listOf("2026-03-02", "2026-03-02", "2026-03-04", "2026-03-09")))
        assertEquals(listOf(0, 1, 1), timelineDayGaps(listOf("2026-03-02", "sometime", "2026-03-09")))
    }

    @Test
    fun `stops of a day stand side by side and days are a line apart`() {
        // 11 + 17 (current) + 11 for the stops and two lines of at least 12: 63 needed of 133.
        val layout = timelineLayout(listOf(0, 0, 2, 5).drop(1), current = 1, width = 133f)
        // Same day: touching rooms. The spare 70 goes to the lines by their days, 2 to 5.
        assertEquals(listOf(5.5f, 51.5f, 127.5f), layout.middles)
        assertEquals(listOf(11f..43f, 60f..122f), layout.lines)
    }

    @Test
    fun `stops on one day stand in the middle`() {
        val layout = timelineLayout(listOf(0, 0), current = 0, width = 128f)
        assertEquals(listOf(58.5f, 72.5f), layout.middles)
        assertTrue(layout.lines.isEmpty())
    }

    @Test
    fun `a crowded trip shrinks by one factor and stays inside`() {
        val gaps = List(40) { if (it == 0) 0 else it % 2 }
        val layout = timelineLayout(gaps, current = 3, width = 200f)
        assertTrue(layout.middles.first() > 0f)
        assertTrue(layout.middles.last() < 200f)
        assertEquals(layout.middles, layout.middles.sorted())
    }

    @Test
    fun `a tap picks the nearest stop`() {
        assertEquals(1, nearestStop(listOf(5f, 50f, 120f), 70f))
        assertEquals(2, nearestStop(listOf(5f, 50f, 120f), 500f))
        assertNull(nearestStop(emptyList(), 10f))
    }
}

package com.curolia.app.ui.deleteaccount

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The same cases as `apps/web/src/lib/delete-account.test.ts`. */
@RunWith(RobolectricTestRunner::class)
class DeleteAccountTest {
    @Test
    fun readsTheSummary() {
        val summary = parseDeletionSummary(
            """{"maps":[{"name":"Italy","emoji":null,"visibility":"private","pins":12,"photos":1,"members":1}],
            "joined_maps":1,"pins_elsewhere":4,"comments":2}""",
        )
        assertEquals(DeletionSummary(listOf(DoomedMap("Italy", null, 12, 1, 1)), 1, 4, 2), summary)
        assertEquals("12 pins, 1 photo, shared with 1 person", doomedMapLine(summary.maps[0]))
    }

    @Test
    fun countsPinsAndPhotos() {
        assertEquals("1 pin, 0 photos", doomedMapLine(DoomedMap("A", null, 1, 0, 0)))
        assertEquals("2 pins, 3 photos, shared with 2 people", doomedMapLine(DoomedMap("A", null, 2, 3, 2)))
    }

    @Test
    fun saysWhatStays() {
        assertEquals(
            "You are a member of 1 map of other people. What you added there (4 pins, with photos) stays on those maps " +
                "without your name. Delete it first if you want it gone. Your 1 comment there is deleted.",
            whatStays(DeletionSummary(emptyList(), 1, 4, 1)),
        )
        assertEquals("You are a member of 2 maps of other people. Those maps stay as they are.", whatStays(DeletionSummary(emptyList(), 2, 0, 0)))
    }

    @Test
    fun onlyTheOwnAddressConfirms() {
        assertTrue(confirmsDeletion(" Anna@Example.com ", "anna@example.com"))
        assertFalse(confirmsDeletion("ann@example.com", "anna@example.com"))
        assertFalse(confirmsDeletion("", "anna@example.com"))
        assertFalse(confirmsDeletion("", null))
    }
}

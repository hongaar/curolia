package com.curolia.app.ui.mapsettings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleMapsImportTest {
    @Test
    fun `names lists as the plugin does`() {
        assertEquals("starred", GoogleList(GoogleListKind.Starred, "Starred places", 1).id)
        assertEquals("want-to-go", GoogleList(GoogleListKind.Collection, " Want  to Go ", 1).id)
        assertEquals("mymap-japan-2025", GoogleList(GoogleListKind.MyMap, "Japan 2025", 1).id)
    }

    @Test
    fun `reads the lists, starred places first`() {
        val lists = parseGoogleLists(
            """{"starred":true,"starredCount":4,"collections":[{"id":"x","name":"Want to go","itemCount":2}],"mymaps":[{"id":"y","name":"Japan","itemCount":1}]}""",
        )
        assertEquals(listOf("starred", "want-to-go", "mymap-japan"), lists.map { it.id })
        assertEquals(listOf(4, 2, 1), lists.map { it.places })
    }

    @Test
    fun `reads how far the download is`() {
        val status = parseGoogleMapsStatus(
            """{"linked":true,"hasExportCache":false,"listDiscoveryJob":{"id":"d","status":"resolving_coords","progress":15,"coordUrlsTotal":10,"coordUrlsDone":5}}""",
        )
        assertTrue(status.downloading)
        assertEquals(57, status.download!!.percent)
        assertFalse(status.importing)
    }

    @Test
    fun `says what is next`() {
        val linked = GoogleMapsStatus(linked = true)
        assertEquals(
            "Link Google Maps under Plugins in the account menu to import saved places.",
            googleMapsStatusLine(GoogleMapsStatus(linked = false)),
        )
        assertEquals("Import starred places, saved lists, and My Maps from Google Maps.", googleMapsStatusLine(linked))
        assertEquals("Google data ready · 2 lists", googleMapsStatusLine(linked.copy(downloaded = true, listCount = 2)))
        assertEquals("1 list added to this map", googleMapsStatusLine(linked.copy(downloaded = true, imported = setOf("starred"))))
    }

    @Test
    fun `takes only chosen lists that are not on the map`() {
        val starred = GoogleList(GoogleListKind.Starred, "Starred places", 4)
        val wanted = GoogleList(GoogleListKind.Collection, "Want to go", 2)
        val state = GoogleMapsState(
            GoogleMapsStatus(linked = true, downloaded = true, imported = setOf("starred")),
            lists = listOf(starred, wanted),
            selected = setOf("starred", "want-to-go"),
        )
        assertEquals(listOf(wanted), state.chosen)
        assertTrue(state.canImport)
        assertFalse(state.copy(selected = emptySet()).canImport)
    }
}

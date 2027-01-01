package com.curolia.app.ui.mapsettings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PolarstepsImportTest {
    private val japan = PolarstepsTrip("1", "https://www.polarsteps.com/anna/1-japan", "Japan", 24, 130)

    @Test
    fun `knows a trip's share link`() {
        assertTrue(isPolarstepsLink(" https://www.polarsteps.com/Anna/12345678-japan?s=secret "))
        assertTrue(isPolarstepsLink("https://polarsteps.com/Anna/12345678"))
        assertFalse(isPolarstepsLink("https://www.polarsteps.com/Anna"))
        assertFalse(isPolarstepsLink("https://example.com/Anna/12345678-japan"))
        assertFalse(isPolarstepsLink("https://www.polarsteps.com/Anna/japan"))
        assertFalse(isPolarstepsLink(""))
    }

    @Test
    fun `reads where an import stands`() {
        val status = parsePolarstepsStatus(
            """{"trips":[{"tripId":"1","shareUrl":"https://www.polarsteps.com/anna/1-japan","title":"Japan","stepCount":24,"photoCount":130}],
            "importedTripIds":["2"],"lastSyncAt":"2026-12-01T10:00:00.000Z","lastSyncSummary":{"added":3,"skipped":1,"failed":0,"photosImported":12},
            "importJob":{"id":"j","status":"importing","phase":"Importing steps…","processed":4,"total":24,"startedAt":"2026-12-02T10:00:00.000Z"}}""",
        )
        assertEquals(listOf(japan), status.trips)
        assertEquals(setOf("2"), status.imported)
        assertTrue(status.running)
        assertEquals("Importing steps…", polarstepsStatusLine(status))
        assertEquals("3 pins added, 1 skipped, 12 photos", summaryText(status.last!!))
    }

    @Test
    fun `an import that a later one overtook is not running`() {
        val status = parsePolarstepsStatus(
            """{"lastSyncAt":"2026-12-02T10:05:00.000Z","importJob":{"id":"j","status":"importing","startedAt":"2026-12-02T10:00:00.000Z"}}""",
        )
        assertFalse(status.running)
    }

    @Test
    fun `says what is ready without an import`() {
        assertEquals("Paste a Polarsteps share link to import steps and photos.", polarstepsStatusLine(parsePolarstepsStatus("{}")))
        assertEquals("1 trip ready to import", polarstepsStatusLine(PolarstepsStatus(trips = listOf(japan))))
        assertEquals("2 trips added to this map", polarstepsStatusLine(PolarstepsStatus(imported = setOf("1", "2"))))
    }

    @Test
    fun `takes only chosen trips that are not on the map`() {
        val norway = japan.copy(id = "2", steps = 1, photos = 0)
        val state = PolarstepsState(PolarstepsStatus(listOf(japan, norway), imported = setOf("2")), selected = setOf("1", "2"))
        assertEquals(listOf(japan), state.chosen)
        assertTrue(state.canImport)
        assertFalse(state.copy(selected = setOf("2")).canImport)
        assertEquals("Japan · 24 steps · 130 photos", tripLabel(japan))
        assertEquals("Japan · 1 step", tripLabel(norway))
    }
}

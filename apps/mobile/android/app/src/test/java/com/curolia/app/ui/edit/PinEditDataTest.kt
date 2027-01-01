package com.curolia.app.ui.edit

import java.time.Instant
import org.json.JSONObject
import com.curolia.app.ui.map.LngLat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinEditDataTest {
    @Test
    fun `reads a pin as a draft with its map`() {
        val (mapId, draft, at) = parsePinDraft(
            """[{"id":"p","map_id":"m","title":" Lisbon ","date":"2026-03-04","end_date":null,"lat":38.72,"lng":-9.14,
                "description":"A **long** walk\n\n- Tarts","pin_tags":[{"tag_id":"t1"},{"tag_id":"t2"}]}]""",
        )!!
        assertEquals("m", mapId)
        assertEquals(LngLat(-9.14, 38.72), at)
        assertEquals(PinDraft("Lisbon", "2026-03-04", null, "A **long** walk\n\n- Tarts", setOf("t1", "t2")), draft)
        assertNull(parsePinDraft("[]"))
    }

    @Test
    fun `a new link goes after the last one`() {
        assertEquals(PinLinks(), parsePinLinks("[]"))
        val links = parsePinLinks(
            """[{"id":"a","url":"https://www.example.com/x","title":"X","description":null,"sort_order":0},
                {"id":"b","url":"https://example.org","title":null,"description":null,"sort_order":4}]""",
        )
        assertEquals(listOf("a", "b"), links.links.map { it.id })
        assertEquals(5, links.nextOrder)
    }

    @Test
    fun `an empty pin is an empty draft`() {
        val (_, draft) = parsePinDraft("""[{"id":"p","map_id":"m","title":null,"date":null,"end_date":null,"description":null,"pin_tags":[]}]""")!!
        assertEquals(PinDraft(), draft)
    }

    @Test
    fun `the days must make sense, in the web form's words`() {
        assertNull(draftProblem(PinDraft()))
        assertNull(draftProblem(PinDraft(date = "2026-03-04", endDate = "2026-03-04")))
        assertEquals("Clear the end date or set a start date.", draftProblem(PinDraft(endDate = "2026-03-04")))
        assertEquals(
            "End date must be on or after the start date.",
            draftProblem(PinDraft(date = "2026-03-04", endDate = "2026-03-03")),
        )
    }

    @Test
    fun `saves what was typed, and nothing typed as nothing`() {
        val now = Instant.parse("2026-03-06T20:14:00Z")
        val filled = pinUpdate(PinDraft(" Lisbon ", "2026-03-04", "2026-03-06", "Hello\n"), now)
        assertEquals("Lisbon", filled.getString("title"))
        assertEquals("Hello\n", filled.getString("description"))
        assertEquals("2026-03-04", filled.getString("date"))
        assertEquals("2026-03-06", filled.getString("end_date"))
        assertEquals("2026-03-06T20:14:00Z", filled.getString("updated_at"))
        val empty = pinUpdate(PinDraft(title = "  ", description = " \n"), now)
        for (field in listOf("title", "description", "date", "end_date")) assertTrue(field, empty.isNull(field))
        assertTrue(JSONObject(empty.toString()).has("title"))
    }

    @Test
    fun `days go to the calendar and back`() {
        assertEquals("2026-03-04", millisToDay(dayToMillis("2026-03-04")))
        assertEquals("1969-12-31", millisToDay(-1))
        assertNull(dayToMillis(null))
        assertNull(dayToMillis("sometime"))
        assertNull(millisToDay(null))
        assertEquals("4 Mar 2026", shortDay("2026-03-04", java.util.Locale.UK))
        assertNull(shortDay("sometime"))
    }

    @Test
    fun `lists the photos that can be shown, with the cover the web would pick`() {
        val rows = com.curolia.app.ui.pin.parsePhotos(
            """[{"id":"a","storage_path":"m/p/a.jpg","is_cover":false},{"id":"b","storage_path":"m/p/b.jpg","is_cover":false},
               {"id":"c","storage_path":"m/p/gone.jpg","is_cover":false}]""",
        )
        val photos = pinPhotos(rows, mapOf("m/p/a.jpg" to "https://x/a", "m/p/b.jpg" to "https://x/b"))
        assertEquals(listOf("a", "b"), photos.photos.map { it.photo.id })
        // A photo that cannot be shown still has its place in the order.
        assertEquals(3, photos.nextOrder)
        assertEquals("a", photos.coverId)
        // The first photo is the cover when none is chosen, so choosing it saves no choice.
        assertEquals(null, photos.coverChoice("a"))
        assertEquals("b", photos.coverChoice("b"))
        assertEquals("b", photos.copy(photos = photos.photos.map { it.copy(chosen = it.photo.id == "b") }).coverId)
    }

    @Test
    fun `names a new photo's file and row as the web does`() {
        assertEquals("m1/p1/u-IMG_2026_03_04_a_b_.jpg", photoPath("m1", "p1", "u", "IMG 2026/03:04 (a b).jpg".replace("/", "_").replace(":", "_")))
        assertEquals("m1/p1/u-a_b.jpg", photoPath("m1", "p1", "u", "a  b.jpg"))
        val row = photoRow("m1", "p1", "m1/p1/u-a.jpg", 2, 4000, 3000)
        assertEquals(4000, row.getInt("width"))
        assertEquals(2, row.getInt("sort_order"))
        assertEquals(false, photoRow("m1", "p1", "x", 0, null, null).has("width"))
    }
}

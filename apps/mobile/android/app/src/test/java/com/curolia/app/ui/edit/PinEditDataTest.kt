package com.curolia.app.ui.edit

import java.time.Instant
import androidx.compose.ui.geometry.Offset
import org.json.JSONObject
import com.curolia.app.ui.map.LngLat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinEditDataTest {
    @Test
    fun `reads a pin as a draft with its map`() {
        val (mapId, draft, at, place) = parsePinDraft(
            """[{"id":"p","map_id":"m","title":" Lisbon ","date":"2026-03-04","end_date":null,"lat":38.72,"lng":-9.14,
                "description":"A **long** walk\n\n- Tarts","location_label_detail":"city_country",
                "geocode":{"source":"photon","lat":38.72,"lng":-9.14,"properties":{"street":"Rua","city":"Lisbon","country":"Portugal"}},"pin_tags":[{"tag_id":"t1"},{"tag_id":"t2"}]}]""",
        )!!
        assertEquals("m", mapId)
        assertEquals(LngLat(-9.14, 38.72), at)
        assertEquals(PinDraft("Lisbon", "2026-03-04", null, "A **long** walk\n\n- Tarts", setOf("t1", "t2")), draft)
        assertEquals("Lisbon, Portugal", place.name)
        assertTrue(knowsPlace(place.geocode, at))
        assertNull(parsePinDraft("[]"))
    }

    @Test
    fun `knows whether leaving the form loses something`() {
        val form = PinEditState.Editing(emptyList(), PinDraft("Lisbon", tagIds = setOf("t1")))
        assertFalse(form.unsaved)
        assertTrue(form.copy(draft = form.draft.copy(title = "Porto")).unsaved)
        assertFalse(form.copy(draft = form.draft.copy(title = "Porto")).copy(draft = form.draft).unsaved)
        assertTrue(form.copy(linkDraft = "example.org").unsaved)
        assertTrue(form.copy(placeNamed = true).unsaved)
        // An address that is looked up is not the person's edit.
        assertFalse(form.copy(place = PinPlace(looking = true)).unsaved)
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
        val filled = pinUpdate(PinDraft(" Lisbon ", "2026-03-04", "2026-03-06", "Hello\n"), PinPlace(), now)
        assertEquals("Lisbon", filled.getString("title"))
        assertEquals("Hello\n", filled.getString("description"))
        assertEquals("2026-03-04", filled.getString("date"))
        assertEquals("2026-03-06", filled.getString("end_date"))
        assertEquals("2026-03-06T20:14:00Z", filled.getString("updated_at"))
        val empty = pinUpdate(PinDraft(title = "  ", description = " \n"), PinPlace(), now)
        for (field in listOf("title", "description", "date", "end_date")) assertTrue(field, empty.isNull(field))
        assertTrue(JSONObject(empty.toString()).has("title"))
    }

    private val lisbon = JSONObject("""{"source":"photon","lat":38.72,"lng":-9.14,"properties":{"street":"Rua","city":"Lisbon","state":"Lisbon","country":"Portugal"}}""")

    @Test
    fun `offers the names the address allows, and saves the chosen one`() {
        val place = pinPlace(lisbon, null)
        // Not with the region, which has the name of the town.
        assertEquals(
            mapOf("street_city_country" to "Rua, Lisbon, Portugal", "city_country" to "Lisbon, Portugal", "region_country" to "Lisbon, Portugal", "country" to "Portugal"),
            place.names,
        )
        assertEquals("street_city_country", place.pattern)
        assertEquals("street_city_country", pinPlace(lisbon, "city_region_country").pattern)
        val saved = pinUpdate(PinDraft(), place.copy(pattern = "country"), Instant.EPOCH)
        assertEquals("country", saved.getString("location_label_detail"))
        // What was stored already is not sent again, but an address that was just looked up is.
        assertEquals(false, saved.has("geocode"))
        assertTrue(pinUpdate(PinDraft(), pinPlace(lisbon, null, fresh = true), Instant.EPOCH).has("geocode"))
        // Nothing is known, so nothing is overwritten.
        assertEquals(false, pinUpdate(PinDraft(), PinPlace(), Instant.EPOCH).has("location_label_detail"))
    }

    @Test
    fun `an address counts only for the spot it was asked for`() {
        assertTrue(knowsPlace(lisbon, LngLat(-9.14, 38.72)))
        assertEquals(false, knowsPlace(lisbon, LngLat(-9.15, 38.72)))
        assertEquals(false, knowsPlace(null, LngLat(-9.14, 38.72)))
    }

    @Test
    fun `a dragged photo goes to the nearest place`() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
        val grid = TileGrid(columns = 3, side = 100f, gap = 10f)
        assertEquals(Offset(110f, 110f), grid.corner(4))
        assertEquals(210f, grid.height(4))
        assertEquals(0f, grid.height(0))
        assertEquals(1, grid.nearest(Offset(60f, 0f), 7))
        assertEquals(0, grid.nearest(Offset(-80f, -300f), 7))
        // Past the last photo is still the last place.
        assertEquals(6, grid.nearest(Offset(220f, 900f), 7))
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
        // It is saved after the others when those are put in another order.
        assertEquals(listOf("c"), photos.hidden)
        val turned = photos.inOrder(listOf("b", "a"))
        assertEquals(listOf("b", "a"), turned.photos.map { it.photo.id })
        assertEquals("b", turned.coverId)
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

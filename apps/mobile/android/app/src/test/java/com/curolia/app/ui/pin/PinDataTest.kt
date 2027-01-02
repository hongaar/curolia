package com.curolia.app.ui.pin

import com.curolia.app.data.parseSignedUrls
import com.curolia.app.ui.map.parseHexColor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class PinDataTest {
    private fun geocode(vararg pairs: Pair<String, String>) =
        JSONObject().put("properties", JSONObject(mapOf(*pairs)))

    private val rome = geocode("street" to "Via Appia", "city" to "Rome", "state" to "Lazio", "country" to "Italy")

    @Test
    fun `the place follows the pin's pattern`() {
        assertEquals("Via Appia, Rome, Italy", placeLabel(rome, "street_city_country"))
        assertEquals("Rome, Lazio, Italy", placeLabel(rome, "city_region_country"))
        assertEquals("Italy", placeLabel(rome, "country"))
    }

    @Test
    fun `without a pattern the place is street, city and country`() {
        assertEquals("Via Appia, Rome, Italy", placeLabel(rome, null))
        assertEquals("Via Appia, Rome, Italy", placeLabel(rome, "something else"))
    }

    @Test
    fun `a place that lacks a level uses the first pattern it can fill`() {
        assertEquals("Rome, Italy", placeLabel(geocode("town" to "Rome", "country" to "Italy"), null))
        assertEquals("Italy", placeLabel(geocode("country" to "Italy"), null))
        assertNull(placeLabel(geocode("country" to "Italy"), "city_country"))
        assertNull(placeLabel(null, null))
        assertNull(placeLabel(JSONObject(), null))
    }

    @Test
    fun `a pattern that would say the same name twice is not used`() {
        val luxembourg = geocode("city" to "Luxembourg", "country" to "Luxembourg")
        assertEquals("Luxembourg", placeLabel(luxembourg, null))
    }

    @Test
    fun `reads a pin with its tags`() {
        val pin = parsePinDetail(
            """[{"id":"p1","slug":"rome","title":" Rome ","date":"2026-03-04","end_date":null,"description":"Hello",
               "geocode":{"properties":{"city":"Rome","country":"Italy"}},"location_label_detail":"city_country",
               "pin_tags":[{"tags":{"id":"t1","name":"Food","color":"#6366f1","icon_emoji":"🍝"}},{"tags":null}]}]""",
        )!!
        assertEquals("Rome", pin.title)
        assertEquals("2026-03-04", pin.date)
        assertNull(pin.endDate)
        assertEquals("Rome, Italy", pin.place)
        assertEquals(listOf("Food"), pin.tags.map { it.name })
        assertNull(parsePinDetail("[]"))
    }

    @Test
    fun `a pin without a title has a name`() {
        val pin = parsePinDetail("""[{"id":"p1","slug":"x","title":null,"geocode":null,"pin_tags":[]}]""")!!
        assertEquals("Untitled place", pin.name)
        assertNull(pin.place)
    }

    @Test
    fun `photos get a signed address, or the other service's`() {
        val photos = parsePhotos(
            """[{"id":"a","storage_path":"m/p/a.jpg","external_ref":null,"width":4000,"height":3000,"is_cover":true},
                {"id":"b","storage_path":null,"external_ref":{"displayUrl":"https://photos.example/b"},"width":null,"height":null,"is_cover":false},
                {"id":"c","storage_path":"m/p/c.jpg","external_ref":null,"width":10,"height":10,"is_cover":false}]""",
        )
        val signed = parseSignedUrls(
            """[{"path":"m/p/a.jpg","signedURL":"/object/sign/pin-photos/m/p/a.jpg?token=1","error":null},
                {"path":"m/p/c.jpg","signedURL":null,"error":"Either the object does not exist or you do not have access to it"}]""",
            "https://db.example/storage/v1",
        )
        val shown = photosToShow(photos, signed)
        assertEquals(listOf("a", "b"), shown.map { it.id })
        assertEquals("https://db.example/storage/v1/object/sign/pin-photos/m/p/a.jpg?token=1", shown[0].url)
        assertEquals("https://photos.example/b", shown[1].url)
        assertEquals(4f / 3f, shown[0].shape, 0.001f)
        assertEquals(4f / 3f, shown[1].shape, 0.001f)
    }

    @Test
    fun `a link is named by its title, or by the place in a map address`() {
        assertEquals("Da Enzo", linkTitle(" Da Enzo ", "https://www.example.com/x"))
        assertEquals("Caffè Greco", linkTitle("Google Maps", "https://www.google.com/maps/place/Caff%C3%A8+Greco/@41.9,12.4,17z"))
        assertEquals("pizza near rome", linkTitle(null, "https://maps.google.com/?q=pizza+near+rome"))
        assertEquals("Google Maps", linkTitle("Google Maps", "https://maps.google.com/?q=41.9,12.4"))
        assertEquals("Villa Borghese", linkTitle("Maps", "https://maps.apple.com/?address=Villa%20Borghese"))
        assertEquals("example.com", linkTitle(null, "https://www.example.com/a/b"))
        assertEquals("example.com", linkDomain("https://WWW.example.com/a"))
        assertEquals("not an address", linkDomain("not an address"))
    }

    @Test
    fun `reads links and leaves out one without an address`() {
        val links = parseLinks(
            """[{"id":"1","url":"https://www.example.com/menu","title":null,"description":" Good food ","image_url":"https://www.example.com/menu.jpg"},
                {"id":"2","url":"","title":"Nothing","description":null}]""",
        )
        assertEquals(listOf(PinLink("1", "https://www.example.com/menu", "example.com", "example.com", "Good food", "https://www.example.com/menu.jpg")), links)
        assertEquals(PinPhoto("link-1", "https://www.example.com/menu.jpg"), links.single().picture)
    }

    private val trip = """[{"id":"c","slug":"third","title":"Third","date":"2026-03-06"},
        {"id":"b","slug":"second","title":null,"date":"2026-03-04"},
        {"id":"a","slug":"first","title":"First","date":"2026-03-04","pin_tags":[{"tags":{"color":"#6366f1"}}]},
        {"id":"d","slug":"undated","title":"No day","date":null}]"""

    @Test
    fun `a pin's place in the trip follows the days, then the ids`() {
        val stops = listOf(
            TimelineStop("first", "First", parseHexColor("#6366f1"), "2026-03-04"),
            TimelineStop("second", "Untitled place", null, "2026-03-04"),
            TimelineStop("third", "Third", null, "2026-03-06"),
        )
        assertEquals(TripPlace(1, 3, null, TripStop("second", "Untitled place"), stops), tripPlace(trip, "a"))
        assertEquals(TripPlace(2, 3, TripStop("first", "First"), TripStop("third", "Third"), stops), tripPlace(trip, "b"))
        assertEquals(TripPlace(3, 3, TripStop("second", "Untitled place"), null, stops), tripPlace(trip, "c"))
    }

    @Test
    fun `a pin of the trip is known by name and day before it is read`() {
        val pin = PinDetail("a", "first", "First", mapId = "m", trip = tripPlace(trip, "a"))
        val next = pin.ahead("second")!!
        assertEquals("Untitled place", next.name)
        assertEquals(tripPlace(trip, "b"), next.trip)
        assertNull(pin.ahead("gone"))
        assertNull(PinDetail("a", "first", "First").ahead("second"))
    }

    @Test
    fun `no place in the trip without a day or without another dated pin`() {
        assertNull(tripPlace(trip, "d"))
        assertNull(tripPlace("""[{"id":"a","slug":"first","title":"First","date":"2026-03-04"}]""", "a"))
    }

    @Test
    fun `the footer names who made the pin, or who changed it last`() {
        val zone = java.time.ZoneId.of("Europe/Rome")
        val made = JSONObject(
            """{"created_at":"2026-03-04T13:05:00+00:00","updated_at":"2026-03-04T13:05:00+00:00",
                "creator":{"display_name":"Anna"},"modifier":{"display_name":"Ben"}}""",
        )
        assertEquals("Created 4 Mar 2026, 14:05 by Anna", pinFooter(made, zone, java.util.Locale.UK))
        val changed = JSONObject(
            """{"created_at":"2026-03-04T13:05:00+00:00","updated_at":"2026-03-06T20:14:00+00:00",
                "creator":{"display_name":"Anna"},"modifier":null}""",
        )
        assertEquals("Modified 6 Mar 2026, 21:14", pinFooter(changed, zone, java.util.Locale.UK))
        assertNull(pinFooter(JSONObject(), zone, java.util.Locale.UK))
    }

    @Test
    fun theCoverIsTheChosenPhotoOrElseTheFirst() {
        val photos = listOf(PinPhoto("a", "a"), PinPhoto("b", "b"))
        assertEquals("a", PinDetail("1", "x", null, photos = photos).cover?.id)
        assertEquals("b", PinDetail("1", "x", null, photos = photos, coverId = "b").cover?.id)
        assertEquals("a", PinDetail("1", "x", null, photos = photos, coverId = "gone").cover?.id)
        assertEquals(null, PinDetail("1", "x", null).cover)
    }

    @Test
    fun `a pin that was read is remembered until a pin changes`() {
        val pin = PinDetail("p1", "rome", "Rome", mapId = "m1")
        ReadPins.keep(pin, readAt = 7)
        assertEquals(pin, ReadPins.of("p1", now = 7))
        assertTrue(ReadPins.has("m1", "rome", now = 7))
        assertFalse(ReadPins.has("m2", "rome", now = 7))
        assertNull(ReadPins.of("p1", now = 8))
        // A pin read after the change starts the memory anew.
        ReadPins.keep(PinDetail("p2", "lisbon", "Lisbon", mapId = "m1"), readAt = 8)
        assertNull(ReadPins.of("p1", now = 8))
        assertFalse(ReadPins.has("m1", "rome", now = 8))
    }
}

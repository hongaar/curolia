package com.curolia.app.ui.pin

import com.curolia.app.data.parseSignedUrls
import org.json.JSONObject
import org.junit.Assert.assertEquals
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
}

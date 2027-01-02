package com.curolia.app.ui.pin

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinPlaceDetailsTest {
    private fun row(key: String, value: String, source: String = "poi", updated: String = "2026-03-04T10:00:00+00:00") =
        """{"field_key":"$key","source_plugin_id":"$source","value":$value,"updated_at":"$updated"}"""

    private fun details(vararg rows: String) = placeDetails(parsePlaceFacts("[${rows.joinToString(",")}]"))

    @Test
    fun showsTheKindOfPlaceAsALineAndTheRestAsRows() {
        val shown = details(
            row("place_name", """{"label":"Da Enzo"}"""),
            row("place_type", """{"label":"Restaurant"}"""),
            row("cuisine", """{"label":"Italian"}"""),
            row("wheelchair_access", """{"level":"yes"}"""),
            row("dog_policy", """{"level":"no"}"""),
            row("dietary_options", """{"labels":["Vegetarian"," Vegan ",""]}"""),
            row("opening_hours", """{"raw":"Mo-Fr 12:00-15:00; Sa 19:00-23:00"}"""),
            row("phone", """{"tel":"+39061234567","display":"+39 06 123 4567"}"""),
            row("website", """{"url":"https://www.daenzo.example/menu/dinner/today/"}"""),
            row("email", """{"email":"ciao@daenzo.example"}"""),
        )!!
        assertEquals(
            listOf(PlaceWord("Restaurant"), PlaceWord("Italian"), PlaceWord("Wheelchair friendly", true), PlaceWord("Dogs unwelcome", false)),
            shown.line,
        )
        assertEquals(
            listOf(
                PlaceRow("dietary_options", "Vegetarian · Vegan"),
                PlaceRow("opening_hours", "Mo-Fr 12:00-15:00\nSa 19:00-23:00"),
                PlaceRow("phone", "+39 06 123 4567", "tel:+39061234567"),
                PlaceRow("website", "daenzo.example/menu/dinner/…", "https://www.daenzo.example/menu/dinner/today/"),
                PlaceRow("email", "ciao@daenzo.example", "mailto:ciao@daenzo.example"),
            ),
            shown.rows,
        )
        assertEquals(listOf("Points of interest"), shown.sources)
    }

    @Test
    fun saysLimitedAccessWithoutAMark() {
        assertEquals(listOf(PlaceWord("Limited wheelchair access"), PlaceWord("Dogs welcome", true)), details(row("wheelchair_access", """{"level":"limited"}"""), row("dog_policy", """{"level":"leashed"}"""))!!.line)
    }

    @Test
    fun doesNotRepeatAKindThatIsAlsoTheCuisine() {
        assertEquals(listOf(PlaceWord("Pizza")), details(row("place_type", """{"label":"Pizza"}"""), row("cuisine", """{"label":"Pizza"}"""))!!.line)
    }

    @Test
    fun letsAPluginsFactWinOverATypedOneAndElseTheNewest() {
        val typed = row("phone", """{"tel":"111"}""", source = TYPED_BY_HAND, updated = "2026-05-01T10:00:00+00:00")
        val found = row("phone", """{"tel":"222"}""")
        assertEquals("222", details(typed, found)!!.rows.single().text)
        assertEquals("222", details(found, typed)!!.rows.single().text)
        val newer = row("phone", """{"tel":"333"}""", updated = "2026-06-01T10:00:00+00:00")
        assertEquals("333", details(found, newer)!!.rows.single().text)
        // What was typed names no plugin.
        assertEquals(emptyList<String>(), details(typed)!!.sources)
    }

    @Test
    fun leavesOutWhatIsNotWellFormedOrNeverShown() {
        assertNull(details(row("place_name", """{"label":"Da Enzo"}"""), row("brand", """{"label":"X"}"""), row("phone", """{"tel":" "}"""), row("wheelchair_access", """{"level":"maybe"}"""), row("mood", """{"label":"fine"}""")))
        assertNull(details())
    }

    @Test
    fun shortensASitesAddress() {
        assertEquals("example.com", websiteLabel("https://www.example.com/"))
        assertEquals("example.com/a/b", websiteLabel("https://example.com/a/b/"))
        assertEquals("example.com/a/b/…", websiteLabel("https://example.com/a/b/c?x=1"))
        assertEquals("example.com/menu", websiteLabel("www.example.com/menu/"))
    }

    @Test
    fun knowsWhenAMapLooksPlacesUpByItself() {
        assertTrue(looksPlacesUp(JSONObject("""{"enabled":true,"config":{"syncEvents":["pin_coordinates_changed"]}}""")))
        assertFalse(looksPlacesUp(JSONObject("""{"enabled":false,"config":{"syncEvents":["pin_coordinates_changed"]}}""")))
        assertFalse(looksPlacesUp(JSONObject("""{"enabled":true,"config":{"syncEvents":[]}}""")))
        assertFalse(looksPlacesUp(JSONObject("""{"enabled":true,"config":null}""")))
        assertFalse(looksPlacesUp(null))
    }

    @Test
    fun knowsWhenAPinWasLookedAtBefore() {
        val now = Instant.parse("2026-03-10T12:00:00Z")
        fun stored(rest: String, at: String = "2026-03-08T12:00:00.000Z") = JSONObject("""{"schemaVersion":1,"lat":41.9,"lng":12.5,"fetchedAt":"$at",$rest}""")
        assertTrue(lookedAt(stored(""""noPoi":true"""), 41.9, 12.5, now))
        assertTrue(lookedAt(stored(""""osmType":"node","osmId":5,"tags":{"amenity":"cafe"}"""), 41.90005, 12.5, now))
        // Moved since, looked at more than a week ago, or not in the plugin's shape.
        assertFalse(lookedAt(stored(""""noPoi":true"""), 41.9002, 12.5, now))
        assertFalse(lookedAt(stored(""""noPoi":true""", at = "2026-03-01T12:00:00.000Z"), 41.9, 12.5, now))
        assertFalse(lookedAt(stored(""""osmType":"area","osmId":5,"tags":{}"""), 41.9, 12.5, now))
        assertFalse(lookedAt(null, 41.9, 12.5, now))
    }
}

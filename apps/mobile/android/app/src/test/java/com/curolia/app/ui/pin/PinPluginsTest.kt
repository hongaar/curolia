package com.curolia.app.ui.pin

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinPluginsTest {
    private fun article(change: JSONObject.() -> Unit = {}) = JSONObject(
        """{"schemaVersion":2,"lat":41.89,"lng":12.49,"fetchedAt":"2026-03-02T10:00:00Z","wikidataId":"Q10285",
            "wikipediaLang":"it","wikipediaTitle":"Colosseo","wikipediaUrl":"https://it.wikipedia.org/wiki/Colosseo",
            "label":"Colosseum","extract":"An amphitheatre.","thumbnailUrl":null,"distanceM":12,"placeType":null}""",
    ).apply(change)

    @Test
    fun readsWhatThePluginsStored() {
        val stored = storedPluginData(
            """[{"plugin_type_id":"wikidata","data":{"a":1}},{"plugin_type_id":"route","data":{"b":2}},{"plugin_type_id":"x","data":null}]""",
        )
        assertEquals(setOf("wikidata", "route"), stored.keys)
        assertEquals(emptyMap<String, JSONObject>(), storedPluginData("nonsense"))
    }

    @Test
    fun readsALinkedPlace() {
        val answer = """{"place":{"placeId":"p1","name":"Colosseum","subtitle":"monument","pinCount":3,
            "metadata":{"wikipedia_extract":{"value":" An amphitheatre. "}}}}"""
        val place = parseLinkedPlace(answer)
        assertEquals(LinkedPlace("monument", 3, "An amphitheatre."), place)
        assertEquals(listOf("Type" to "monument", "Saved by" to "3 travelers"), place?.facts)
    }

    @Test
    fun aLinkedPlaceSavedOnceHasOneTraveler() {
        assertEquals(listOf("Saved by" to "1 traveler"), parseLinkedPlace("""{"place":{"pinCount":1}}""")?.facts)
    }

    @Test
    fun aLinkedPlaceWithNothingToShowIsNone() {
        assertNull(parseLinkedPlace("""{"place":{"name":"Place","pinCount":0,"metadata":{}}}"""))
        assertNull(parseLinkedPlace("""{"error":"place_not_found"}"""))
    }

    @Test
    fun readsAnArticle() {
        assertEquals(
            PinArticle("Colosseum", "An amphitheatre.", "https://it.wikipedia.org/wiki/Colosseo", null, "IT"),
            parseArticle(article()),
        )
    }

    @Test
    fun anEnglishArticleHasNoLanguageBadge() {
        assertNull(parseArticle(article { put("wikipediaLang", "en") })?.language)
        // The first version of the stored shape had no language and was always English.
        assertNull(parseArticle(article { put("schemaVersion", 1) })?.language)
    }

    @Test
    fun aLabelThatIsOnlyANumberGivesWayToTheArticlesName() {
        assertEquals("Colosseo", parseArticle(article { put("label", "Q10285") })?.title)
    }

    @Test
    fun aDeclinedSuggestionIsNoArticle() {
        assertNull(parseArticle(JSONObject("""{"schemaVersion":1,"lat":1,"lng":2,"fetchedAt":"x","declined":true}""")))
        assertNull(parseArticle(article { remove("extract") }))
        assertNull(parseArticle(article { put("schemaVersion", 3) }))
        assertNull(parseArticle(null))
    }

    @Test
    fun anArticlesPictureIsNotOneOfThePinsPhotos() {
        val picture = parseArticle(article { put("thumbnailUrl", "https://example.com/a.jpg") })?.picture
        assertEquals("https://example.com/a.jpg", picture?.url)
        assertEquals(true, picture?.id?.startsWith(LINK_PICTURE))
    }

    @Test
    fun writesARouteAsTheWebDoes() {
        val route = JSONObject("""{"profile":"hiking","distanceMeters":12440,"ascentMeters":379.6,"coordinates":[[1,2],[3,4]]}""")
        assertEquals("hiking · 12.4 km · 380 m ascent", parseRoute(route)?.summary)
        assertEquals("hiking · 12.4 km", parseRoute(route.apply { remove("ascentMeters") })?.summary)
        assertNull(parseRoute(JSONObject("""{"profile":"hiking","distanceMeters":1,"coordinates":[]}""")))
        assertNull(parseRoute(null))
    }

    @Test
    fun readsThePinsMusic() {
        val track = """{"kind":"track","spotifyId":"abc","title":"Roma Capoccia","subtitle":"Antonello Venditti",
            "openUrl":"https://open.spotify.com/track/abc","imageUrl":null,"addedAt":"2026-03-02T10:00:00Z"}"""
        assertEquals(
            PinMusic("Roma Capoccia", "Antonello Venditti", "https://open.spotify.com/track/abc"),
            parseMusic(JSONObject("""{"schemaVersion":2,"items":[$track]}""")),
        )
        // A row that is not a track or playlist is passed over, as on the web.
        val playlist = track.replace("\"track\"", "\"playlist\"")
        assertEquals(true, parseMusic(JSONObject("""{"schemaVersion":2,"items":[{"kind":"album"},$playlist]}"""))?.playlist)
        assertNull(parseMusic(JSONObject("""{"schemaVersion":2,"items":[]}""")))
        assertNull(parseMusic(JSONObject("""{"schemaVersion":1,"items":[$track]}""")))
        assertNull(parseMusic(null))
    }
}

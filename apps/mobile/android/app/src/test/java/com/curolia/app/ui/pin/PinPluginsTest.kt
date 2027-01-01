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
}

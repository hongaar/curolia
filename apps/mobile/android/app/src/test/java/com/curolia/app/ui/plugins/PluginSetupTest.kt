package com.curolia.app.ui.plugins

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PluginSetupTest {
    private val directions = pluginSetup("directions") as PluginSetup.Choice
    private val wikidata = pluginSetup("wikidata") as PluginSetup.Choice

    @Test
    fun `starts with the first choice, also when what is stored is unknown`() {
        assertEquals("google_maps", directions.chosen(JSONObject()))
        assertEquals("auto", wikidata.chosen(JSONObject("""{"wikidata":{"wikipediaLanguage":"xx"}}""")))
        assertEquals("waze", directions.chosen(JSONObject("""{"directions":{"provider":"waze"}}""")))
    }

    @Test
    fun `a choice keeps what else is stored`() {
        val next = withChoice(JSONObject("""{"oauth":{"sub":"1"},"wikidata":{"other":true}}"""), wikidata, "nl")
        assertEquals("nl", wikidata.chosen(next))
        assertEquals(true, next.getJSONObject("wikidata").getBoolean("other"))
        assertEquals("1", next.getJSONObject("oauth").getString("sub"))
    }

    @Test
    fun `names the linked account as well as it can`() {
        assertEquals(AccountLink(true, "anna@example.com"), parseAccountLink("""{"linked":true,"email":"anna@example.com","sub":"1"}"""))
        assertEquals(AccountLink(true, "1"), parseAccountLink("""{"linked":true,"email":null,"sub":"1"}"""))
        assertEquals(AccountLink(false), parseAccountLink("""{"linked":false,"email":null,"sub":null}"""))
    }

    @Test
    fun `a plugin without setup has none`() = assertNull(pluginSetup("comments"))
}

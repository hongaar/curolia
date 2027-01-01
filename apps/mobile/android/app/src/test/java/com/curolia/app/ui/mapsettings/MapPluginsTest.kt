package com.curolia.app.ui.mapsettings

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MapPluginsTest {
    private val token = "0c2f0f7e-8d3c-4f2c-9a57-0123456789ab"

    private fun row(enabled: Boolean, config: String) = MapPluginRow(enabled, JSONObject(config))

    private fun on(plugin: String, row: MapPluginRow?) = pluginSwitches(plugin, row)!!.associate { it.switch to it.on }

    @Test
    fun `a map that never changed a plugin shows it, without visitors and without a feed`() {
        assertEquals(mapOf(PluginSwitch.OnMap to true, PluginSwitch.Anonymous to false), on("comments", null))
        assertEquals(mapOf(PluginSwitch.OnMap to true), on("open-meteo", null))
        assertEquals(mapOf(PluginSwitch.Feed to false), on("ical", null))
        assertEquals(mapOf(PluginSwitch.AutoLookup to false), on("poi", null))
    }

    @Test
    fun `visitors cannot be let in while the plugin is off on the map`() {
        val switches = pluginSwitches("reactions", row(false, """{"allowAnonymousReactions":true}"""))!!
        assertEquals(listOf(true, false), switches.map { it.open })
        assertEquals(listOf(false, true), switches.map { it.on })
    }

    @Test
    fun `plugins that do more than switches are left to the web`() {
        assertNull(pluginSwitches("polarsteps", null))
    }

    @Test
    fun `turning a switch keeps what else the plugin stored`() {
        val before = row(true, """{"allowAnonymousComments":true,"other":1}""")
        val off = turned("comments", PluginSwitch.OnMap, false, before) { token }
        assertEquals(false, off.enabled)
        assertEquals(1, off.config.getInt("other"))
        assertEquals(true, off.config.getBoolean("allowAnonymousComments"))
        val visitors = turned("reactions", PluginSwitch.Anonymous, true, row(true, "{}")) { token }
        assertEquals(true, visitors.config.getBoolean("allowAnonymousReactions"))
    }

    @Test
    fun `a feed gets a secret once and keeps it`() {
        val published = turned("ical", PluginSwitch.Feed, true, null) { token }
        assertEquals(token, feedToken(published))
        val stopped = turned("ical", PluginSwitch.Feed, false, published) { "never" }
        assertNull(feedToken(stopped))
        assertEquals(token, feedToken(turned("ical", PluginSwitch.Feed, true, stopped) { "never" }))
    }

    @Test
    fun `looking up places listens to moved pins`() {
        val on = turned("poi", PluginSwitch.AutoLookup, true, null) { token }
        assertEquals(JSONArray(listOf("pin_coordinates_changed")).toString(), on.config.getJSONArray("syncEvents").toString())
        assertEquals(mapOf(PluginSwitch.AutoLookup to true), on("poi", on))
        assertEquals("[]", turned("poi", PluginSwitch.AutoLookup, false, on) { token }.config.getJSONArray("syncEvents").toString())
    }

    @Test
    fun `reads the map's rows`() {
        val rows = parseMapPluginRows("""[{"plugin_type_id":"ical","enabled":true,"config":{"publishFeed":true}},{"plugin_type_id":"comments","enabled":false,"config":null}]""")
        assertEquals(false, rows["comments"]!!.enabled)
        assertEquals(0, rows["comments"]!!.config.length())
        assertEquals(true, rows["ical"]!!.config.getBoolean("publishFeed"))
    }
}

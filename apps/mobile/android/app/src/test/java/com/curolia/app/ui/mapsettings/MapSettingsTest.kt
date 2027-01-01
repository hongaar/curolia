package com.curolia.app.ui.mapsettings

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The view rules are the cases of `apps/web/src/lib/map-view-settings.test.ts`. */
@RunWith(RobolectricTestRunner::class)
class MapSettingsTest {
    private val all = ViewKind.entries.toSet()

    @Test
    fun `every view is on for a map that never chose`() {
        assertEquals(ViewChoices(ViewKind.Map, all), viewChoices(null, null))
    }

    @Test
    fun `a default view that is off gives way to the first that is on`() {
        val saved = JSONObject("""{"map":true,"blog":false,"gallery":true}""")
        assertEquals(ViewChoices(ViewKind.Map, setOf(ViewKind.Map, ViewKind.Gallery)), viewChoices("blog", saved))
    }

    @Test
    fun `turning off the default view moves the default`() {
        assertEquals(
            ViewChoices(ViewKind.Map, setOf(ViewKind.Map, ViewKind.Gallery)),
            ViewChoices(ViewKind.Blog, all).toggled(ViewKind.Blog, false),
        )
    }

    @Test
    fun `the last view stays on`() {
        val only = ViewChoices(ViewKind.Map, setOf(ViewKind.Map))
        assertEquals(only, only.toggled(ViewKind.Map, false))
    }

    @Test
    fun `the chosen default view is turned on`() {
        assertEquals(
            ViewChoices(ViewKind.Blog, all),
            ViewChoices(ViewKind.Map, setOf(ViewKind.Map, ViewKind.Gallery)).withDefault(ViewKind.Blog),
        )
    }

    @Test
    fun `a map row is read with the web's defaults`() {
        val read = parseMapSettings("""[{"name":"Japan","icon_emoji":null,"style":null,"description":null}]""")!!
        assertEquals(
            MapSettings("Japan", DEFAULT_MAP_ICON, MapStyle.Minimal, false, false, "", ViewChoices(), false),
            read,
        )
        assertNull(parseMapSettings("[]"))
    }

    @Test
    fun `saving trims the text and leaves the default icon out`() {
        val settings = MapSettings(
            name = " Japan ",
            icon = " ",
            style = MapStyle.Satellite,
            terrain = false,
            satelliteLabels = true,
            description = "  ",
            views = ViewChoices(ViewKind.Blog, setOf(ViewKind.Blog, ViewKind.Map)),
            route = true,
        )
        val row = mapSettingsRow(settings, Instant.parse("2026-05-01T10:00:00Z"))
        assertEquals("Japan", row.getString("name"))
        assertTrue(row.isNull("icon_emoji"))
        assertTrue(row.isNull("description"))
        assertEquals("satellite", row.getString("style"))
        assertEquals(true, row.getBoolean("style_satellite_labels"))
        assertEquals("blog", row.getString("default_map_view"))
        assertEquals("""{"map":true,"blog":true,"gallery":false}""", row.getJSONObject("enabled_map_views").toString())
        assertEquals(true, row.getBoolean("show_pin_route"))
        assertEquals("2026-05-01T10:00:00Z", row.getString("updated_at"))
        assertEquals("🗾", mapSettingsRow(settings.copy(icon = "🗾"), Instant.EPOCH).getString("icon_emoji"))
    }
}

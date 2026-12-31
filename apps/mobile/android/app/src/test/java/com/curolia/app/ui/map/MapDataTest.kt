package com.curolia.app.ui.map

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapDataTest {
    private val rows = """[
      {"id":"b","slug":"rome","title":"Rome","lat":41.9,"lng":12.5,
       "pin_tags":[{"tags":{"color":"#6366f1","icon_emoji":"🍝"}},{"tags":{"color":"#000000","icon_emoji":null}}]},
      {"id":"a","slug":"vatican","title":" ","lat":41.9,"lng":12.45,"pin_tags":[{"tags":{"color":"teal","icon_emoji":" "}}]},
      {"id":"c","slug":"sydney","title":null,"lat":-33.86,"lng":151.2,"pin_tags":[]}
    ]"""

    @Test
    fun `reads the rows the REST API returns, with the first tag's emoji and color`() {
        assertEquals(
            listOf(
                MapPin("b", "rome", "Rome", 41.9, 12.5, "🍝", 0xFF6366F1.toInt()),
                MapPin("a", "vatican", null, 41.9, 12.45),
                MapPin("c", "sydney", null, -33.86, 151.2),
            ),
            parsePins(rows),
        )
        assertEquals("Untitled place", parsePins(rows)[2].name)
    }

    @Test
    fun `draws close pins as one marker with a number, between them`() {
        val markers = markersAt(parsePins(rows), zoom = 3.0)
        assertEquals(listOf(listOf("a", "b"), listOf("c")), markers.map { marker -> marker.pins.map { it.id } })
        assertEquals(MarkerLook(null, null, badge = 2), markers[0].look)
        assertEquals(MarkerLook(null, null), markers[1].look)

        val feature = JSONObject(markersGeoJson(markers)).getJSONArray("features").getJSONObject(0)
        val coordinates = feature.getJSONObject("geometry").getJSONArray("coordinates")
        assertEquals(12.475, coordinates.getDouble(0), 1e-9)
        assertEquals(41.9, coordinates.getDouble(1), 1e-9)
        assertEquals("a", feature.getJSONObject("properties").getString("key"))
        assertEquals(markers[0].look.key, feature.getJSONObject("properties").getString("image"))
    }

    @Test
    fun `draws every pin by itself once zoomed in`() {
        assertEquals(3, markersAt(parsePins(rows), zoom = 12.0).size)
    }

    @Test
    fun `picks the same styles as the web map`() {
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/positron"), mapStyle("auto", dark = false))
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/dark"), mapStyle("auto", dark = true))
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/liberty"), mapStyle("street", dark = true))
        assertTrue(mapStyle("satellite", dark = false) is MapStyle.Json)
    }
}

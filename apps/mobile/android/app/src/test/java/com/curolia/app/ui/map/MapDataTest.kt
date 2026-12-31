package com.curolia.app.ui.map

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapDataTest {
    private val rows = """[
      {"slug":"rome","title":"Rome","lat":41.9,"lng":12.5},
      {"slug":"no-title","title":null,"lat":-33.86,"lng":151.2}
    ]"""

    @Test
    fun `reads the rows the REST API returns`() {
        assertEquals(
            listOf(MapPin("rome", "Rome", 41.9, 12.5), MapPin("no-title", null, -33.86, 151.2)),
            parsePins(rows),
        )
    }

    @Test
    fun `draws pins with longitude first, as GeoJSON wants`() {
        val feature = JSONObject(pinsGeoJson(parsePins(rows))).getJSONArray("features").getJSONObject(0)
        val coordinates = feature.getJSONObject("geometry").getJSONArray("coordinates")
        assertEquals(12.5, coordinates.getDouble(0), 0.0)
        assertEquals(41.9, coordinates.getDouble(1), 0.0)
        assertEquals("rome", feature.getJSONObject("properties").getString("slug"))
    }

    @Test
    fun `picks the same styles as the web map`() {
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/positron"), mapStyle("auto", dark = false))
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/dark"), mapStyle("auto", dark = true))
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/liberty"), mapStyle("street", dark = true))
        assertTrue(mapStyle("satellite", dark = false) is MapStyle.Json)
    }
}

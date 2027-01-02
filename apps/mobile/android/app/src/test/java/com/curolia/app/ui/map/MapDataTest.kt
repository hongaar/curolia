package com.curolia.app.ui.map

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapDataTest {
    private val rows = """[
      {"id":"b","slug":"rome","title":"Rome","lat":41.9,"lng":12.5,"date":"2026-03-04","end_date":"2026-03-09",
       "description":"## Day one\n\nWe had **the best** [carbonara](https://example.com) here.",
       "pin_tags":[{"tags":{"id":"t1","name":"Food","color":"#6366f1","icon_emoji":"🍝"}},{"tags":{"id":"t2","name":"Night","color":"#000000","icon_emoji":null}}]},
      {"id":"a","slug":"vatican","title":" ","lat":41.9,"lng":12.45,"date":null,"end_date":null,"description":" ",
       "pin_tags":[{"tags":{"id":"t3","name":"Odd","color":"teal","icon_emoji":" "}}]},
      {"id":"c","slug":"sydney","title":null,"lat":-33.86,"lng":151.2,"pin_tags":[]}
    ]"""

    @Test
    fun `a pin with photos gets a name for its cover that changes with the pins`() {
        val pins = parsePins("""[
          {"id":"a","slug":"lisbon","title":"Lisbon","lat":38.7,"lng":-9.1,"pin_tags":[],"photos":[{"id":"p1"}]},
          {"id":"b","slug":"rome","title":"Rome","lat":41.9,"lng":12.5,"pin_tags":[],"photos":[]}
        ]""")
        assertEquals(listOf(true, false), pins.map { it.hasPhoto })
        val named = withPhotoKeys(pins, version = 3)
        assertEquals(listOf("a@3", null), named.map { it.photoKey })
        assertEquals("a", photoKeyPin(named[0].photoKey!!))
        assertEquals("a@3", named[0].look.photo)
        assertEquals(null, markersAt(named, zoom = 3.0).first { it.pins[0].id == "b" }.look.photo)
    }

    @Test
    fun `reads the rows the REST API returns, with their tags`() {
        val pins = parsePins(rows)
        assertEquals(
            MapPin(
                "b", "rome", "Rome", 41.9, 12.5,
                listOf(PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt()), PinTag("t2", "Night", null, 0xFF000000.toInt())),
                "2026-03-04", "2026-03-09",
                "## Day one\n\nWe had **the best** [carbonara](https://example.com) here.",
            ),
            pins[0],
        )
        assertEquals(MapPin("a", "vatican", null, 41.9, 12.45, listOf(PinTag("t3", "Odd", null, null))), pins[1])
        assertEquals(MapPin("c", "sydney", null, -33.86, 151.2), pins[2])
        assertEquals("Untitled place", pins[2].name)
        assertEquals(MarkerLook("🍝", 0xFF6366F1.toInt()), pins[0].look)
    }

    @Test
    fun `words a pin's days like the web app`() {
        val english = java.util.Locale.ENGLISH
        assertEquals("4 March 2026", pinDates("2026-03-04", null, english))
        assertEquals("4 March 2026", pinDates("2026-03-04", "2026-03-04", english))
        assertEquals("4 – 9 March 2026", pinDates("2026-03-04", "2026-03-09", english))
        assertEquals("28 March – 2 April 2026", pinDates("2026-03-28", "2026-04-02", english))
        assertEquals("30 December 2026 – 2 January 2027", pinDates("2026-12-30", "2027-01-02", english))
        assertEquals(null, pinDates(null, "2026-03-09", english))
    }

    @Test
    fun `reads Markdown as plain text for the preview`() {
        assertEquals("Day one\nWe had the best carbonara here.", plainText(parsePins(rows)[0].description!!))
        assertEquals("One\nTwo", plainText("- One\n- Two\n\n![photo](a.jpg)"))
    }

    @Test
    fun `keeps the pins with any of the chosen tags`() {
        val pins = parsePins(rows)
        assertEquals(pins, filterByTags(pins, emptySet()))
        assertEquals(listOf("b"), filterByTags(pins, setOf("t2")).map { it.id })
        assertEquals(listOf("b", "a"), filterByTags(pins, setOf("t2", "t3")).map { it.id })
    }

    @Test
    fun `reads tags and the maps to switch to`() {
        assertEquals(
            listOf(PinTag("t1", "Food", "🍝", 0xFF6366F1.toInt())),
            parseTags("""[{"id":"t1","name":"Food","color":"#6366f1","icon_emoji":"🍝"}]"""),
        )
        assertEquals(
            listOf(MapChoice("1", "Italy", "🍝", "/anna/italy")),
            parseMapChoices("""[{"id":"1","name":"Italy","emoji":"🍝","path":"/anna/italy"}]"""),
        )
    }

    @Test
    fun `picks dark text for light tag colors`() {
        assertTrue(needsDarkText(0xFFFDE68A.toInt()))
        assertTrue(!needsDarkText(0xFF6366F1.toInt()))
    }

    @Test
    fun `lets the open pin stand for its group, with a ring`() {
        val markers = markersAt(parsePins(rows), zoom = 3.0, selectedId = "b")
        assertEquals(listOf("b", "a"), markers[0].pins.map { it.id })
        assertEquals(MarkerLook("🍝", 0xFF6366F1.toInt(), badge = 2, selected = true), markers[0].look)
        assertEquals(false, markers[1].selected)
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
        // Place names come as a whole style, and only the satellite map takes it.
        assertEquals(MapStyle.Json("{}"), mapStyle("satellite", dark = false, labelsStyle = "{}"))
        assertEquals(MapStyle.Address("https://tiles.openfreemap.org/styles/liberty"), mapStyle("street", dark = false, labelsStyle = "{}"))
    }

    @Test
    fun `reads the route's and the terrain's look as the web app writes them`() {
        val route = parseRouteLook(
            """{"light":{"line-color":"#e0662a","line-dasharray":[0,2.25],"line-width":4},"dark":{"line-color":"#f0803c","line-dasharray":[0,2.25],"line-width":4}}""",
        )
        assertEquals(RouteLook("#e0662a", "#f0803c", listOf(0f, 2.25f), 4f), route)
        val terrain = parseTerrain(
            """{"source":{"type":"raster-dem","tiles":["https://hills/{z}/{x}/{y}.webp"],"encoding":"terrarium","tileSize":512,"maxzoom":12},
               "paint":{"hillshade-exaggeration":0.35,"hillshade-shadow-color":"#473B24","hillshade-highlight-color":"#FFFFFF"}}""",
        )
        assertEquals(Terrain(listOf("https://hills/{z}/{x}/{y}.webp"), "terrarium", 512, 12f, 0.35f, "#473B24", "#FFFFFF"), terrain)
        // Without its look, nothing is drawn.
        assertEquals(null, parseRouteLook("{}"))
        assertEquals(null, parseTerrain("{}"))
    }

    @Test
    fun `the marker menu puts a tag on a pin and takes it off`() {
        val food = PinTag("t1", "Food", "🍝", null)
        val views = PinTag("t2", "Views", null, null)
        val pin = MapPin("1", "rome", "Rome", 41.9, 12.5, tags = listOf(food))
        assertEquals(listOf(food, views), pin.withTag(views, on = true).tags)
        // A tag it has already is not put on twice.
        assertEquals(listOf(food), pin.withTag(food, on = true).tags)
        assertEquals(emptyList<PinTag>(), pin.withTag(food, on = false).tags)
    }

    @Test
    fun `credits the sources of what the map draws`() {
        assertEquals(listOf("OpenStreetMap", "OpenFreeMap", "OpenMapTiles", "MapLibre"), mapCredits("street").map { it.name })
        assertEquals(listOf("OpenStreetMap", "OpenFreeMap", "OpenMapTiles", "Mapterhorn", "MapLibre"), mapCredits("street", terrain = true).map { it.name })
        assertEquals(listOf("Esri", "MapLibre"), mapCredits("satellite").map { it.name })
        assertEquals(listOf("Esri", "OpenStreetMap", "OpenFreeMap", "OpenMapTiles", "MapLibre"), mapCredits("satellite", labels = true).map { it.name })
    }

    @Test
    fun `the view switch follows the views the map has turned on`() {
        assertEquals(setOf(MapView.Map, MapView.Gallery), parseViews("map,gallery"))
        assertEquals(MapView.entries.toSet(), parseViews(null))
        assertEquals(MapView.entries.toSet(), parseViews(""))
        // The map's own view has an address of its own, so a map that opens on its gallery can still show its map.
        assertEquals("/map", MapView.Map.segment)
    }
}

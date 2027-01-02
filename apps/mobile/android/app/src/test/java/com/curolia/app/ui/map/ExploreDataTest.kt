package com.curolia.app.ui.map

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What `content.json` holds for Explore, in short: a category of places and one of routes. */
internal const val EXPLORE_SETUP = """{
  "teaser": 3,
  "look": {
    "fallbackColor": "#64748b",
    "poi": {"radius": 7, "selectedRadius": 10, "strokeWidth": 2, "strokeColor": "#ffffff", "opacity": 0.92},
    "route": {"width": 4, "selectedWidth": 6, "opacity": 0.85},
    "cluster": {"radius": 18, "color": "#334155", "strokeWidth": 2, "strokeColor": "#ffffff", "opacity": 0.88, "textSize": 12, "textColor": "#ffffff"}
  },
  "categories": [
    {"id": "poi:coffee", "label": "Coffee", "color": "#92400e", "plugin": "poi", "variant": "poi",
     "icon": ["M10 2v2", "M14 2v2", "M16 8a1 1 0 0 1 1 1v8a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V9a1 1 0 0 1 1-1h14a4 4 0 1 1 0 8h-1", "M6 2v2"],
     "filters": [{"id": "hiddenGems", "label": "Ranking", "kind": "ranking", "options": [{"id": "popular", "label": "Popular"}, {"id": "gems", "label": "Hidden gems"}], "defaultValue": "popular"}]},
    {"id": "poi:restaurants", "label": "Restaurants", "color": "#b45309", "plugin": "poi", "variant": "poi",
     "icon": ["M3 2v7c0 1.1.9 2 2 2h4a2 2 0 0 0 2-2V2", "M7 2v20", "M21 15V2a5 5 0 0 0-5 5v6c0 1.1.9 2 2 2zm0 0v7"], "filters": []},
    {"id": "poi:parks", "label": "Parks", "color": "#15803d", "plugin": "poi", "variant": "poi",
     "icon": ["m17 14 3 3.3a1 1 0 0 1-.7 1.7H4.7a1 1 0 0 1-.7-1.7L7 14h-.3a1 1 0 0 1-.7-1.7L9 9h-.2A1 1 0 0 1 8 7.3L12 3l4 4.3a1 1 0 0 1-.8 1.7H15l3 3.3a1 1 0 0 1-.7 1.7H17Z", "M12 22v-3"], "filters": []},
    {"id": "poi:fuel", "label": "Fuel", "color": "#dc2626", "plugin": "poi", "variant": "poi", "icon": ["M3 22h12", "M4 9h10"], "filters": [{"id": "open", "label": "Open", "kind": "multi", "options": [], "defaultValue": []}]},
    {"id": "route:hiking", "label": "Hiking", "color": "#0f766e", "plugin": "route", "variant": "route",
     "icon": ["M4 16v-2.38C4 11.5 2.97 10.5 3 8c.03-2.72 1.49-6 4.5-6C9.37 2 10 3.8 10 5.5c0 3.11-2 5.66-2 8.68V16a2 2 0 1 1-4 0Z", "M16 17h4", "M4 13h4"],
     "filters": [{"id": "maxDistance", "label": "Max distance", "kind": "distance", "defaultValue": 5000, "minMeters": 2000, "maxMeters": 20000, "stepMeters": 1000}]}
  ]
}"""

internal const val EXPLORE_ENTRIES = """[
  {"id": "place-1", "categoryId": "poi:coffee", "title": "Sant'Eustachio", "subtitle": "Piazza di S. Eustachio", "distanceMeters": 420.4, "filterValues": {},
   "featureKind": "place", "geometry": {"kind": "point", "lng": 12.475, "lat": 41.898}, "placeId": "pl-1",
   "preview": {"rating": 4.5, "categoryLabel": "Cafe"}, "detail": {"placeId": "pl-1", "name": "Sant'Eustachio", "lat": 41.898, "lng": 12.475, "pinCount": 3, "metadata": {}}},
  {"id": "place-2", "categoryId": "poi:coffee", "title": "Tazza d'Oro", "distanceMeters": 1530, "filterValues": {},
   "featureKind": "place", "geometry": {"kind": "point", "lng": 12.477, "lat": 41.899}, "placeId": "pl-2"},
  {"id": "cluster-1", "categoryId": "poi:coffee", "title": "12 places", "filterValues": {}, "featureKind": "cluster", "geometry": {"kind": "point", "lng": 12.5, "lat": 41.9}, "count": 12},
  {"id": "route-1", "categoryId": "route:hiking", "title": "Loop through Villa Borghese", "subtitle": "4.8 km hike", "filterValues": {},
   "featureKind": "route", "geometry": {"kind": "line", "coordinates": [[12.48, 41.91], [12.49, 41.92], [12.48, 41.91]]},
   "detail": {"profile": "hiking", "distanceMeters": 4810, "ascentMeters": 61.6, "durationSeconds": 3600, "coordinates": []}},
  {"id": "odd", "categoryId": "poi:coffee", "title": "?", "featureKind": "area", "geometry": {"kind": "point", "lng": 1, "lat": 2}}
]"""

@RunWith(RobolectricTestRunner::class)
class ExploreDataTest {
    private val setup = parseExplore(EXPLORE_SETUP)
    private val entries = parseExploreEntries(JSONArray(EXPLORE_ENTRIES))

    @Test
    fun readsTheCategoriesOfThePlugins() {
        assertEquals(listOf("Coffee", "Restaurants", "Parks", "Fuel", "Hiking"), setup.categories.map { it.label })
        assertEquals(3, setup.teaser)
        val coffee = setup.categories[0]
        assertFalse(coffee.routes)
        assertEquals(4, coffee.icon.size)
        assertEquals(mapOf("hiddenGems" to "popular"), coffee.defaults())
        val hiking = setup.categories[4]
        assertTrue(hiking.routes)
        assertEquals(mapOf("maxDistance" to 5000.0), hiking.defaults())
        // A kind of filter the app does not draw is left out.
        assertEquals(emptyList<ExploreFilter>(), setup.categories[3].filters)
        assertEquals(18f, setup.look.clusterRadius)
        assertEquals("#64748b", setup.look.fallbackColor)
    }

    @Test
    fun readsPlacesRoutesAndClusters() {
        assertEquals(listOf(ExploreKind.Place, ExploreKind.Place, ExploreKind.Cluster, ExploreKind.Route), entries.map { it.kind })
        val place = entries[0]
        assertEquals(LngLat(12.475, 41.898), place.at)
        assertEquals("pl-1", place.placeId)
        assertEquals(3, place.savedBy)
        assertTrue(place.shared)
        assertNull(entries[1].subtitle)
        assertEquals(12, entries[2].count)
        assertEquals(3, entries[3].line.size)
        assertNull(entries[3].at)
    }

    @Test
    fun factsAreTheWebs() {
        assertEquals(listOf("Saved by" to "3 travelers", "Type" to "Cafe", "Rating" to "4.5"), exploreFacts(entries[0]))
        assertEquals(emptyList<Pair<String, String>>(), exploreFacts(entries[1]))
        assertEquals(listOf("Distance" to "4.8 km", "Ascent" to "62 m"), exploreFacts(entries[3]))
        assertEquals(listOf("Saved by" to "1 traveler"), exploreFacts(entries[1].copy(detailed = true, savedBy = 1)))
    }

    @Test
    fun distancesReadAsOnTheWeb() {
        assertEquals("420 m", exploreDistance(420.4))
        assertEquals("1.5 km", exploreDistance(1530.0))
    }

    @Test
    fun laterPagesReplaceEarlierEntries() {
        val renamed = entries[0].copy(title = "New name")
        assertEquals(listOf("New name", "Tazza d'Oro", "Extra"), mergeExploreEntries(entries.take(2), listOf(renamed, entries[1].copy(id = "x", title = "Extra"))).map { it.title })
    }

    @Test
    fun viewsThatHardlyDifferShareAKey() {
        val view = ExploreView(LngLat(12.5, 41.9), 13.0, 12.4, 41.8, 12.6, 42.0)
        assertEquals(view.key(), view.copy(west = 12.40004, zoom = 13.001).key())
        assertFalse(view.key() == view.copy(west = 12.41).key())
        assertEquals(12.6, view.bounds().getDouble("east"), 0.0)
    }

    @Test
    fun drawsEachKindInItsOwnLayer() {
        val drawn = exploreGeoJson(entries, "place-2") { setup.categories.firstOrNull { category -> category.id == it }?.color ?: setup.look.fallbackColor }
        val places = JSONObject(drawn.places).getJSONArray("features")
        assertEquals(2, places.length())
        assertEquals("#92400e", places.getJSONObject(0).getJSONObject("properties").getString("color"))
        assertFalse(places.getJSONObject(0).getJSONObject("properties").getBoolean("selected"))
        assertTrue(places.getJSONObject(1).getJSONObject("properties").getBoolean("selected"))
        val route = JSONObject(drawn.routes).getJSONArray("features").getJSONObject(0)
        assertEquals("LineString", route.getJSONObject("geometry").getString("type"))
        assertEquals("#0f766e", route.getJSONObject("properties").getString("color"))
        assertEquals(12, JSONObject(drawn.clusters).getJSONArray("features").getJSONObject(0).getJSONObject("properties").getInt("count"))
    }

    @Test
    fun aSavedPlaceKeepsItsPlace() {
        val row = explorePinRow("map-1", entries[0])!!
        assertEquals("pl-1", row.getString("place_id"))
        assertEquals("Sant'Eustachio", row.getString("title"))
        assertEquals(41.898, row.getDouble("lat"), 0.0)
        // A cluster is not a place to save.
        assertNull(explorePinRow("map-1", entries[2]))
    }

    @Test
    fun aSavedRouteStartsAtItsFirstPoint() {
        val row = explorePinRow("map-1", entries[3])!!
        assertEquals(12.48, row.getDouble("lng"), 0.0)
        assertFalse(row.has("place_id"))
        val data = exploreRouteData(entries[3], "2026-03-02T10:00:00Z")
        assertEquals(1, data.getInt("schemaVersion"))
        assertEquals("hiking", data.getString("profile"))
        assertEquals(4810.0, data.getDouble("distanceMeters"), 0.0)
        assertEquals(3, data.getJSONArray("coordinates").length())
        assertEquals("2026-03-02T10:00:00Z", data.getString("savedAt"))
    }

    @Test
    fun routesAreAskedForWithinLimits() {
        assertEquals(5000.0, exploreMaxDistance(emptyMap()), 0.0)
        assertEquals(50_000.0, exploreMaxDistance(mapOf("maxDistance" to 90_000.0)), 0.0)
        assertEquals(1000.0, exploreMaxDistance(mapOf("maxDistance" to 10)), 0.0)
    }

    @Test
    fun oneCategoryIsOnAtATime() {
        val model = ExploreModel(setup)
        assertNull(model.layer())
        model.toggle("poi:coffee")
        model.entries = entries
        model.selected = entries[0]
        assertEquals("place-1", model.layer()?.selectedId)
        model.set(setup.categories[0], "hiddenGems", "gems")
        model.toggle("route:hiking")
        assertEquals("Hiking", model.category?.label)
        assertEquals(emptyList<ExploreEntry>(), model.entries)
        assertNull(model.selected)
        // A category keeps its filters while another one is on.
        assertEquals("gems", model.values(setup.categories[0])["hiddenGems"])
        model.toggle("route:hiking")
        assertNull(model.category)
    }
}

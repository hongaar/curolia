package com.curolia.app.ui.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as `apps/web/src/lib/pin-map-route-curve.test.ts` and `pin-sequence.test.ts`. */
class RouteCurveTest {
    private fun stops(vararg pairs: Pair<Double, Double>) = pairs.map { LngLat(it.first, it.second) }

    private fun pin(id: String, date: String?, lng: Double = 0.0, lat: Double = 0.0) = MapPin(id, id, id, lat, lng, date = date)

    @Test
    fun `passes exactly through every stop, in order`() {
        val route = stops(172.5 to -43.45, 171.0 to -42.75, 170.15 to -43.6, 172.5 to -43.45)
        val line = curveThroughStops(route)
        var from = 0
        for (stop in route) {
            val found = line.drop(from).indexOf(stop)
            assertTrue(found >= 0)
            from += found
        }
    }

    @Test
    fun `turns gently at a stop instead of making a corner`() {
        val line = curveThroughStops(stops(0.0 to 0.0, 10.0 to 10.0, 20.0 to 0.0))
        val corner = line.indexOfFirst { it.lng == 10.0 }
        val (a, b, c) = line.subList(corner - 1, corner + 2)
        val turn = atan2(b.lat - a.lat, b.lng - a.lng) - atan2(c.lat - b.lat, c.lng - b.lng)
        assertTrue(abs(turn) < 0.3)
    }

    @Test
    fun `goes around a stop in a round loop where the trip turns back`() {
        val lats = curveThroughStops(stops(0.0 to 1.0, 20.0 to 0.0, 0.0 to -1.0)).map { it.lat }
        assertTrue(lats.max() > 2)
        assertTrue(lats.min() < -2)
    }

    @Test
    fun `returns along the other side when a trip goes back the same way`() {
        val lats = curveThroughStops(stops(0.0 to 0.0, 20.0 to 0.0, 0.0 to 0.0)).map { it.lat }
        assertTrue(lats.max() > 1)
        assertEquals(-lats.max(), lats.min(), 1e-5)
    }

    @Test
    fun `shows no corners on a long leg, however far it is zoomed in`() {
        val line = curveThroughStops(stops(0.0 to 0.0, 0.1 to -0.3, 0.3 to -0.3, -6.0 to 16.0))
        val turns = line.drop(2).mapIndexed { i, c ->
            val a = line[i]
            val b = line[i + 1]
            val turn = atan2(c.lat - b.lat, c.lng - b.lng) - atan2(b.lat - a.lat, b.lng - a.lng)
            abs(atan2(sin(turn), cos(turn)))
        }
        assertTrue(turns.max() * 180 / PI < 8)
        assertTrue(line.size < 200)
    }

    @Test
    fun `bends the line between only two stops`() {
        val line = curveThroughStops(stops(0.0 to 0.0, 10.0 to 0.0))
        assertEquals(1.2, line[line.size / 2].lat, 0.05)
    }

    @Test
    fun `stays close to a short leg beside a long one`() {
        val line = curveThroughStops(stops(0.0 to 0.0, 40.0 to 0.0, 40.0 to 0.5, 0.0 to 1.0))
        assertTrue(line.maxOf { it.lng } < 42)
    }

    @Test
    fun `skips stops at the same place and needs two places`() {
        val line = curveThroughStops(stops(1.0 to 1.0, 1.0 to 1.0, 2.0 to 2.0))
        assertTrue(line.isNotEmpty())
        assertTrue(line.all { it.lng.isFinite() && it.lat.isFinite() })
        assertEquals(emptyList<LngLat>(), curveThroughStops(stops(1.0 to 1.0, 1.0 to 1.0)))
        assertEquals(emptyList<LngLat>(), curveThroughStops(emptyList()))
    }

    @Test
    fun `the trip is the pins with a day, oldest first, and the same day by id`() {
        val pins = listOf(pin("c", "2026-03-04"), pin("x", null), pin("b", "2026-03-02"), pin("a", "2026-03-04"))
        assertEquals(listOf("b", "a", "c"), travelOrder(pins).map { it.id })
        assertTrue(hasTrip(pins))
        assertFalse(hasTrip(listOf(pin("a", "2026-03-04"), pin("x", null))))
    }

    @Test
    fun `the route goes through the dated pins and is a line the map can draw`() {
        val route = pinRoute(listOf(pin("b", "2026-03-04", 10.0, 0.0), pin("x", null, 50.0, 50.0), pin("a", "2026-03-02", 0.0, 0.0)))
        assertEquals(LngLat(0.0, 0.0), route.first())
        assertEquals(LngLat(10.0, 0.0), route.last())
        assertTrue(route.none { it.lng > 11 })
        val geometry = JSONObject(routeGeoJson(route)).getJSONObject("geometry")
        assertEquals("LineString", geometry.getString("type"))
        assertEquals(route.size, geometry.getJSONArray("coordinates").length())
        assertEquals(emptyList<LngLat>(), pinRoute(listOf(pin("a", "2026-03-02"))))
    }
}

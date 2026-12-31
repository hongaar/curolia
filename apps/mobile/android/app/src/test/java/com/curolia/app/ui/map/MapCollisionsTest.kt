package com.curolia.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as `apps/web/src/lib/pin-map-collisions.test.ts`. */
class MapCollisionsTest {
    private fun pair(deltaLng: Double) = listOf(Spot("a", 4.9, 52.37), Spot("b", 4.9 + deltaLng, 52.37))

    private fun ids(groups: List<List<Spot>>) = groups.map { group -> group.map { it.id } }

    private val tuning = ZoomTuning(minZoomDelta = 0.05, maxSeparationZoom = 20.0)

    private fun target(spots: List<Spot>, tuning: ZoomTuning = this.tuning, edges: Edges = Edges(48.0, 48.0, 48.0, 48.0)) =
        groupZoomTarget(spots, width = 800.0, height = 600.0, currentZoom = 10.0, edges = edges, maxZoom = 20.0, tuning = tuning)

    @Test
    fun keepsFarMarkersApart() {
        assertEquals(listOf(listOf("lisbon"), listOf("rome")), ids(collisionGroups(listOf(Spot("rome", 12.5, 41.9), Spot("lisbon", -9.1, 38.7)), 3.0)))
    }

    @Test
    fun groupsMarkersOnTheSameSpot() {
        assertEquals(listOf(listOf("a", "b")), ids(collisionGroups(pair(0.0), 15.0)))
    }

    @Test
    fun carriesTouchingOver() {
        // At zoom 0 one degree of longitude is 512 / 360 dp, so 10 degrees is about 14 dp.
        val row = listOf(Spot("c", 20.0, 0.0), Spot("a", 0.0, 0.0), Spot("b", 10.0, 0.0), Spot("far", 60.0, 0.0))
        assertEquals(listOf(listOf("a", "b", "c"), listOf("far")), ids(collisionGroups(row, 0.0)))
        assertEquals(ids(collisionGroups(row, 0.0)), ids(collisionGroups(row.reversed(), 0.0)))
    }

    @Test
    fun leavesMarkersJustOutsideTheRadiusApart() {
        val degreesPerDp = 360.0 / 512.0
        val just = { dp: Double -> listOf(Spot("a", 0.0, 0.0), Spot("b", dp * degreesPerDp, 0.0)) }
        assertEquals(1, collisionGroups(just(18.0), 0.0).size)
        assertEquals(2, collisionGroups(just(18.01), 0.0).size)
    }

    @Test
    fun averagesTheCentroid() {
        assertEquals(LngLat(1.0, 2.0), centroid(listOf(Spot("a", 0.0, 1.0), Spot("b", 2.0, 3.0))))
    }

    @Test
    fun projectsAroundTheVisibleCenter() {
        val camera = Camera(4.9, 52.37, 10.0, 800.0, 600.0)
        assertEquals(Pair(400.0, 300.0), project(4.9, 52.37, camera))
        assertEquals(Pair(200.0, 300.0), project(4.9, 52.37, camera.copy(edges = Edges(right = 400.0))))
    }

    @Test
    fun doesNotZoomForPinsOnTheSameSpot() {
        assertNull(target(pair(0.0)))
        assertTrue(sameSpot(pair(0.0)))
    }

    @Test
    fun zoomsFarInOnThePairsCenter() {
        val spots = pair(0.00012)
        val found = target(spots)
        assertNotNull(found)
        assertEquals(centroid(spots).lng, found!!.centerLng, 1e-8)
        assertEquals(centroid(spots).lat, found.centerLat, 1e-8)
        assertTrue(found.zoom > 11)
        assertEquals(1.0, singletonFraction(spots, found.zoom), 0.0)
    }

    @Test
    fun zoomsWhenOnePinCanPeelOff() {
        val spots = listOf(Spot("a", 4.9, 52.37), Spot("b", 4.9, 52.37), Spot("c", 4.90012, 52.37))
        assertNotNull(target(spots))
    }

    @Test
    fun listsThePinsWhenPullingApartNeedsTooMuchZoom() {
        assertNull(target(pair(0.00012), tuning.copy(maxSeparationZoom = 11.0)))
    }

    @Test
    fun keepsThePinsClearOfTheEdges() {
        val spots = pair(0.00012)
        val edges = Edges(top = 48.0, right = 448.0, bottom = 48.0, left = 48.0)
        val found = target(spots, edges = edges)!!
        val camera = Camera(found.centerLng, found.centerLat, found.zoom, 800.0, 600.0, edges)
        assertTrue(allFit(spots, camera))
        for (spot in spots) {
            val x = project(spot.lng, spot.lat, camera).first
            assertTrue(x > 48 && x < 800 - 448)
        }
    }

    @Test
    fun handlesVeryLargeGroups() {
        val many = (0 until 80).map { Spot("p$it", 4.9 + (it / 8) * 0.004, 52.37 + (it % 8) * 0.004) }
        val found = target(many, edges = Edges())
        assertNotNull(found)
        assertTrue(found!!.zoom > 10)
    }

    @Test
    fun fitsEveryPinInsideTheEdges() {
        val spots = listOf(Spot("rome", 12.4964, 41.9028), Spot("lisbon", -9.1393, 38.7223), Spot("oslo", 10.75, 59.91))
        val edges = Edges(top = 76.0, right = 48.0, bottom = 76.0, left = 48.0)
        val found = fitCamera(spots, 411.0, 914.0, edges, maxZoom = 16.0)!!
        val camera = Camera(found.centerLng, found.centerLat, found.zoom, 411.0, 914.0, edges)
        assertTrue(allFit(spots, camera, margin = -0.001))
        assertTrue(!allFit(spots, camera.copy(zoom = found.zoom + 0.1)))
    }

    @Test
    fun fitsOnePinAtTheFurthestZoomAllowed() {
        assertEquals(ZoomTarget(12.5, 41.9, 10.0).zoom, fitCamera(listOf(Spot("a", 12.5, 41.9)), 400.0, 800.0, Edges(), 10.0)!!.zoom, 0.0)
        assertEquals(41.9, fitCamera(listOf(Spot("a", 12.5, 41.9)), 400.0, 800.0, Edges(), 10.0)!!.centerLat, 1e-6)
        assertNull(fitCamera(emptyList(), 400.0, 800.0, Edges(), 10.0))
    }

    @Test
    fun putsAPinAboveTheMiddleForASheet() {
        val center = centerShowing(12.5, 41.9, zoom = 6.0, above = 200.0)
        val camera = Camera(center.lng, center.lat, 6.0, 400.0, 800.0)
        val (x, y) = project(12.5, 41.9, camera)
        assertEquals(200.0, x, 1e-6)
        assertEquals(200.0, y, 1e-6)
    }
}

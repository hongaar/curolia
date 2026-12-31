package com.curolia.app.ui.map

import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How much work grouping costs on a large map. The counts do not depend on the machine, so a
 * change that makes grouping slower fails here. Do not raise a limit without the maintainer's
 * approval (see Performance in AGENTS.md).
 */
class MapSpeedTest {
    /** 750 pins, like the web's speed tests: most in a few cities, the rest spread over Europe. */
    private val pins: List<MapPin> = Random(7).let { random ->
        val cities = listOf(41.9 to 12.5, 38.72 to -9.14, 52.37 to 4.9, 48.86 to 2.35, 59.33 to 18.07)
        (0 until 750).map { index ->
            val (lat, lng) = if (index % 5 == 0) {
                random.nextDouble(36.0, 62.0) to random.nextDouble(-9.0, 25.0)
            } else {
                val (cityLat, cityLng) = cities[index % cities.size]
                cityLat + random.nextDouble(-0.08, 0.08) to cityLng + random.nextDouble(-0.12, 0.12)
            }
            MapPin("pin-$index", "pin-$index", "Pin $index", lat, lng)
        }
    }

    private fun checksAt(zoom: Double): Long {
        MapPerf.reset()
        markersAt(pins, zoom)
        return MapPerf.collisionChecks
    }

    @Test
    fun groupingALargeMapStaysCheap() {
        val counts = (2..16).associateWith { checksAt(it.toDouble()) }
        println("Pairs compared per zoom: $counts")
        val worst = counts.values.max()
        assertTrue("Grouping 750 pins compared $worst pairs at one zoom; the limit is $WORST_ZOOM_LIMIT", worst <= WORST_ZOOM_LIMIT)
        val total = counts.values.sum()
        assertTrue("Grouping 750 pins compared $total pairs over all zooms; the limit is $ALL_ZOOMS_LIMIT", total <= ALL_ZOOMS_LIMIT)
    }

    private companion object {
        const val WORST_ZOOM_LIMIT = 85_000L
        const val ALL_ZOOMS_LIMIT = 345_000L
    }
}

package com.curolia.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapSearchTest {
    private val pins = listOf(
        MapPin("1", "trattoria", "Trattoria da Enzo", 41.9, 12.5, listOf(PinTag("t1", "Food", "🍝", null))),
        MapPin("2", "view", "Gianicolo", 41.9, 12.5, description = "We walked up after the **trattoria**."),
        MapPin("3", "untitled", null, 41.9, 12.5),
    )

    @Test
    fun findsPinsByTitleTextAndTag() {
        assertEquals(listOf("1", "2"), searchPins(pins, "TRATT").map { it.id })
        assertEquals(listOf("1"), searchPins(pins, "food").map { it.id })
        assertEquals(listOf("2"), searchPins(pins, "walked gianicolo").map { it.id })
        assertEquals(emptyList<MapPin>(), searchPins(pins, "pizza"))
    }

    @Test
    fun waitsForTwoLetters() {
        assertEquals(emptyList<MapPin>(), searchPins(pins, " t "))
        assertEquals(emptyList<MapPin>(), searchPins(pins, ""))
    }

    @Test
    fun readsPlaces() {
        val places = parsePlaces(
            """{"features":[
              {"geometry":{"coordinates":[12.4964,41.9028]},
               "properties":{"name":"Rome","state":"Lazio","country":"Italy","extent":[12.23,42.14,12.86,41.65]}},
              {"geometry":{"coordinates":[12.47,41.88]},"properties":{"street":"Via della Scala","city":"Rome","country":"Italy"}},
              {"geometry":{"coordinates":[1.0,2.0]},"properties":{"country":"Nowhere"}},
              {"geometry":{"coordinates":[3.0,4.0]}},
              {"properties":{"name":"No place"}}
            ]}""",
        )
        assertEquals(listOf("Rome", "Via della Scala", "Nowhere", "Place"), places.map { it.name })
        assertEquals(listOf("Lazio, Italy", "Rome, Italy", null, null), places.map { it.detail })
        assertEquals(41.9028, places[0].lat, 0.0)
        assertEquals(12.4964, places[0].lng, 0.0)
        assertEquals(listOf(LngLat(12.23, 42.14), LngLat(12.86, 41.65)), places[0].corners)
    }

    @Test
    fun framesAnAreaByItsCornersAndAPointByItself() {
        val area = Place("Rome", null, 41.9, 12.5, listOf(LngLat(12.23, 42.14), LngLat(12.86, 41.65))).framing(1)
        assertEquals(listOf(12.23, 12.86), area.spots.map { it.lng })
        val point = Place("Bar", null, 41.9, 12.5).framing(2)
        assertEquals(listOf(Spot("place", 12.5, 41.9)), point.spots)
        assertEquals(2, point.serial)
        assertNull(parsePlaces("{}").firstOrNull())
    }
}

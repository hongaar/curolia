package com.curolia.app.ui.map

import com.curolia.app.ui.search.PinText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapSearchTest {
    private val pins = listOf(
        PinText("1", "trattoria", "Trattoria da Enzo", "Trattoria da Enzo", null, listOf(PinTag("t1", "Food", "🍝", null))),
        PinText("2", "view", "Gianicolo", "Gianicolo", "We walked up after the **trattoria**.", emptyList()),
        PinText("3", "untitled", "Untitled pin", null, null, emptyList()),
    )

    @Test
    fun findsPinsByTitleTextAndTag() {
        assertEquals(listOf("1", "2"), searchPins(pins, "TRATT").map { it.id })
        assertEquals(listOf("1"), searchPins(pins, "food").map { it.id })
        assertEquals(listOf("2"), searchPins(pins, "walked gianicolo").map { it.id })
        assertEquals(emptyList<PinText>(), searchPins(pins, "pizza"))
    }

    @Test
    fun aPickedPlaceWaitsForItsMapOnly() {
        val lake = Place("Lago di Como", "Italy", 46.0, 9.2)
        PickedPlace.leave("m", lake)
        assertNull(PickedPlace.of("other"))
        assertEquals(lake, PickedPlace.of("m"))
        PickedPlace.taken()
        assertNull(PickedPlace.of("m"))
    }

    @Test
    fun waitsForTwoLetters() {
        assertEquals(emptyList<PinText>(), searchPins(pins, " t "))
        assertEquals(emptyList<PinText>(), searchPins(pins, ""))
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

package com.curolia.app.data

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlaceNamesTest {
    private val cafe = JSONObject("""{"name":"Caffè Greco","street":"Via dei Condotti","city":"Rome","state":"Lazio","country":"Italy"}""")

    @Test
    fun readsPhotonsAnswer() {
        val answer = """{"features":[{"geometry":{"coordinates":[12.48,41.9]},"properties":{"name":"Caffè Greco","country":"Italy"}}]}"""
        assertEquals("Caffè Greco", placeProperties(answer)?.getString("name"))
        assertNull(placeProperties("""{"features":[]}"""))
        assertNull(placeProperties("""{"features":[{"properties":{"name":"Nowhere"}}]}"""))
        assertNull(placeProperties("not json"))
    }

    @Test
    fun theTitleFollowsTheZoom() {
        assertEquals("Italy", placeTitle(cafe, 4.0))
        assertEquals("Rome", placeTitle(cafe, 9.0))
        assertEquals("Caffè Greco", placeTitle(cafe, 15.0))
        assertEquals("Lazio", placeTitle(JSONObject("""{"state":"Lazio"}"""), 4.0))
        assertEquals("Via Appia", placeTitle(JSONObject("""{"street":"Via Appia","country":"Italy"}"""), 14.0))
        assertEquals("Place", placeTitle(JSONObject(), 14.0))
        assertEquals("Caffè Greco, Rome, Italy", placeLine(cafe))
    }

    @Test
    fun thePatternIsOneThePlaceCanFill() {
        assertEquals("street_city_country", defaultPlacePattern(cafe))
        assertEquals("city_country", defaultPlacePattern(JSONObject("""{"city":"Rome","country":"Italy"}""")))
        assertEquals("region_country", defaultPlacePattern(JSONObject("""{"state":"Lazio","country":"Italy"}""")))
        // A town named like its street cannot stand beside it.
        assertEquals("city_country", defaultPlacePattern(JSONObject("""{"name":"Rome","city":"Rome","country":"Italy"}""")))
        assertEquals("street_city_country", defaultPlacePattern(null))
    }

    @Test
    fun keepsThePlaceAsTheWebDoes() {
        val stored = storedPlace(cafe, 41.9, 12.48, Instant.parse("2026-03-04T10:00:00Z"))
        assertEquals("photon", stored.getString("source"))
        assertEquals("2026-03-04T10:00:00Z", stored.getString("fetchedAt"))
        assertEquals("Rome", stored.getJSONObject("properties").getString("city"))
    }
}

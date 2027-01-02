package com.curolia.app.ui.pin

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The cases of the Directions plugin's `navigation-url.test.ts` and `config.test.ts`. */
@RunWith(RobolectricTestRunner::class)
class PinDirectionsTest {
    private val lat = 48.8584
    private val lng = 2.2945

    @Test
    fun writesEachAppsAddress() {
        assertEquals("https://www.google.com/maps/dir/?api=1&destination=48.8584%2C2.2945", directionsUrl("google_maps", lat, lng))
        assertEquals("https://maps.apple.com/?daddr=48.8584%2C2.2945&dirflg=d", directionsUrl("apple_maps", lat, lng))
        assertEquals("https://www.waze.com/ul?ll=48.8584,2.2945&navigate=yes", directionsUrl("waze", lat, lng))
        assertEquals("https://citymapper.com/directions?endcoord=48.8584,2.2945", directionsUrl("citymapper", lat, lng))
        assertEquals("https://wego.here.com/directions/mix//:48.8584,2.2945", directionsUrl("here_wego", lat, lng))
    }

    @Test
    fun writesNumbersWithoutAnExponent() {
        assertEquals("https://www.waze.com/ul?ll=-0.00001,120&navigate=yes", directionsUrl("waze", -0.00001, 120.0))
    }

    @Test
    fun usesTheAppThePersonChose() {
        assertEquals("google_maps", directionsApp(null))
        assertEquals("google_maps", directionsApp(JSONObject("""{"directions":{"provider":"horse"}}""")))
        assertEquals("waze", directionsApp(JSONObject("""{"directions":{"provider":"waze"}}""")))
    }

    @Test
    fun isOnlyThereForPeopleWithThePluginOn() {
        val rows = """[
            {"plugin_type_id":"directions","enabled":true,"config":{"directions":{"provider":"apple_maps"}}},
            {"plugin_type_id":"poi","enabled":false,"config":{}}
        ]"""
        val on = pluginsThatAreOn(rows)
        assertEquals(setOf("directions"), on.keys)
        assertEquals(PinDirections("https://maps.apple.com/?daddr=48.8584%2C2.2945&dirflg=d", "Apple Maps"), pinDirections(on, lat, lng))
        assertNull(pinDirections(emptyMap(), lat, lng))
        assertNull(pinDirections(on, null, lng))
        assertNull(pinDirections(on, Double.NaN, lng))
    }
}

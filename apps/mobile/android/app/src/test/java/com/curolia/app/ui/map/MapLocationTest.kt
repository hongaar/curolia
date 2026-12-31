package com.curolia.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapLocationTest {
    @Test
    fun asksTheBestProviderThatIsOn() {
        assertEquals("fused", locationProvider(listOf("passive", "gps", "network", "fused"), sdk = 36))
        assertEquals("network", locationProvider(listOf("passive", "gps", "network", "fused"), sdk = 30))
        assertEquals("gps", locationProvider(listOf("passive", "gps"), sdk = 36))
        assertNull(locationProvider(listOf("passive"), sdk = 36))
    }
}

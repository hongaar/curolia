package com.curolia.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Test

class MapLocationTest {
    @Test
    fun asksEveryProviderThatIsOnBestFirst() {
        assertEquals(listOf("fused", "network", "gps"), locationProviders(listOf("passive", "gps", "network", "fused"), sdk = 36))
        assertEquals(listOf("network", "gps"), locationProviders(listOf("passive", "gps", "network", "fused"), sdk = 30))
        assertEquals(listOf("gps"), locationProviders(listOf("passive", "gps"), sdk = 36))
        assertEquals(emptyList<String>(), locationProviders(listOf("passive"), sdk = 36))
    }
}

package com.curolia.app.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cases of the web's `passkey-offer.test.ts`. */
class PasskeyOfferTest {
    private val day = 24L * 60 * 60 * 1000
    private var now = 0L
    private val kept = mutableMapOf<String, String>()
    private val offer = PasskeyOffer(
        object : OfferStorage {
            override fun read(key: String) = kept[key]
            override fun write(key: String, value: String) {
                kept[key] = value
            }
        },
    ) { now }

    @Test
    fun `asks again 30 days after the first Not now, and never after the second`() {
        assertTrue(offer.due("u"))
        offer.declined("u")
        now = 29 * day
        assertFalse(offer.due("u"))
        now = 30 * day
        assertTrue(offer.due("u"))
        offer.declined("u")
        now = 400 * day
        assertFalse(offer.due("u"))
    }

    @Test
    fun `keeps the answer of each account apart`() {
        offer.declined("u")
        assertTrue(offer.due("someone-else"))
    }
}

package com.curolia.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignedPhotosTest {
    @Test
    fun `a photo keeps its signed address for a day`() {
        SignedPhotos.forget()
        SignedPhotos.keep(mapOf("m/p/a.jpg" to "https://x/a.jpg?token=1"), now = 1_000)
        assertEquals("https://x/a.jpg?token=1", SignedPhotos.known("m/p/a.jpg", now = 2_000))
        assertNull(SignedPhotos.known("m/p/b.jpg", now = 2_000))
        assertNull(SignedPhotos.known("m/p/a.jpg", now = 1_000 + 25 * 60 * 60 * 1000L))
    }
}

package com.curolia.app.ui.pin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoZoomTest {
    @Test
    fun `a whole photo does not move`() {
        val zoom = PhotoZoom().changed(1f, 40f, -30f, 400f, 800f)
        assertEquals(PhotoZoom(), zoom)
        assertFalse(zoom.zoomedIn)
    }

    @Test
    fun `zooming stays between whole and the most`() {
        assertEquals(1f, PhotoZoom(2f).changed(0.1f, 0f, 0f, 400f, 800f).scale)
        assertEquals(MAX_PHOTO_ZOOM, PhotoZoom(2f).changed(100f, 0f, 0f, 400f, 800f).scale)
        assertTrue(PhotoZoom(2f).zoomedIn)
    }

    @Test
    fun `a zoomed photo moves until its edge meets the edge of the area`() {
        // At twice the size, half the area's width is hidden on each side.
        assertEquals(PhotoZoom(2f, 150f, -50f), PhotoZoom(2f).changed(1f, 150f, -50f, 400f, 800f))
        assertEquals(PhotoZoom(2f, 200f, -400f), PhotoZoom(2f).changed(1f, 900f, -900f, 400f, 800f))
    }

    @Test
    fun `zooming out pulls a moved photo back into the area`() {
        assertEquals(PhotoZoom(), PhotoZoom(2f, 200f, 400f).changed(0.5f, 0f, 0f, 400f, 800f))
    }
}

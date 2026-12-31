package com.curolia.app.ui.pin

/** How far two fingers can zoom into a photo. */
const val MAX_PHOTO_ZOOM = 5f

/** How far a double tap zooms in. */
const val DOUBLE_TAP_ZOOM = 2.5f

/**
 * How a photo in the viewer is zoomed: [scale] times its size, moved by [x] and [y] from the
 * middle. A whole photo has scale 1 and stays in the middle.
 */
data class PhotoZoom(val scale: Float = 1f, val x: Float = 0f, val y: Float = 0f) {
    val zoomedIn: Boolean get() = scale > 1f

    /**
     * The zoom after the fingers spread by [zoomBy] and moved by [panX] and [panY], for a photo
     * area of [width] by [height]. The photo never gets smaller than whole, and its edge never
     * comes further in than the edge of the area.
     */
    fun changed(zoomBy: Float, panX: Float, panY: Float, width: Float, height: Float): PhotoZoom {
        val next = (scale * zoomBy).coerceIn(1f, MAX_PHOTO_ZOOM)
        if (next == 1f) return PhotoZoom()
        val roomX = width * (next - 1f) / 2f
        val roomY = height * (next - 1f) / 2f
        return PhotoZoom(next, (x + panX).coerceIn(-roomX, roomX), (y + panY).coerceIn(-roomY, roomY))
    }
}

package com.curolia.app.ui.map

/**
 * Counts the map's expensive work, like `window.__curoliaPerf` on the web. The Android check
 * reads the counts from the device log and holds them against `apps/mobile/map-budgets.json`.
 * Counting is a few additions, so it stays on in every build.
 */
object MapPerf {
    /** Times the pins were grouped into markers again. Zooming does this many times. */
    var regroups = 0

    /** Times the map was handed a changed set of markers to draw. */
    var sourceUpdates = 0

    /** Marker pictures drawn. Each look is drawn once and reused. */
    var markerImages = 0

    /** Cover photos drawn onto a marker after they were loaded. */
    var photoImages = 0

    /** Pairs of pins compared while grouping. Grows fast when many pins sit close together. */
    var collisionChecks = 0L

    fun reset() {
        regroups = 0
        sourceUpdates = 0
        markerImages = 0
        photoImages = 0
        collisionChecks = 0
    }

    /** The line the Android check looks for in the device log. */
    fun line(): String =
        "Counters regroups=$regroups sourceUpdates=$sourceUpdates markerImages=$markerImages photoImages=$photoImages collisionChecks=$collisionChecks"
}

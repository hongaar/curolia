package com.curolia.app.ui.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tan

/*
 * Which markers sit on top of each other, and where a tap on such a group zooms to. The same
 * rules and numbers as `apps/web/src/lib/pin-map-collisions.ts`; change both together.
 * Lengths are in dp, which is what the web app calls a pixel.
 */

/** Half of a marker's face. Markers whose centers are within this distance are drawn as one. */
const val MARKER_COLLISION_RADIUS = 18.0

/** The side of the whole world at zoom 0. */
private const val WORLD_SIZE = 512.0

/** The furthest a tap on a group zooms in (`CAMERA_MAX_ZOOM` on the web). */
const val GROUP_MAX_ZOOM = 16.0

/** Above this many pins the careful search for a zoom level is too slow. */
private const val LARGE_GROUP = 64

data class LngLat(val lng: Double, val lat: Double)

/** A place with a name to tell it apart, in the math below. */
data class Spot(val id: String, val lng: Double, val lat: Double)

/** Space at the edges of the map that a group must stay clear of. */
data class Edges(val top: Double = 0.0, val right: Double = 0.0, val bottom: Double = 0.0, val left: Double = 0.0)

data class Camera(
    val centerLng: Double,
    val centerLat: Double,
    val zoom: Double,
    val width: Double,
    val height: Double,
    val edges: Edges = Edges(),
)

/** Where a tap on a group moves the camera to. */
data class ZoomTarget(val centerLng: Double, val centerLat: Double, val zoom: Double)

data class ZoomTuning(
    val targetSingletonFraction: Double = 0.67,
    val minZoomDelta: Double = 0.25,
    val zoomPrecision: Double = 0.05,
    val minSingletonFractionGain: Double = 0.15,
    val maxSeparationZoom: Double = GROUP_MAX_ZOOM,
)

private fun mercatorY(lat: Double): Double {
    val rad = lat.coerceIn(-85.051129, 85.051129) * PI / 180
    return 0.5 - ln(tan(PI / 4 + rad / 2)) / (2 * PI)
}

private fun worldX(lng: Double, zoom: Double) = (lng + 180) / 360 * WORLD_SIZE * 2.0.pow(zoom)

private fun worldY(lat: Double, zoom: Double) = mercatorY(lat) * WORLD_SIZE * 2.0.pow(zoom)

/** Where a place is on screen, with north up. */
fun project(lng: Double, lat: Double, camera: Camera): Pair<Double, Double> {
    val originX = camera.edges.left + (camera.width - camera.edges.left - camera.edges.right) / 2
    val originY = camera.edges.top + (camera.height - camera.edges.top - camera.edges.bottom) / 2
    return Pair(
        originX + worldX(lng, camera.zoom) - worldX(camera.centerLng, camera.zoom),
        originY + worldY(lat, camera.zoom) - worldY(camera.centerLat, camera.zoom),
    )
}

/**
 * The groups of spots whose markers touch at [zoom], each sorted by id, in a stable order.
 * Touching carries over: if a touches b and b touches c, all three are one group.
 */
fun collisionGroups(spots: List<Spot>, zoom: Double, radius: Double = MARKER_COLLISION_RADIUS): List<List<Spot>> {
    class Placed(val spot: Spot, val x: Double, val y: Double)

    val byX = spots.map { Placed(it, worldX(it.lng, zoom), worldY(it.lat, zoom)) }.sortedBy { it.x }
    val parent = IntArray(byX.size) { it }
    fun root(start: Int): Int {
        var at = start
        while (parent[at] != at) {
            parent[at] = parent[parent[at]]
            at = parent[at]
        }
        return at
    }
    // Sweep left to right, so each spot is compared only with close neighbours.
    for (i in byX.indices) {
        for (j in i + 1 until byX.size) {
            val dx = byX[j].x - byX[i].x
            if (dx > radius) break
            MapPerf.collisionChecks++
            val dy = byX[i].y - byX[j].y
            if (dx * dx + dy * dy <= radius * radius) parent[root(j)] = root(i)
        }
    }
    return byX.indices
        .groupBy({ root(it) }, { byX[it].spot })
        .values
        .map { group -> group.sortedBy { it.id } }
        .sortedBy { it.first().id }
}

fun centroid(spots: List<Spot>): LngLat =
    if (spots.isEmpty()) LngLat(0.0, 0.0) else LngLat(spots.sumOf { it.lng } / spots.size, spots.sumOf { it.lat } / spots.size)

private fun largestGroup(spots: List<Spot>, zoom: Double): Int =
    if (spots.size <= 1) spots.size else collisionGroups(spots, zoom).maxOf { it.size }

/** The share of spots whose marker touches no other. */
fun singletonFraction(spots: List<Spot>, zoom: Double): Double =
    if (spots.size <= 1) 1.0 else collisionGroups(spots, zoom).count { it.size == 1 }.toDouble() / spots.size

fun allFit(spots: List<Spot>, camera: Camera, margin: Double = 0.0): Boolean {
    val minX = camera.edges.left + margin
    val maxX = camera.width - camera.edges.right - margin
    val minY = camera.edges.top + margin
    val maxY = camera.height - camera.edges.bottom - margin
    if (maxX <= minX || maxY <= minY) return false
    return spots.all { spot ->
        val (x, y) = project(spot.lng, spot.lat, camera)
        x in minX..maxX && y in minY..maxY
    }
}

/** The highest zoom from a little above [currentZoom] where [wanted] holds and every spot is in view. */
private fun highestZoomWhere(
    spots: List<Spot>,
    base: Camera,
    currentZoom: Double,
    maxZoom: Double,
    tuning: ZoomTuning,
    wanted: (zoom: Double) -> Boolean,
): Double? {
    val step = tuning.zoomPrecision
    val minZoom = currentZoom + tuning.minZoomDelta
    if (minZoom > maxZoom) return null
    fun passes(zoom: Double) = wanted(zoom) && allFit(spots, base.copy(zoom = zoom))

    var lo = minZoom
    var hi = maxZoom
    var best: Double? = null
    while (hi - lo > step) {
        val mid = (lo + hi) / 2
        if (passes(mid)) {
            best = mid
            lo = mid
        } else {
            hi = mid
        }
    }
    if (best == null) {
        var zoom = minZoom
        while (zoom <= maxZoom + step / 2) {
            if (passes(zoom)) {
                best = zoom
                break
            }
            zoom += step
        }
    }
    while (best != null && best < maxZoom && passes(best + step)) best += step
    return best?.takeIf { it > currentZoom + step / 2 }
}

/** For very large groups: the lowest zoom that pulls every marker apart, else the closest view of them all. */
private fun largeGroupZoomTarget(
    spots: List<Spot>,
    base: Camera,
    currentZoom: Double,
    maxZoom: Double,
    tuning: ZoomTuning,
): ZoomTarget? {
    val step = max(tuning.zoomPrecision, 0.25)
    val target = { zoom: Double -> ZoomTarget(base.centerLng, base.centerLat, zoom) }
    fun apart(zoom: Double) = largestGroup(spots, zoom) == 1 && allFit(spots, base.copy(zoom = zoom))

    var zoom = currentZoom + step
    while (zoom <= maxZoom + step / 2) {
        if (apart(zoom)) {
            var lo = currentZoom
            var hi = zoom
            while (hi - lo > step) {
                val mid = (lo + hi) / 2
                if (apart(mid)) hi = mid else lo = mid
            }
            return target(hi)
        }
        zoom += step
    }

    var lo = 0.0
    var hi = maxZoom
    var fit = 0.0
    while (hi - lo > step) {
        val mid = (lo + hi) / 2
        if (allFit(spots, base.copy(zoom = mid))) {
            fit = mid
            lo = mid
        } else {
            hi = mid
        }
    }
    while (fit < maxZoom && allFit(spots, base.copy(zoom = fit + step))) fit += step
    fit = min(fit, maxZoom)
    if (fit <= currentZoom + tuning.minZoomDelta) return null
    if (largestGroup(spots, fit) >= largestGroup(spots, currentZoom)) return null
    return target(fit)
}

/**
 * Where a tap on a group of markers zooms to: centered on the group, as far in as still pulls
 * most of it apart with every pin in view. Null when zooming does not help, such as pins on the
 * very same spot; the caller then lists the pins instead.
 */
fun groupZoomTarget(
    spots: List<Spot>,
    width: Double,
    height: Double,
    currentZoom: Double,
    edges: Edges = Edges(),
    maxZoom: Double = GROUP_MAX_ZOOM,
    tuning: ZoomTuning = ZoomTuning(),
): ZoomTarget? {
    if (spots.size <= 1 || width <= 0 || height <= 0) return null
    if (largestGroup(spots, currentZoom) == 1) return null
    val cap = min(maxZoom, tuning.maxSeparationZoom)
    val center = centroid(spots)
    val base = Camera(center.lng, center.lat, currentZoom, width, height, edges)
    if (spots.size > LARGE_GROUP) return largeGroupZoomTarget(spots, base, currentZoom, cap, tuning)

    val fractionNow = singletonFraction(spots, currentZoom)
    val largestNow = largestGroup(spots, currentZoom)
    val wishes = listOf<(Double) -> Boolean>(
        { zoom -> singletonFraction(spots, zoom) >= tuning.targetSingletonFraction },
        { zoom -> singletonFraction(spots, zoom) >= fractionNow + tuning.minSingletonFractionGain },
        { zoom -> largestGroup(spots, zoom) < largestNow },
    )
    for (wish in wishes) {
        val zoom = highestZoomWhere(spots, base, currentZoom, cap, tuning, wish)
        if (zoom != null) return ZoomTarget(center.lng, center.lat, zoom)
    }
    return null
}

/** Whether every spot is on the very same place, so that no zoom can pull them apart. */
fun sameSpot(spots: List<Spot>): Boolean =
    spots.all { abs(it.lng - spots[0].lng) == 0.0 && abs(it.lat - spots[0].lat) == 0.0 }

/**
 * The camera that shows every spot inside the [edges], as far in as [maxZoom]. Worked out here
 * and not by MapLibre, which cannot fit bounds before its first frame is drawn.
 */
fun fitCamera(spots: List<Spot>, width: Double, height: Double, edges: Edges, maxZoom: Double): ZoomTarget? {
    if (spots.isEmpty()) return null
    val freeWidth = width - edges.left - edges.right
    val freeHeight = height - edges.top - edges.bottom
    if (freeWidth <= 0 || freeHeight <= 0) return null
    val xs = spots.map { worldX(it.lng, 0.0) }
    val ys = spots.map { worldY(it.lat, 0.0) }
    val spanX = xs.max() - xs.min()
    val spanY = ys.max() - ys.min()
    val zoom = min(
        if (spanX > 0) log2(freeWidth / spanX) else maxZoom,
        if (spanY > 0) log2(freeHeight / spanY) else maxZoom,
    ).coerceIn(0.0, maxZoom)
    val middleY = (ys.max() + ys.min()) / 2 / WORLD_SIZE
    val centerLat = (2 * atan(exp((0.5 - middleY) * 2 * PI)) - PI / 2) * 180 / PI
    val centerLng = (xs.max() + xs.min()) / 2 / WORLD_SIZE * 360 - 180
    return ZoomTarget(centerLng, centerLat, zoom)
}

/**
 * The center that puts a place [above] dp over the middle of the screen at [zoom], for a pin
 * that must stay in view over a sheet.
 */
fun centerShowing(lng: Double, lat: Double, zoom: Double, above: Double): LngLat {
    val middleY = (worldY(lat, zoom) + above) / (WORLD_SIZE * 2.0.pow(zoom))
    return LngLat(lng, (2 * atan(exp((0.5 - middleY) * 2 * PI)) - PI / 2) * 180 / PI)
}

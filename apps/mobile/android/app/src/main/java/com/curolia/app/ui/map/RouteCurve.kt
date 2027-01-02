package com.curolia.app.ui.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * The line of the route between a map's pins: the same rules, numbers and test cases as
 * `apps/web/src/lib/pin-map-route-curve.ts` and `buildPinRoute`, so change both together.
 */

/** The most the line may turn between two of its points, in degrees. */
private const val MAX_BEND = 4.0

/** Ends the halving of a leg at a point where the line has no direction. */
private const val MAX_HALVINGS = 8

/** How far the line between only two pins bends, as a share of its length. */
private const val SINGLE_LEG_BEND = 0.12

/** How wide the line turns where a trip goes straight back, next to 1 for going straight on. */
private const val SHARP_TURN = 0.8

/** Below this, the two legs at a stop run over each other. */
private const val STRAIGHT_BACK = 1e-6

private const val TO_RAD = PI / 180

private data class Flat(val x: Double, val y: Double)

/** Curves are drawn in the map's own (Mercator) plane, so they look even on screen. */
private fun project(spot: LngLat) = Flat(spot.lng, ln(tan(PI / 4 + spot.lat * TO_RAD / 2)) / TO_RAD)

private fun unproject(point: Flat) = LngLat(point.x, (2 * atan(exp(point.y * TO_RAD)) - PI / 2) / TO_RAD)

private fun distance(a: Flat, b: Flat) = hypot(b.x - a.x, b.y - a.y)

private fun middle(a: Flat, b: Flat) = Flat((a.x + b.x) / 2, (a.y + b.y) / 2)

private class Handles(val arrive: Flat, val leave: Flat)

/**
 * The Bézier handles on both sides of a stop. They point halfway between the two legs, and stay
 * long however sharp the turn is, so the line goes around a stop where the trip turns back in a
 * round loop. Beside a shorter leg a handle is shorter, so the line stays close to both.
 */
private fun handles(before: Flat, stop: Flat, after: Flat): Handles {
    val legIn = distance(before, stop)
    val legOut = distance(stop, after)
    val inX = (stop.x - before.x) / legIn
    val inY = (stop.y - before.y) / legIn
    var x = inX + (after.x - stop.x) / legOut
    var y = inY + (after.y - stop.y) / legOut
    var size = hypot(x, y)
    val roundness = SHARP_TURN + (1 - SHARP_TURN) * size / 2
    if (size < STRAIGHT_BACK) {
        // There is no halfway direction, so always turn to the same side.
        x = inY
        y = -inX
        size = 1.0
    }
    val a = sqrt(legIn)
    val b = sqrt(legOut)
    val scale = 2 * roundness / (3 * (a + b) * size)
    val back = -legIn * b * scale
    val ahead = legOut * a * scale
    return Handles(arrive = Flat(stop.x + x * back, stop.y + y * back), leave = Flat(stop.x + x * ahead, stop.y + y * ahead))
}

private fun turn(a: Flat, b: Flat, c: Flat): Double {
    val inX = b.x - a.x
    val inY = b.y - a.y
    val outX = c.x - b.x
    val outY = c.y - b.y
    return abs(atan2(inX * outY - inY * outX, inX * outX + inY * outY) / TO_RAD)
}

/** Adds the points between the two ends of a Bézier curve: many where it turns, few where it is nearly straight. */
private fun addCurve(line: MutableList<LngLat>, start: Flat, leave: Flat, arrive: Flat, end: Flat, halvings: Int) {
    val bend = turn(start, leave, arrive) + turn(leave, arrive, end)
    // As in JavaScript, a bend that is not a number (a handle on its stop) is halved further.
    if (halvings == 0 || bend <= MAX_BEND) return
    val a = middle(start, leave)
    val b = middle(leave, arrive)
    val c = middle(arrive, end)
    val ab = middle(a, b)
    val bc = middle(b, c)
    val half = middle(ab, bc)
    addCurve(line, start, a, ab, half, halvings - 1)
    line += unproject(half)
    addCurve(line, half, bc, c, end, halvings - 1)
}

/** One smooth line that passes through every stop, in the order given; empty without two places. */
fun curveThroughStops(stops: List<LngLat>): List<LngLat> {
    val route = stops.filterIndexed { i, stop -> i == 0 || stop != stops[i - 1] }
    if (route.size < 2) return emptyList()

    val points = route.map(::project)
    val line = mutableListOf(route[0])
    val turns = points.indices.map { i ->
        val before = points.getOrNull(i - 1)
        val after = points.getOrNull(i + 1)
        if (before != null && after != null) handles(before, points[i], after) else null
    }
    for (i in 0 until points.size - 1) {
        val start = points[i]
        val end = points[i + 1]
        var leave = turns[i]?.leave
        var arrive = turns[i + 1]?.arrive
        if (leave == null && arrive == null) {
            val bend = SINGLE_LEG_BEND * 4 / 3
            val sideX = -(end.y - start.y) * bend
            val sideY = (end.x - start.x) * bend
            leave = Flat(start.x * 2 / 3 + end.x / 3 + sideX, start.y * 2 / 3 + end.y / 3 + sideY)
            arrive = Flat(start.x / 3 + end.x * 2 / 3 + sideX, start.y / 3 + end.y * 2 / 3 + sideY)
        }
        if (leave == null) leave = middle(start, arrive!!)
        if (arrive == null) arrive = middle(end, leave)
        addCurve(line, start, leave, arrive, end, MAX_HALVINGS)
        line += route[i + 1]
    }
    return line
}

/** The pins that have a day, from the first day to the last (`orderedPinTravelSequence` on the web). */
fun travelOrder(pins: List<MapPin>): List<MapPin> =
    pins.filter { it.date != null }.sortedWith(compareBy<MapPin> { it.date }.thenBy { it.id })

/** The line through the dated pins, in order of days; empty without two places (`buildPinRoute` on the web). */
fun pinRoute(pins: List<MapPin>): List<LngLat> = curveThroughStops(travelOrder(pins).map { LngLat(it.lng, it.lat) })

/** Whether a map has a trip to draw: two pins with a day (`hasPinTravelSequence` on the web). */
fun hasTrip(pins: List<MapPin>): Boolean = pins.count { it.date != null } >= 2

/** The route as the GeoJSON line the map draws. */
fun routeGeoJson(route: List<LngLat>): String {
    val text = StringBuilder("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""")
    route.forEachIndexed { i, spot ->
        if (i > 0) text.append(',')
        text.append('[').append(spot.lng).append(',').append(spot.lat).append(']')
    }
    return text.append("]}}").toString()
}

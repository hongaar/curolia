package com.curolia.app.ui.map

import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.HillshadeLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.geojson.Point
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.RasterDemSource
import org.maplibre.android.style.sources.TileSet

private const val PINS = "curolia-pins"
private const val OWN = "curolia-own-position"
private const val ROUTE = "curolia-pin-route"
private const val TERRAIN = "curolia-hillshade"
private const val TAG = "CuroliaMap"

/** How far the zoom must change before the markers are grouped again. */
private const val REGROUP_ZOOM_STEP = 0.02

/** The space the controls take at the top and bottom of the map, in dp. */
private const val CONTROLS = 76.0

/** A tapped group keeps this share of the free map around it, as on the web. */
private const val GROUP_MARGIN = 0.25

/** What the map currently draws, kept outside Compose because the map's listeners read it. */
private class Drawn {
    var pins: List<MapPin> = emptyList()
    var markers: List<Marker> = emptyList()
    var zoom = Double.NaN
    var selectedId: String? = null

    /** Where the map was when a pin was chosen, and whether the person has moved it since. */
    var before: CameraPosition? = null
    var movedByHand = false
    var framedMap: String? = null
    /** The map's source that holds [markers], to notice when a new style needs them again. */
    var source: GeoJsonSource? = null
    val images = HashSet<String>()
    /** The markers that show a photo, by the name of their picture, which the map asks for when it draws one. */
    val photoLooks = HashMap<String, MarkerLook>()
}

/** A MapLibre view that follows the screen's life: it stops with the screen and is torn down with it. */
@Composable
fun rememberMapLibreView(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(Bundle()) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}

/**
 * The MapLibre map with a map's pins on it. Pins whose markers would overlap are drawn as one
 * marker with a number. A tap on a pin calls [onPin]; a tap on a group zooms in until it comes
 * apart, or calls [onGroup] when zooming cannot pull it apart.
 */
@Composable
fun PinMapView(
    style: MapStyle,
    pins: List<MapPin>,
    colors: MarkerColors,
    onPin: (MapPin) -> Unit,
    onGroup: (List<MapPin>) -> Unit,
    modifier: Modifier = Modifier,
    /** Hears a tap on the map beside the markers. */
    onMap: () -> Unit = {},
    /** Hears a long press beside the markers, and the place moves to the middle; null when it does nothing. */
    onLongPress: ((place: LngLat, zoom: Double) -> Unit)? = null,
    /** Hears a long press on a single pin's marker; null when it does nothing. A group has no menu, as on the web. */
    onMarkerLongPress: ((MapPin) -> Unit)? = null,
    /** The pin whose sheet is open: its marker gets a ring and moves into view above the sheet. */
    selected: MapPin? = null,
    /** Counts the taps on "Fit pins"; each one brings every pin back into view. */
    fits: Int = 0,
    /** Which map the pins belong to. The camera moves to the pins once for each map. */
    mapId: String = "",
    /** Somewhere else to go, such as a place picked in the search. */
    framing: Framing? = null,
    /** Where the phone is, drawn as a dot once the person asked for it. */
    own: LngLat? = null,
    /** Hears where the middle of the map is and how far in, each time the map comes to rest. */
    onRest: (center: LngLat, zoom: Double) -> Unit = { _, _ -> },
    /** How much of the map's lower part the chosen pin's sheet hides; the pin goes to the middle of the rest. */
    covered: Dp = 0.dp,
    /** Loads the pins' cover photos for their markers; without it every marker is plain. */
    photos: MarkerPhotos? = null,
    /** The line through the dated pins, on a map that shows its route; empty draws none. */
    route: List<LngLat> = emptyList(),
    routeLook: RouteLook? = null,
    /** Whether the map's tiles are dark, which asks for the route's brighter color. */
    darkMap: Boolean = false,
    /** The hills to shade, on a street map with terrain turned on. */
    terrain: Terrain? = null,
    /** The Explore results to draw, while a category is on. */
    explore: ExploreLayer? = null,
    /** Hears a tap on a place or route among the results; a cluster is zoomed in on. */
    onExploreEntry: (ExploreEntry) -> Unit = {},
    /** Hears which part of the world shows, each time the map comes to rest; null when nobody asks. */
    onView: ((ExploreView) -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = context.resources.displayMetrics.density
    val onPinNow by rememberUpdatedState(onPin)
    val onGroupNow by rememberUpdatedState(onGroup)
    val onMapNow by rememberUpdatedState(onMap)
    val onRestNow by rememberUpdatedState(onRest)
    val onLongPressNow by rememberUpdatedState(onLongPress)
    val onMarkerLongPressNow by rememberUpdatedState(onMarkerLongPress)
    val coveredNow by rememberUpdatedState(covered)
    val colorsNow by rememberUpdatedState(colors)
    val photosNow by rememberUpdatedState(photos)
    val exploreNow by rememberUpdatedState(explore)
    val onExploreEntryNow by rememberUpdatedState(onExploreEntry)
    val onViewNow by rememberUpdatedState(onView)
    val scope = rememberCoroutineScope()
    val drawn = remember { Drawn() }
    val mapView = rememberMapLibreView()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    /** Groups the pins for the current zoom and hands the map what changed. */
    fun regroup(ready: MapLibreMap, target: Style, force: Boolean = false) {
        val zoom = ready.cameraPosition.zoom
        if (!force && abs(zoom - drawn.zoom) < REGROUP_ZOOM_STEP) return
        drawn.zoom = zoom
        MapPerf.regroups++
        val markers = markersAt(drawn.pins, zoom, drawn.selectedId)
        // A forced regroup still skips the map when nothing it draws has changed.
        val source = target.getSourceAs<GeoJsonSource>(PINS)
        val sameSource = source === drawn.source
        if (markers == drawn.markers && sameSource) return
        drawn.markers = markers
        drawn.source = source
        // A new style's source starts empty, so a style that is ready before the pins needs nothing yet.
        if (markers.isEmpty() && !sameSource) return
        for (look in markers.map { it.look }.distinct()) {
            // A photo marker is drawn when the map first shows it, so a big map loads only the photos in view.
            if (look.photo != null) {
                drawn.photoLooks[look.key] = look
            } else if (drawn.images.add(look.key)) {
                MapPerf.markerImages++
                target.addImage(look.key, markerBitmap(look, colorsNow, density))
            }
        }
        source?.setGeoJson(markersGeoJson(markers))
        MapPerf.sourceUpdates++
        // With what was drawn, so that a count that rises can be traced to its cause in the log.
        Log.i(TAG, "${MapPerf.line()} (${markers.size} markers at zoom $zoom)")
    }

    /** The marker under a finger on [point]. */
    fun markerAt(ready: MapLibreMap, point: LatLng): Marker? {
        val at = ready.projection.toScreenLocation(point)
        val reach = MARKER_COLLISION_RADIUS.toFloat() * density
        val touched = ready.queryRenderedFeatures(RectF(at.x - reach, at.y - reach, at.x + reach, at.y + reach), PINS)
        val key = touched.firstOrNull()?.getStringProperty("key")
        return drawn.markers.firstOrNull { it.key == key }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { ready ->
            ready.uiSettings.isRotateGesturesEnabled = false
            // The screen shows where the map comes from with its own button (`CreditsButton`).
            ready.uiSettings.isLogoEnabled = false
            ready.uiSettings.isAttributionEnabled = false
            ready.uiSettings.isTiltGesturesEnabled = false
            ready.addOnCameraMoveListener { ready.style?.let { regroup(ready, it) } }
            ready.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) drawn.movedByHand = true
            }
            // So that the counts in the log include the grouping done while the camera moved.
            ready.addOnCameraIdleListener {
                Log.i(TAG, MapPerf.line())
                val at = ready.cameraPosition
                at.target?.let { onRestNow(LngLat(it.longitude, it.latitude), at.zoom) }
                onViewNow?.let { hear -> viewOf(ready)?.let(hear) }
            }
            mapView.addOnStyleImageMissingListener { name ->
                val look = drawn.photoLooks[name] ?: return@addOnStyleImageMissingListener
                val style = ready.style ?: return@addOnStyleImageMissingListener
                val pinId = photoKeyPin(look.photo!!)
                val have = photosNow?.cached(pinId)
                MapPerf.markerImages++
                style.addImage(name, markerBitmap(look, colorsNow, density, have))
                if (have == null) {
                    scope.launch {
                        val loaded = photosNow?.load(pinId) ?: return@launch
                        val now = ready.style ?: return@launch
                        if (now.getImage(name) == null) return@launch
                        MapPerf.photoImages++
                        now.addImage(name, markerBitmap(look, colorsNow, density, loaded))
                        Log.i(TAG, "Photo marker drawn. ${MapPerf.line()}")
                    }
                }
            }
            // The map may drop a photo marker's picture once it is out of view; it asks again later.
            mapView.addOnCanRemoveUnusedStyleImageListener { name -> name in drawn.photoLooks }
            ready.addOnMapLongClickListener { point ->
                val marker = markerAt(ready, point)
                if (marker != null) {
                    val menu = onMarkerLongPressNow ?: return@addOnMapLongClickListener false
                    if (marker.pins.size != 1) return@addOnMapLongClickListener false
                    mapView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    menu(marker.pins[0])
                    return@addOnMapLongClickListener true
                }
                val hear = onLongPressNow ?: return@addOnMapLongClickListener false
                mapView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                // So that the sheet of an open pin, which closes, does not take the map back.
                drawn.movedByHand = true
                ready.animateCamera(CameraUpdateFactory.newLatLng(point), 300)
                hear(LngLat(point.longitude, point.latitude), ready.cameraPosition.zoom)
                true
            }
            ready.addOnMapClickListener { point ->
                val marker = markerAt(ready, point)
                if (marker == null) {
                    val entry = exploreEntryAt(ready, ready.projection.toScreenLocation(point), exploreNow, density) ?: run {
                        onMapNow()
                        return@addOnMapClickListener false
                    }
                    if (entry.kind == ExploreKind.Cluster) {
                        // Closer in, the places of a cluster come apart.
                        ready.animateCamera(CameraUpdateFactory.newLatLngZoom(point, ready.cameraPosition.zoom + EXPLORE_CLUSTER_ZOOM), 400)
                    } else {
                        onExploreEntryNow(entry)
                    }
                    return@addOnMapClickListener true
                }
                if (marker.pins.size == 1) {
                    onPinNow(marker.pins[0])
                } else {
                    val zoomTo = groupZoomTarget(
                        marker.pins.map { it.spot },
                        width = mapView.width / density.toDouble(),
                        height = mapView.height / density.toDouble(),
                        currentZoom = ready.cameraPosition.zoom,
                        edges = groupEdges(mapView.width / density.toDouble(), mapView.height / density.toDouble()),
                    )
                    if (zoomTo == null) {
                        onGroupNow(marker.pins)
                    } else {
                        ready.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(LatLng(zoomTo.centerLat, zoomTo.centerLng), zoomTo.zoom),
                            400,
                        )
                    }
                }
                true
            }
            map = ready
        }
    }

    LaunchedEffect(map, style) {
        val ready = map ?: return@LaunchedEffect
        loadedStyle = null
        val builder = when (style) {
            is MapStyle.Address -> Style.Builder().fromUri(style.url)
            is MapStyle.Json -> Style.Builder().fromJson(style.json)
        }
        val asked = SystemClock.elapsedRealtime()
        ready.setStyle(builder) {
            Log.i(TAG, "Style ready in ${SystemClock.elapsedRealtime() - asked} ms")
            loadedStyle = it
        }
    }

    LaunchedEffect(loadedStyle, pins) {
        val ready = map ?: return@LaunchedEffect
        val target = loadedStyle ?: return@LaunchedEffect
        if (target.getSourceAs<GeoJsonSource>(PINS) == null) {
            drawn.images.clear()
            drawn.photoLooks.clear()
            target.addSource(GeoJsonSource(PINS))
            target.addLayer(
                SymbolLayer(PINS, PINS).withProperties(
                    PropertyFactory.iconImage(Expression.get("image")),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                ),
            )
        }
        drawn.pins = pins
        // Once for each map, and not again when a tag filter changes which pins show.
        if (drawn.framedMap != mapId && pins.isNotEmpty()) {
            drawn.framedMap = mapId
            // Fitting pins needs the view's size, which it does not have before its first layout.
            // A map that opens for a place, such as one picked in the blog's search, goes there instead.
            if (framing == null) mapView.whenSized {
                frame(ready, mapView, pins.map { it.spot }, if (pins.size == 1) SINGLE_PIN_ZOOM else GROUP_MAX_ZOOM)
            }
        }
        regroup(ready, target, force = true)
        Log.i(TAG, "Drawing ${pins.size} pins as ${drawn.markers.size} markers at zoom ${ready.cameraPosition.zoom}")
    }

    // After the pins, whose layer the line lies under. One dashed line, as on the web: drawing
    // each dot as a picture made a map with 750 pins slow there.
    LaunchedEffect(loadedStyle, route, routeLook, darkMap) {
        val target = loadedStyle ?: return@LaunchedEffect
        val source = target.getSourceAs<GeoJsonSource>(ROUTE)
        if (route.isEmpty() || routeLook == null) {
            if (source != null) {
                target.removeLayer(ROUTE)
                target.removeSource(ROUTE)
                Log.i(TAG, "Route removed")
            }
            return@LaunchedEffect
        }
        val color = if (darkMap) routeLook.colorOnDark else routeLook.color
        if (source == null) {
            target.addSource(GeoJsonSource(ROUTE, routeGeoJson(route)))
            // Above the whole of the map's own drawing, and under the markers and the phone's own position.
            target.addLayerBelow(
                LineLayer(ROUTE, ROUTE).withProperties(
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.lineColor(color),
                    PropertyFactory.lineDasharray(routeLook.dash.toTypedArray()),
                    PropertyFactory.lineWidth(routeLook.width),
                ),
                if (target.getLayer(OWN) != null) OWN else PINS,
            )
        } else {
            source.setGeoJson(routeGeoJson(route))
            target.getLayerAs<LineLayer>(ROUTE)?.setProperties(PropertyFactory.lineColor(color))
        }
        Log.i(TAG, "Route drawn through ${route.size} points")
    }

    LaunchedEffect(loadedStyle, terrain) {
        val target = loadedStyle ?: return@LaunchedEffect
        val has = target.getLayer(TERRAIN) != null
        if (terrain == null) {
            if (has) {
                target.removeLayer(TERRAIN)
                target.removeSource(TERRAIN)
                Log.i(TAG, "Terrain removed")
            }
            return@LaunchedEffect
        }
        if (has) return@LaunchedEffect
        val tiles = TileSet("2.1.0", *terrain.tiles.toTypedArray()).apply {
            encoding = terrain.encoding
            maxZoom = terrain.maxZoom
        }
        target.addSource(RasterDemSource(TERRAIN, tiles, terrain.tileSize))
        val shade = HillshadeLayer(TERRAIN, TERRAIN).withProperties(
            PropertyFactory.hillshadeExaggeration(terrain.exaggeration),
            PropertyFactory.hillshadeShadowColor(arrayOf(terrain.shadow)),
            PropertyFactory.hillshadeHighlightColor(arrayOf(terrain.highlight)),
        )
        // Under the map's names, as on the web (`hillshadeInsertBeforeLayerId`).
        val names = target.layers.firstOrNull { it is SymbolLayer }?.id
        if (names != null) target.addLayerBelow(shade, names) else target.addLayer(shade)
        Log.i(TAG, "Terrain drawn")
    }

    // After the pins, whose layer the results lie under.
    LaunchedEffect(loadedStyle, explore) {
        val target = loadedStyle ?: return@LaunchedEffect
        syncExplore(target, explore, density, PINS)
    }

    // The chosen place goes to the middle of what its sheet leaves free.
    LaunchedEffect(map, explore?.selectedId) {
        val ready = map ?: return@LaunchedEffect
        val at = explore?.entries?.firstOrNull { it.id == explore.selectedId }?.at ?: return@LaunchedEffect
        val center = centerShowing(at.lng, at.lat, ready.cameraPosition.zoom, above = coveredNow.value / 2.0)
        ready.animateCamera(CameraUpdateFactory.newLatLng(LatLng(center.lat, center.lng)), 300)
    }

    // A category turned on while the map rests gets its view at once.
    LaunchedEffect(map, onView != null) {
        val ready = map ?: return@LaunchedEffect
        if (onView != null) mapView.whenSized { viewOf(ready)?.let(onView) }
    }

    LaunchedEffect(loadedStyle, selected?.id) {
        val ready = map ?: return@LaunchedEffect
        val target = loadedStyle ?: return@LaunchedEffect
        drawn.selectedId = selected?.id
        regroup(ready, target, force = true)
        if (selected != null) {
            // Where the map was before the first pin was chosen, to go back to when the sheet closes.
            if (drawn.before == null) {
                drawn.before = ready.cameraPosition
                drawn.movedByHand = false
            }
            // The sheet hides the lower part, so the pin goes to the middle of what is left.
            val zoom = ready.cameraPosition.zoom
            val center = centerShowing(selected.lng, selected.lat, zoom, above = coveredNow.value / 2.0)
            ready.animateCamera(CameraUpdateFactory.newLatLng(LatLng(center.lat, center.lng)), 300)
        } else {
            // Back to where the map was, unless the person moved it themselves meanwhile.
            val before = drawn.before
            drawn.before = null
            if (before != null && !drawn.movedByHand) ready.animateCamera(CameraUpdateFactory.newCameraPosition(before), 300)
        }
    }

    LaunchedEffect(fits) {
        val ready = map ?: return@LaunchedEffect
        val all = drawn.pins
        if (fits > 0) {
            frame(ready, mapView, all.map { it.spot }, if (all.size == 1) SINGLE_PIN_ZOOM else GROUP_MAX_ZOOM, animate = true)
        }
    }

    LaunchedEffect(loadedStyle, own) {
        val target = loadedStyle ?: return@LaunchedEffect
        if (own == null) return@LaunchedEffect
        if (target.getSourceAs<GeoJsonSource>(OWN) == null) {
            target.addSource(GeoJsonSource(OWN))
            // Under the pins, so that a pin where the person stands can still be tapped.
            target.addLayerBelow(
                CircleLayer(OWN, OWN).withProperties(
                    PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleColor(colorsNow.fill),
                    PropertyFactory.circleStrokeColor(colorsNow.onBadge),
                    PropertyFactory.circleStrokeWidth(3f),
                ),
                PINS,
            )
        }
        target.getSourceAs<GeoJsonSource>(OWN)?.setGeoJson(Point.fromLngLat(own.lng, own.lat))
    }

    LaunchedEffect(map, framing) {
        val ready = map ?: return@LaunchedEffect
        if (framing != null) mapView.whenSized { frame(ready, mapView, framing.spots, framing.maxZoom, animate = true) }
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/**
 * The edges a tapped group stays clear of: the controls, plus a quarter of what is left. They are
 * the same on opposite sides, so the middle of the free map is the middle of the screen.
 */
private fun groupEdges(width: Double, height: Double): Edges {
    val marginX = width * GROUP_MARGIN
    val marginY = (height - 2 * CONTROLS) * GROUP_MARGIN
    return Edges(top = CONTROLS + marginY, right = marginX, bottom = CONTROLS + marginY, left = marginX)
}

/** How much closer a tap on a cluster of Explore results goes. */
private const val EXPLORE_CLUSTER_ZOOM = 2.0

/** The part of the world the map shows now. */
private fun viewOf(map: MapLibreMap): ExploreView? {
    val at = map.cameraPosition
    val center = at.target ?: return null
    val shown = map.projection.visibleRegion.latLngBounds
    return ExploreView(LngLat(center.longitude, center.latitude), at.zoom, shown.longitudeWest, shown.latitudeSouth, shown.longitudeEast, shown.latitudeNorth)
}

/** How far in the map opens on a single pin (`SINGLE_PIN_ZOOM` on the web). */
private const val SINGLE_PIN_ZOOM = 10.0

/** Moves the camera so that every spot is in view, clear of the controls, and no closer than [maxZoom]. */
private fun frame(map: MapLibreMap, view: View, spots: List<Spot>, maxZoom: Double, animate: Boolean = false) {
    val density = view.resources.displayMetrics.density.toDouble()
    val fit = fitCamera(
        spots,
        width = view.width / density,
        height = view.height / density,
        edges = Edges(top = CONTROLS + 24, right = 48.0, bottom = CONTROLS + 24, left = 48.0),
        maxZoom = maxZoom,
    ) ?: return
    val update = CameraUpdateFactory.newLatLngZoom(LatLng(fit.centerLat, fit.centerLng), fit.zoom)
    if (animate) map.animateCamera(update, 400) else map.moveCamera(update)
    Log.i(TAG, "Framed ${spots.size} spots at zoom ${fit.zoom}")
}

/** Runs [block] once the view has a size, which is now if it has been laid out already. */
private fun View.whenSized(block: () -> Unit) {
    if (width > 0 && height > 0) return block()
    addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
        override fun onLayoutChange(view: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
            if (r - l <= 0 || b - t <= 0) return
            removeOnLayoutChangeListener(this)
            block()
        }
    })
}

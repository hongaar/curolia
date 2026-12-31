package com.curolia.app.ui.map

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource

private const val PINS = "curolia-pins"

/** The MapLibre map with a map's pins on it. A tap on a pin calls [onPin] with its slug. */
@Composable
fun PinMapView(
    style: MapStyle,
    pins: List<MapPin>,
    pinColor: Color,
    pinEdge: Color,
    onPin: (slug: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val onPinNow by rememberUpdatedState(onPin)
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(Bundle()) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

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

    LaunchedEffect(mapView) {
        mapView.getMapAsync { ready ->
            ready.uiSettings.isRotateGesturesEnabled = false
            ready.addOnMapClickListener { point ->
                val touched = ready.queryRenderedFeatures(ready.projection.toScreenLocation(point), PINS)
                val slug = touched.firstOrNull()?.getStringProperty("slug")
                if (slug != null) onPinNow(slug)
                slug != null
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
        ready.setStyle(builder) { loadedStyle = it }
    }

    LaunchedEffect(loadedStyle, pins) {
        val ready = map ?: return@LaunchedEffect
        val target = loadedStyle ?: return@LaunchedEffect
        val existing = target.getSourceAs<GeoJsonSource>(PINS)
        if (existing != null) {
            existing.setGeoJson(pinsGeoJson(pins))
        } else {
            target.addSource(GeoJsonSource(PINS, pinsGeoJson(pins)))
            target.addLayer(
                CircleLayer(PINS, PINS).withProperties(
                    PropertyFactory.circleColor(pinColor.toArgb()),
                    PropertyFactory.circleRadius(8f),
                    PropertyFactory.circleStrokeColor(pinEdge.toArgb()),
                    PropertyFactory.circleStrokeWidth(2.5f),
                ),
            )
        }
        frame(ready, pins)
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/** Moves the camera so that every pin is in view. */
private fun frame(map: MapLibreMap, pins: List<MapPin>) {
    when (pins.size) {
        0 -> Unit
        1 -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(pins[0].lat, pins[0].lng), 11.0))
        else -> {
            val bounds = LatLngBounds.Builder().apply { pins.forEach { include(LatLng(it.lat, it.lng)) } }.build()
            map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 160))
        }
    }
}

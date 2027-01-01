package com.curolia.app.ui.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.curolia.app.ui.map.LngLat
import com.curolia.app.ui.map.MapStyle
import com.curolia.app.ui.map.rememberMapLibreView
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style

/** How close the map a place is chosen on starts: streets can be told apart. */
private const val PLACE_ZOOM = 14.0

/**
 * A map to choose a place on. It starts at [start] and tells [onCenter] where its middle is each
 * time it comes to rest; the screen draws the marker over that middle.
 */
@Composable
fun PlaceMapView(style: MapStyle, start: LngLat, onCenter: (LngLat) -> Unit, modifier: Modifier = Modifier) {
    val mapView = rememberMapLibreView()
    val onCenterNow by rememberUpdatedState(onCenter)
    LaunchedEffect(mapView, style) {
        mapView.getMapAsync { map ->
            map.uiSettings.isRotateGesturesEnabled = false
            // MapLibre's button that says where the map comes from stays, in the place of its logo.
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.setAttributionMargins(map.uiSettings.logoMarginLeft, map.uiSettings.attributionMarginTop, map.uiSettings.attributionMarginRight, map.uiSettings.attributionMarginBottom)
            map.uiSettings.isTiltGesturesEnabled = false
            map.cameraPosition = CameraPosition.Builder().target(LatLng(start.lat, start.lng)).zoom(PLACE_ZOOM).build()
            map.addOnCameraIdleListener {
                map.cameraPosition.target?.let { onCenterNow(LngLat(it.longitude, it.latitude)) }
            }
            map.setStyle(
                when (style) {
                    is MapStyle.Address -> Style.Builder().fromUri(style.url)
                    is MapStyle.Json -> Style.Builder().fromJson(style.json)
                },
            )
        }
    }
    AndroidView(factory = { mapView }, modifier = modifier)
}

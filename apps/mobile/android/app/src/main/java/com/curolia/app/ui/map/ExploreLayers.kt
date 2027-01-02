package com.curolia.app.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.ceil
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

/*
 * The Explore results on the native map, drawn as `pin-map-explore-layer.ts` draws them on the
 * web: a dot for a place, a line for a route and a dark disc with a number for a cluster. The
 * sizes and colors are the web's (`ExploreLook`).
 */

private const val PLACES = "curolia-explore-poi"
private const val ROUTES = "curolia-explore-route"
private const val CLUSTERS = "curolia-explore-cluster"
private const val CLUSTER_IMAGE = "curolia-explore-cluster-"

/** What the map draws for Explore: the results, the chosen one, and each category's color. */
data class ExploreLayer(val entries: List<ExploreEntry>, val selectedId: String?, val colors: Map<String, String>, val look: ExploreLook)

/** Draws [layer] under the layer called [below], or takes the results away when there are none. */
internal fun syncExplore(style: Style, layer: ExploreLayer?, density: Float, below: String) {
    val has = style.getSourceAs<GeoJsonSource>(PLACES) != null
    if (layer == null || layer.entries.isEmpty()) {
        if (has) {
            for (id in listOf(CLUSTERS, PLACES, ROUTES)) {
                style.removeLayer(id)
                style.removeSource(id)
            }
        }
        return
    }
    val look = layer.look
    val data = exploreGeoJson(layer.entries, layer.selectedId) { layer.colors[it] ?: look.fallbackColor }
    // The discs of the clusters are pictures, because a map style need not have a font for the number.
    for (count in layer.entries.filter { it.kind == ExploreKind.Cluster }.map { it.count }.distinct()) {
        if (style.getImage(CLUSTER_IMAGE + count) == null) style.addImage(CLUSTER_IMAGE + count, clusterBitmap(count, look, density))
    }
    if (has) {
        style.getSourceAs<GeoJsonSource>(ROUTES)?.setGeoJson(data.routes)
        style.getSourceAs<GeoJsonSource>(PLACES)?.setGeoJson(data.places)
        style.getSourceAs<GeoJsonSource>(CLUSTERS)?.setGeoJson(data.clusters)
        return
    }
    val selected = Expression.toBool(Expression.get("selected"))
    val color = Expression.toColor(Expression.get("color"))
    style.addSource(GeoJsonSource(ROUTES, data.routes))
    style.addSource(GeoJsonSource(PLACES, data.places))
    style.addSource(GeoJsonSource(CLUSTERS, data.clusters))
    val routes = LineLayer(ROUTES, ROUTES).withProperties(
        PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
        PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        PropertyFactory.lineColor(color),
        PropertyFactory.lineWidth(Expression.switchCase(selected, Expression.literal(look.routeSelectedWidth), Expression.literal(look.routeWidth))),
        PropertyFactory.lineOpacity(look.routeOpacity),
    )
    val places = CircleLayer(PLACES, PLACES).withProperties(
        PropertyFactory.circleRadius(Expression.switchCase(selected, Expression.literal(look.poiSelectedRadius), Expression.literal(look.poiRadius))),
        PropertyFactory.circleColor(color),
        PropertyFactory.circleStrokeWidth(look.poiStrokeWidth),
        PropertyFactory.circleStrokeColor(look.poiStrokeColor),
        PropertyFactory.circleOpacity(look.poiOpacity),
    )
    val clusters = SymbolLayer(CLUSTERS, CLUSTERS).withProperties(
        PropertyFactory.iconImage(Expression.concat(Expression.literal(CLUSTER_IMAGE), Expression.toString(Expression.get("count")))),
        PropertyFactory.iconAllowOverlap(true),
        PropertyFactory.iconIgnorePlacement(true),
    )
    // Under the pins, so that a pin among the results can still be tapped.
    if (style.getLayer(below) != null) {
        style.addLayerBelow(routes, below)
        style.addLayerBelow(places, below)
        style.addLayerBelow(clusters, below)
    } else {
        style.addLayer(routes)
        style.addLayer(places)
        style.addLayer(clusters)
    }
}

/** The result under a tap, if any: what is drawn on top first. */
internal fun exploreEntryAt(map: MapLibreMap, at: PointF, layer: ExploreLayer?, density: Float): ExploreEntry? {
    if (layer == null || layer.entries.isEmpty() || map.style?.getLayer(PLACES) == null) return null
    // A finger is wider than a dot.
    val reach = 12 * density
    val box = RectF(at.x - reach, at.y - reach, at.x + reach, at.y + reach)
    for (id in listOf(CLUSTERS, PLACES, ROUTES)) {
        val touched = map.queryRenderedFeatures(box, id).firstOrNull()?.getStringProperty("entryId") ?: continue
        return layer.entries.firstOrNull { it.id == touched }
    }
    return null
}

/** A cluster's disc with its number, in the phone's own bold font. */
private fun clusterBitmap(count: Int, look: ExploreLook, density: Float): Bitmap {
    val stroke = look.clusterStrokeWidth * density
    val radius = look.clusterRadius * density
    val side = ceil((radius + stroke) * 2).toInt()
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val alpha = (look.clusterOpacity * 255).toInt()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.parseColor(look.clusterStrokeColor)
    paint.alpha = alpha
    canvas.drawCircle(side / 2f, side / 2f, radius + stroke, paint)
    paint.color = android.graphics.Color.parseColor(look.clusterColor)
    canvas.drawCircle(side / 2f, side / 2f, radius, paint)
    paint.color = android.graphics.Color.parseColor(look.clusterTextColor)
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = look.clusterTextSize * density
    paint.typeface = Typeface.DEFAULT_BOLD
    canvas.drawText(count.toString(), side / 2f, side / 2f - (paint.descent() + paint.ascent()) / 2, paint)
    return bitmap
}

package com.curolia.app.ui.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.DisplayMetrics
import kotlin.math.max
import kotlin.math.roundToInt

/** How one marker looks: `MapMarker` in `packages/ui`, without photos. */
data class MarkerLook(
    /** The first tag's emoji. Without one the marker is a smaller plain dot. */
    val emoji: String?,
    /** The first tag's color as ARGB, or null for the app's own green. */
    val fill: Int?,
    /** How many pins the marker stands for, when more than one. */
    val badge: Int? = null,
    /** The pin that is open gets a ring. */
    val selected: Boolean = false,
) {
    /** The name the map knows this picture by. */
    val key: String get() = "marker:${emoji.orEmpty()}:${fill ?: "-"}:${badge ?: 1}:$selected"
}

/** The colors a marker takes from the theme. */
data class MarkerColors(val fill: Int, val badge: Int, val onBadge: Int, val ring: Int = fill)

/** The side of every marker picture, so the face is always in the middle and the badge fits. */
const val MARKER_IMAGE_SIDE = 56f

private const val EDGE = android.graphics.Color.WHITE

/** Draws a marker as a picture for the map's symbol layer. Sizes are the web marker's, in dp. */
fun markerBitmap(look: MarkerLook, colors: MarkerColors, density: Float): Bitmap {
    fun px(dp: Float) = dp * density
    val side = px(MARKER_IMAGE_SIDE).roundToInt()
    val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    bitmap.density = (density * DisplayMetrics.DENSITY_DEFAULT).roundToInt()
    val canvas = Canvas(bitmap)
    val center = side / 2f
    val face = if (look.emoji != null) 40f else 32f
    val edge = if (look.emoji != null) 2f else 1.5f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.setShadowLayer(px(2f), 0f, px(1f), android.graphics.Color.argb(70, 0, 0, 0))
    paint.color = look.fill ?: colors.fill
    canvas.drawCircle(center, center, px(face / 2 - edge), paint)
    paint.clearShadowLayer()
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = px(edge)
    paint.color = EDGE
    paint.alpha = 204
    canvas.drawCircle(center, center, px(face / 2 - edge / 2), paint)
    if (look.selected) {
        paint.strokeWidth = px(3f)
        paint.color = colors.ring
        canvas.drawCircle(center, center, px(face / 2 + 1.5f), paint)
    }
    paint.style = Paint.Style.FILL
    paint.alpha = 255

    if (look.emoji != null) {
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = px(18f)
        val metrics = paint.fontMetrics
        canvas.drawText(look.emoji, center, center - (metrics.ascent + metrics.descent) / 2, paint)
    }

    if (look.badge != null) {
        val text = look.badge.toString()
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = px(10f)
        val height = px(18f)
        val width = max(height, paint.measureText(text) + px(6.4f))
        val right = center + px(face / 2 + 5.6f)
        val top = center - px(face / 2 + 3.2f)
        val box = RectF(right - width, top, right, top + height)
        paint.color = colors.badge
        canvas.drawRoundRect(box, height / 2, height / 2, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(1.5f)
        paint.color = EDGE
        paint.alpha = 235
        canvas.drawRoundRect(box, height / 2, height / 2, paint)
        paint.style = Paint.Style.FILL
        paint.alpha = 255
        paint.color = colors.onBadge
        val metrics = paint.fontMetrics
        canvas.drawText(text, box.centerX(), box.centerY() - (metrics.ascent + metrics.descent) / 2, paint)
    }
    return bitmap
}

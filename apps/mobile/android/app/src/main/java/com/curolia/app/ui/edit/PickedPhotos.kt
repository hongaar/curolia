package com.curolia.app.ui.edit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.graphics.createBitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Reads a photo the person chose on the phone, or null when it cannot be read. Blocks. */
fun readPicked(context: Context, uri: Uri): PickedPhoto? {
    val resolver = context.contentResolver
    val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: return null
    val name = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { found ->
            if (found.moveToFirst()) found.getString(0) else null
        }
    }.getOrNull()
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val turned = runCatching {
        ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL) in SIDEWAYS
    // A photo taken with the phone upright is often stored lying down, with a note to turn it.
    val (width, height) = if (turned) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
    return PickedPhoto(
        name = name?.trim().orEmpty().ifEmpty { "photo.jpg" },
        type = resolver.getType(uri) ?: bounds.outMimeType ?: "image/jpeg",
        bytes = bytes,
        width = width.takeIf { it > 0 },
        height = height.takeIf { it > 0 },
    )
}

/** A bigger profile photo or map cover is made smaller before it is stored, as on the web (`fit-image.ts`). */
const val MAX_PICTURE_BYTES = 2 * 1024 * 1024

/** How the name of a stored picture ends, or null for a kind that is not stored as it is. */
fun pictureExtension(type: String): String? = when (type) {
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/gif" -> "gif"
    "image/webp" -> "webp"
    else -> null
}

/** Whether a profile photo or map cover can be stored as it is; any other is made into a smaller JPEG first. */
fun fitsAsPicture(photo: PickedPhoto): Boolean =
    pictureExtension(photo.type) != null && photo.bytes.size <= MAX_PICTURE_BYTES

/** The photo as it can be stored as a profile photo or map cover, or null when the phone cannot read it. */
suspend fun fitPicture(context: Context, photo: PickedPhoto, maxSide: Int): PickedPhoto? =
    if (fitsAsPicture(photo)) photo else smallerJpeg(context, photo, maxSide)

/**
 * The photo as a JPEG with its longer side at most [maxSide], turned the way it was taken, or
 * null when the phone cannot read it. Small photos are not enlarged.
 */
suspend fun smallerJpeg(context: Context, photo: PickedPhoto, maxSide: Int): PickedPhoto? {
    val request = ImageRequest.Builder(context)
        .data(photo.bytes)
        .size(maxSide)
        .scale(Scale.FIT)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .build()
    val read = SingletonImageLoader.get(context).execute(request).image?.toBitmap() ?: return null
    // JPEG has no transparency; without this, see-through parts turn black.
    val flat = createBitmap(read.width, read.height)
    Canvas(flat).apply {
        drawColor(Color.WHITE)
        drawBitmap(read, 0f, 0f, null)
    }
    val bytes = ByteArrayOutputStream().also { flat.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    return PickedPhoto(photo.name, "image/jpeg", bytes, flat.width, flat.height)
}

private val SIDEWAYS = setOf(
    ExifInterface.ORIENTATION_ROTATE_90,
    ExifInterface.ORIENTATION_ROTATE_270,
    ExifInterface.ORIENTATION_TRANSPOSE,
    ExifInterface.ORIENTATION_TRANSVERSE,
)

package com.curolia.app.ui.edit

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream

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

private val SIDEWAYS = setOf(
    ExifInterface.ORIENTATION_ROTATE_90,
    ExifInterface.ORIENTATION_ROTATE_270,
    ExifInterface.ORIENTATION_TRANSPOSE,
    ExifInterface.ORIENTATION_TRANSVERSE,
)

package com.curolia.app.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The most cover photos kept ready for markers; the map asks again for one that was let go. */
private const val PHOTOS_KEPT = 200

/**
 * The pins' cover photos at the size of a marker. The addresses are read once, when the first
 * photo is wanted, and each photo is loaded when its marker comes into view.
 */
class MarkerPhotos(
    private val context: Context,
    private val side: Int,
    private val readAddresses: suspend () -> Map<String, String>,
) {
    private val kept = LruCache<String, Bitmap>(PHOTOS_KEPT)
    private val reading = Mutex()
    private var known: Map<String, String>? = null

    /** The address of each pin's cover photo, by the pin's id. */
    suspend fun addresses(): Map<String, String> = reading.withLock { known ?: readAddresses().also { known = it } }

    fun cached(pinId: String): Bitmap? = kept.get(pinId)

    suspend fun load(pinId: String): Bitmap? {
        cached(pinId)?.let { return it }
        val address = addresses()[pinId] ?: return null
        // A picture kept on the graphics chip cannot be drawn into a marker.
        val request = ImageRequest.Builder(context).data(address).size(side).allowHardware(false).build()
        return SingletonImageLoader.get(context).execute(request).image?.toBitmap()?.also { kept.put(pinId, it) }
    }
}

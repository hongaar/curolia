package com.curolia.app.data

import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.size.Scale
import coil3.size.pxOrElse
import java.net.URLDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** The sizes a stored image is asked in, by its longest side; the web's (`SIDES` in `packages/storage`). */
enum class ImageSize(val side: Int) { SMALL(320), MEDIUM(960), LARGE(2048) }

/** How far a picture may be stretched before it looks blurry on a phone's fine screen. */
private const val STRETCH = 1.25

/** How much longer than its short side a usual photo is, which counts where a photo fills a frame. */
private const val PHOTO_SHAPE = 1.5

/**
 * The smallest size that looks sharp in a frame of this many pixels, or null for the image as it
 * was uploaded. The web names a size for each screen; here the frame's own size decides, because
 * a phone draws three or four pixels where a computer draws one.
 */
fun imageSizeFor(width: Int, height: Int, fills: Boolean): ImageSize? {
    val longest = maxOf(width, height)
    val needed = if (fills) maxOf(longest.toDouble(), minOf(width, height) * PHOTO_SHAPE) else longest.toDouble()
    return ImageSize.entries.firstOrNull { needed <= it.side * STRETCH }
}

/** Where a resized image is found. */
sealed interface Resized {
    /** An image everyone may read. */
    data class Public(val url: String) : Resized

    /** A private photo, which needs a signed address for its size. */
    data class Photo(val path: String) : Resized
}

/**
 * How [url] is asked in a size, by the rules of `resizedUrl` in `packages/storage/src/supabase.ts`,
 * so change both together. Null for addresses that are not of our storage, and for moving
 * pictures and drawings, which would lose what they are.
 */
fun resized(url: String, size: ImageSize, supabaseUrl: String): Resized? {
    val objects = "$supabaseUrl/storage/v1/object/"
    if (supabaseUrl.isEmpty() || !url.startsWith(objects)) return null
    val path = url.removePrefix(objects).substringBefore('?')
    val query = url.substringAfter('?', "")
    if (path.endsWith(".gif", ignoreCase = true) || path.endsWith(".svg", ignoreCase = true)) return null
    if (path.startsWith("public/")) {
        val asked = listOf(query, "width=${size.side}", "height=${size.side}", "resize=contain").filter { it.isNotEmpty() }
        return Resized.Public("$supabaseUrl/storage/v1/render/image/$path?${asked.joinToString("&")}")
    }
    val photos = "sign/pin-photos/"
    if (!path.startsWith(photos)) return null
    // A plus sign in a path is a plus sign, not a space.
    return Resized.Photo(URLDecoder.decode(path.removePrefix(photos).replace("+", "%2B"), "UTF-8"))
}

/**
 * Has every stored image a native screen shows loaded in the size of its frame. Screens and
 * markers pass the image's own address, as they do without resizing, and that image is shown
 * when the resized one cannot be had.
 *
 * [sign] gives a private photo's address in a size. It blocks, and is asked for one photo at a
 * time because Supabase has no request for many, so only for photos that are shown.
 */
class ResizedImages(
    private val supabaseUrl: String,
    private val sign: (path: String, size: ImageSize) -> String,
) : Interceptor {
    private val signing = Semaphore(SIGN_AT_ONCE)

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val address = (chain.request.data as? String)?.let { address(it, chain) } ?: return chain.proceed()
        val result = chain.withRequest(chain.request.newBuilder().data(address).build()).proceed()
        return if (result is ErrorResult) chain.proceed() else result
    }

    private suspend fun address(url: String, chain: Interceptor.Chain): String? {
        // A side that is not known yet asks for the whole image.
        val width = chain.size.width.pxOrElse { return null }
        val height = chain.size.height.pxOrElse { return null }
        val size = imageSizeFor(width, height, fills = chain.request.scale == Scale.FILL) ?: return null
        return when (val found = resized(url, size, supabaseUrl)) {
            null -> null
            is Resized.Public -> found.url
            is Resized.Photo -> SignedPhotos.known(photoKey(found.path, size), System.currentTimeMillis()) ?: try {
                signing.withPermit { withContext(Dispatchers.IO) { sign(found.path, size) } }
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (_: Exception) {
                null
            }
        }
    }

    private companion object {
        const val SIGN_AT_ONCE = 6
    }
}

/** What a photo's address in a size is kept under in [SignedPhotos]. */
internal fun photoKey(path: String, size: ImageSize) = "${size.name.lowercase()}:$path"

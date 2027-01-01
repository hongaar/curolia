package com.curolia.app.data

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Scale
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val SUPABASE = "https://project.supabase.co"
private const val PHOTO = "$SUPABASE/storage/v1/object/sign/pin-photos/m/p/a%20b.jpg?token=1"
private const val AVATAR = "$SUPABASE/storage/v1/object/public/avatars/u/avatar.jpg?v=3"

@RunWith(RobolectricTestRunner::class)
class StoredImagesTest {
    private val asked = mutableListOf<String>()

    @Before
    fun forget() = SignedPhotos.forget()

    @Test
    fun `a frame gets the smallest size that looks sharp`() {
        // A marker, a card in two columns, the cover over the width of a phone, a whole screen.
        assertEquals(ImageSize.SMALL, imageSizeFor(140, 140, fills = true))
        assertEquals(ImageSize.MEDIUM, imageSizeFor(500, 640, fills = true))
        assertEquals(ImageSize.MEDIUM, imageSizeFor(1080, 720, fills = true))
        assertEquals(ImageSize.LARGE, imageSizeFor(1080, 2340, fills = false))
        assertNull(imageSizeFor(4000, 3000, fills = false))
    }

    @Test
    fun `public images get their size in the address`() {
        assertEquals(
            Resized.Public("$SUPABASE/storage/v1/render/image/public/avatars/u/avatar.jpg?v=3&width=320&height=320&resize=contain"),
            resized(AVATAR, ImageSize.SMALL, SUPABASE),
        )
    }

    @Test
    fun `private photos are signed by their path`() {
        assertEquals(Resized.Photo("m/p/a b.jpg"), resized(PHOTO, ImageSize.SMALL, SUPABASE))
        assertEquals(
            Resized.Photo("m/p/a+b.jpg"),
            resized("$SUPABASE/storage/v1/object/sign/pin-photos/m/p/a+b.jpg?token=1", ImageSize.SMALL, SUPABASE),
        )
    }

    @Test
    fun `other addresses, moving pictures and drawings are left alone`() {
        assertNull(resized("https://example.com/a.jpg", ImageSize.SMALL, SUPABASE))
        assertNull(resized(PHOTO.replace(".jpg", ".GIF"), ImageSize.SMALL, SUPABASE))
        assertNull(resized(AVATAR.replace(".jpg", ".svg"), ImageSize.SMALL, SUPABASE))
        assertNull(resized(PHOTO, ImageSize.SMALL, ""))
    }

    @Test
    fun `a photo is loaded in the size of its frame`() {
        show(PHOTO, 140) { path, size -> "signed:$size:$path" }
        assertEquals(listOf("signed:SMALL:m/p/a b.jpg"), asked)
    }

    @Test
    fun `an address that was signed before is used again`() {
        SignedPhotos.keep(mapOf(photoKey("m/p/a b.jpg", ImageSize.SMALL) to "kept"), System.currentTimeMillis())
        show(PHOTO, 140) { _, _ -> throw AssertionError("signed again") }
        assertEquals(listOf("kept"), asked)
    }

    @Test
    fun `the image as it was uploaded is shown when signing fails`() {
        show(PHOTO, 140) { _, _ -> throw IOException("offline") }
        assertEquals(listOf(PHOTO), asked)
    }

    @Test
    fun `the image as it was uploaded is shown when the resized one does not load`() {
        show(PHOTO, 140) { _, _ -> "broken" }
        assertEquals(listOf("broken", PHOTO), asked)
    }

    /** Loads [url] into a square frame, with a loader that answers without a network. */
    private fun show(url: String, side: Int, sign: (String, ImageSize) -> String) {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val network = object : Interceptor {
            override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                val address = chain.request.data as String
                asked += address
                if (address == "broken") return ErrorResult(null, chain.request, IOException("broken"))
                val image = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImage()
                return SuccessResult(image, chain.request, DataSource.NETWORK)
            }
        }
        val loader = ImageLoader.Builder(context).components { add(ResizedImages(SUPABASE, sign)).add(network) }.build()
        runBlocking { loader.execute(ImageRequest.Builder(context).data(url).size(side).scale(Scale.FILL).build()) }
    }
}

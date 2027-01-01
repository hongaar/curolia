package com.curolia.app.ui.edit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmallerJpegTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun picture(width: Int, height: Int, color: Int, format: Bitmap.CompressFormat): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        return ByteArrayOutputStream().also { bitmap.compress(format, 90, it) }.toByteArray()
    }

    private fun smaller(bytes: ByteArray, type: String) =
        runBlocking { smallerJpeg(context, PickedPhoto("a", type, bytes, null, null), 1024) }

    @Test
    fun shrinksACameraPhoto() {
        val photo = smaller(picture(4000, 3000, Color.RED, Bitmap.CompressFormat.JPEG), "image/jpeg")!!
        assertEquals("image/jpeg", photo.type)
        val read = BitmapFactory.decodeByteArray(photo.bytes, 0, photo.bytes.size)
        assertEquals(1024 to 768, read.width to read.height)
    }

    @Test
    fun turnsAPhotoTakenUpright() {
        val file = File.createTempFile("upright", ".jpg")
        file.writeBytes(picture(2000, 1000, Color.RED, Bitmap.CompressFormat.JPEG))
        ExifInterface(file.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }
        val photo = smaller(file.readBytes(), "image/jpeg")!!
        assertEquals(512 to 1024, photo.width to photo.height)
    }

    @Test
    fun keepsASmallPictureItsSizeAndMakesTheBackgroundWhite() {
        val photo = smaller(picture(100, 50, Color.TRANSPARENT, Bitmap.CompressFormat.PNG), "image/png")!!
        val read = BitmapFactory.decodeByteArray(photo.bytes, 0, photo.bytes.size)
        assertEquals(100 to 50, read.width to read.height)
        assertTrue(Color.red(read.getPixel(5, 5)) > 250)
    }

    @Test
    fun nothingForAFileThatIsNoPicture() {
        assertNull(smaller("hello".toByteArray(), "image/heic"))
    }
}

package io.github.scooper4711.chroniclekeeper.device.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Turning a camera's photo upright with Android's own decoder: a drawn photo, never a real sheet. */
@RunWith(AndroidJUnit4::class)
class SheetPhotoTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "sheet-photo-test")

    @After
    fun removeTheFiles() {
        folder.deleteRecursively()
    }

    /** A JPEG of `width` by `height` whose EXIF orientation is `orientation`. */
    private fun photo(width: Int, height: Int, orientation: Int?): ByteArray {
        val file = File(folder.apply { mkdirs() }, "photo.jpg")
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF808080.toInt())
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        if (orientation != null) {
            val exif = ExifInterface(file)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, orientation.toString())
            exif.saveAttributes()
        }
        return file.readBytes()
    }

    /** The picture made of a photo: its named size must be the JPEG's own. */
    private fun upright(photo: ByteArray): UprightPicture {
        val picture = checkNotNull(SheetPhoto.upright(photo))
        val bitmap = BitmapFactory.decodeByteArray(picture.jpeg, 0, picture.jpeg.size)
        assertEquals(picture.width to picture.height, bitmap.width to bitmap.height)
        return picture
    }

    private fun sizeOf(picture: UprightPicture) = picture.width to picture.height

    @Test
    fun anUprightPhotoKeepsItsSize() {
        assertEquals(300 to 400, sizeOf(upright(photo(300, 400, ExifInterface.ORIENTATION_NORMAL))))
        assertEquals(300 to 400, sizeOf(upright(photo(300, 400, null))))
    }

    @Test
    fun aPhotoTaggedAsTurnedComesOutUpright() {
        val turned = upright(photo(400, 300, ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(300 to 400, sizeOf(turned))
        assertEquals(ExifInterface.ORIENTATION_UNDEFINED, PhotoOrientation.of(turned.jpeg))
    }

    @Test
    fun aPhotoTaggedAsUpsideDownKeepsItsShape() {
        assertEquals(400 to 300, sizeOf(upright(photo(400, 300, ExifInterface.ORIENTATION_ROTATE_180))))
    }

    @Test
    fun aLargePhotoIsCutDownAndTurnedAtOnce() {
        val (width, height) = sizeOf(upright(photo(4000, 1000, ExifInterface.ORIENTATION_ROTATE_90)))
        assertEquals(SheetPhotoSizing.MAXIMUM_SIDE, height)
        assertEquals(768, width)
    }

    @Test
    fun nothingTheCameraNotedAboutThePhotoComesAlong() {
        val file = File(folder.apply { mkdirs() }, "noted.jpg").apply { writeBytes(photo(300, 400, null)) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_MODEL, NOTE)
            setAttribute(ExifInterface.TAG_USER_COMMENT, NOTE)
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, TIME)
            setLatLong(1.0, 2.0)
            saveAttributes()
        }
        val noted = latin1(file.readBytes())
        assertTrue("The photo itself has no note", NOTE in noted && TIME in noted)
        val picture = upright(file.readBytes())
        assertFalse(NOTE in latin1(picture.jpeg) || TIME in latin1(picture.jpeg))
        assertNull(ExifInterface(picture.jpeg.inputStream()).latLong)
    }

    @Test
    fun bytesThatAreNoPictureMakeNone() {
        assertNull(SheetPhoto.upright(ByteArray(64) { (it * 37).toByte() }))
        assertNull(SheetPhoto.upright(ByteArray(0)))
    }

    private fun latin1(bytes: ByteArray) = String(bytes, Charsets.ISO_8859_1)

    private companion object {
        const val NOTE = "made-up note"
        const val TIME = "2001:02:03 04:05:06"
    }
}

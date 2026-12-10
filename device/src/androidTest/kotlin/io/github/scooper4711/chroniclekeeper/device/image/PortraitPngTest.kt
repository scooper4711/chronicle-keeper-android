package io.github.scooper4711.chroniclekeeper.device.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Cutting a picture down to a portrait with Android's own decoder. */
@RunWith(AndroidJUnit4::class)
class PortraitPngTest {
    private fun picture(width: Int, height: Int, format: Bitmap.CompressFormat): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF2E7D32.toInt())
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(format, 90, out)
            out.toByteArray()
        }
    }

    private fun sizeOf(png: ByteArray): Pair<Int, Int> {
        val bitmap = BitmapFactory.decodeByteArray(png, 0, png.size)
        return bitmap.width to bitmap.height
    }

    @Test
    fun aLargeJpegBecomesAPngOf512OnItsLongestSide() {
        val png = requireNotNull(PortraitPng.scaled(picture(2000, 1000, Bitmap.CompressFormat.JPEG)))
        assertEquals(512 to 256, sizeOf(png))
        assertEquals(0x89, png[0].toInt() and 0xFF)
    }

    @Test
    fun aSmallPictureKeepsItsSize() {
        val png = requireNotNull(PortraitPng.scaled(picture(120, 90, Bitmap.CompressFormat.PNG)))
        assertEquals(120 to 90, sizeOf(png))
    }

    @Test
    fun aThinTallPictureIsCutDownThoughItsWidthStaysOnePixel() {
        // 1,000 pixels tall is under twice 512, so the decoder takes it whole; the width rounds back to 1.
        val png = requireNotNull(PortraitPng.scaled(picture(1, 1000, Bitmap.CompressFormat.PNG)))
        assertEquals(1 to 512, sizeOf(png))
    }

    @Test
    fun bytesThatAreNoPictureGiveNothing() {
        assertNull(PortraitPng.scaled(ByteArray(64) { (it * 37).toByte() }))
        assertNull(PortraitPng.scaled(ByteArray(0)))
    }
}

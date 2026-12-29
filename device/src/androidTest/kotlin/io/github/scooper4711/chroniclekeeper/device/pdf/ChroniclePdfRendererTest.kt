package io.github.scooper4711.chroniclekeeper.device.pdf

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.device.image.UprightPicture
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The PDF `ChroniclePdf` writes by hand opens with Android's own `PdfRenderer`, in the picture's shape and colors. */
@RunWith(AndroidJUnit4::class)
class ChroniclePdfRendererTest {
    private val files = PdfFiles("chronicle-pdf-renderer-test")

    @After
    fun removeTheFiles() = files.clear()

    private fun picture(width: Int, height: Int): UprightPicture {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF808080.toInt())
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return UprightPicture(width, height, out.toByteArray())
    }

    @Test
    fun aPictureOpensAsOnePageOfItsOwnShape() = runBlocking {
        for ((picture, page) in listOf(
            picture(850, 1100) to PdfPageSize(612, 792), picture(1100, 850) to PdfPageSize(792, 612)
        )) {
            val file = files.file("picture.pdf").apply { writeBytes(ChroniclePdf.of(picture)) }
            PdfPageRenderer.open(file).use { renderer ->
                assertEquals(listOf(page), renderer.pageSizes)
                // Android 10 draws the gray one shade darker than Android 17.
                assertEquals(128f, Color.red(renderer.render(0, 200).getPixel(100, 100)).toFloat(), 1f)
            }
        }
    }
}

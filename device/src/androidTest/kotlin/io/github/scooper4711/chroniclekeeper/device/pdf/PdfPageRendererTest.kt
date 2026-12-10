package io.github.scooper4711.chroniclekeeper.device.pdf

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

/** `PdfPageRenderer` on a demo PDF: its pages, a white bitmap of the width asked for, a damaged or missing file. */
@RunWith(AndroidJUnit4::class)
class PdfPageRendererTest {
    private val files = PdfFiles("pdf-page-renderer-test")

    @After
    fun removeTheFiles() = files.clear()

    @Test
    fun aDemoPdfHasOnePageOfLetterSize() = runBlocking {
        files.pdf("boon.pdf").opened().use { renderer ->
            assertEquals(1, renderer.pageCount)
            assertEquals(PdfPageSize(612, 792), renderer.pageSizes.single())
        }
    }

    @Test
    fun aPageIsDrawnAtTheWidthAskedForOnWhite() = runBlocking {
        files.pdf("boon.pdf").opened().use { renderer ->
            val bitmap = renderer.render(0, 300)
            assertEquals(300, bitmap.width)
            assertEquals(388, bitmap.height)
            assertEquals(Color.WHITE, bitmap.getPixel(0, 0))
        }
    }

    @Test
    fun aPageIsNeverWiderThanTheLimit() = runBlocking {
        files.pdf("boon.pdf").opened().use { renderer ->
            assertEquals(PdfPageSize.MAX_WIDTH, renderer.render(0, 4000).width)
        }
    }

    @Test
    fun aDamagedFileIsRefusedWithAnIOException() {
        val damaged = files.damaged("damaged.pdf")
        assertThrows(IOException::class.java) { runBlocking { PdfPageRenderer.open(damaged) } }
    }

    @Test
    fun aMissingFileIsRefusedWithAnIOException() {
        val missing = files.file("missing.pdf")
        assertThrows(IOException::class.java) { runBlocking { PdfPageRenderer.open(missing) } }
    }

    @Test
    fun closingTwiceDoesNotThrow() = runBlocking {
        val renderer = files.pdf("boon.pdf").opened()
        renderer.close()
        renderer.close()
    }

    private suspend fun File.opened(): PdfPageRenderer = PdfPageRenderer.open(this)
}

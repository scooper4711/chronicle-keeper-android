package io.github.scooper4711.chroniclekeeper.device.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The demo's PDFs are real PDFs: Android's own renderer opens them, each with one page. */
@RunWith(AndroidJUnit4::class)
class DemoPdfTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "demo-pdf-test")

    @After
    fun removeTheFiles() {
        folder.deleteRecursively()
    }

    @Test
    fun aPageOfTextOpensWithOnePage() {
        assertEquals(1, pageCount(DemoPdf.page("Chronicle Sheet\n\nSample Scenario\nSample Hero")))
    }

    @Test
    fun aDemoBoonOpensWithOnePage() {
        assertEquals(1, pageCount(DemoPdf.boon(DemoBoons.boons.first())))
    }

    @Test
    fun textLongerThanAPageStillMakesOnePage() {
        assertEquals(1, pageCount(DemoPdf.page("A line of made-up text.\n".repeat(200))))
    }

    private fun pageCount(pdf: ByteArray): Int {
        folder.mkdirs()
        val file = File(folder, "page.pdf")
        file.writeBytes(pdf)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { return it.pageCount }
        }
    }

    @Test
    fun theDemoNoteSurvivesATextTooTallForThePage() {
        val note = "Demo boon: not a real Organized Play document."
        val bitmap = firstPage(DemoPdf.page("\n".repeat(200) + note))
        val noteBand = darkRows(bitmap, from = 700 - NOTE_BAND, to = 720)
        assertTrue("the note is drawn at the bottom margin", noteBand > 0)
        assertEquals("nothing else is drawn", 0, darkRows(bitmap, from = 0, to = 700 - NOTE_BAND))
    }

    @Test
    fun aTextThatFitsKeepsTheNoteWhereItFollowsTheText() {
        val bitmap = firstPage(DemoPdf.page("Sample Boon\n\nA made-up boon.\n\nDemo boon: not a real note."))
        assertTrue("the text is drawn near the top margin", darkRows(bitmap, from = 72, to = 200) > 0)
        assertEquals("the bottom of the page stays empty", 0, darkRows(bitmap, from = 600, to = 792))
    }

    private fun firstPage(pdf: ByteArray): Bitmap {
        folder.mkdirs()
        val file = File(folder, "page.pdf").apply { writeBytes(pdf) }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                // One pixel to a point: the page is 612 by 792.
                val bitmap = Bitmap.createBitmap(612, 792, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
                renderer.openPage(0).use { it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
                return bitmap
            }
        }
    }

    /** How many pixel rows from `from` up to `to` have a pixel that isn't near white. */
    private fun darkRows(bitmap: Bitmap, from: Int, to: Int): Int = (from until to).count { y ->
        (0 until bitmap.width).any { x -> Color.red(bitmap.getPixel(x, y)) < DARK }
    }

    private companion object {
        /** The rows above the bottom margin where the note's one line of 18-point text sits, with room to spare. */
        const val NOTE_BAND = 40
        const val DARK = 128
    }
}

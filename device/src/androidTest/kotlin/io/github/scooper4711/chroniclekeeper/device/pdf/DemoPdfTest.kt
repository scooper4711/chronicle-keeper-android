package io.github.scooper4711.chroniclekeeper.device.pdf

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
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
}

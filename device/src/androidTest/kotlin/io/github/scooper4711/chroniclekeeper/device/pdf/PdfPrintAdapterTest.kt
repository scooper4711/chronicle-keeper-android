package io.github.scooper4711.chroniclekeeper.device.pdf

import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PrintDocumentInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The print adapter's answers: what it says of the document, and that it copies the file as it is. */
@RunWith(AndroidJUnit4::class)
class PdfPrintAdapterTest {
    private val files = PdfFiles("pdf-print-adapter-test")
    private val source = files.pdf("boon.pdf")

    @After
    fun removeTheFiles() = files.clear()

    @Test
    fun theDocumentIsNamedForTheJobWithItsPageCount() {
        val info = PdfPrintAdapter(source, "Sample Boon", pageCount = 1).info()
        assertEquals("Sample Boon", info.name)
        assertEquals(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT, info.contentType)
        assertEquals(1, info.pageCount)
    }

    @Test
    fun theDocumentHasNoPageCountWhereItIsNotKnown() {
        assertEquals(PrintDocumentInfo.PAGE_COUNT_UNKNOWN, PdfPrintAdapter(source, "Sample Boon").info().pageCount)
    }

    @Test
    fun theBytesWrittenAreTheFilesBytes() {
        val destination = files.file("printed.pdf")
        val answer = RecordedAnswer()
        PdfPrintAdapter(source, "Sample Boon").write(open(destination), CancellationSignal(), answer)
        assertEquals("written", answer.next())
        assertArrayEquals(source.readBytes(), destination.readBytes())
    }

    @Test
    fun aCancelledSignalGivesACancelledWrite() {
        val signal = CancellationSignal().apply { cancel() }
        val answer = RecordedAnswer()
        PdfPrintAdapter(source, "Sample Boon").write(open(files.file("printed.pdf")), signal, answer)
        assertEquals("cancelled", answer.next())
    }

    @Test
    fun aFileThatCantBeReadGivesAFailureWithNoPath() {
        val answer = RecordedAnswer()
        val missing = files.file("missing.pdf")
        PdfPrintAdapter(missing, "Sample Boon").write(open(files.file("printed.pdf")), null, answer)
        assertEquals("failed: ${PdfPrintAdapter.FAILURE}", answer.next())
        assertTrue(!PdfPrintAdapter.FAILURE.contains(missing.name))
    }

    private fun open(file: java.io.File): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE)

    /** The first answer the adapter gives, waited for: the copy runs in the background. */
    private class RecordedAnswer : PrintAnswer {
        private val latch = CountDownLatch(1)

        @Volatile
        private var answer = ""

        override fun written() = give("written")

        override fun cancelled() = give("cancelled")

        override fun failed(message: String) = give("failed: $message")

        private fun give(text: String) {
            answer = text
            latch.countDown()
        }

        fun next(): String {
            assertTrue("no answer from the adapter", latch.await(10, TimeUnit.SECONDS))
            return answer
        }
    }
}

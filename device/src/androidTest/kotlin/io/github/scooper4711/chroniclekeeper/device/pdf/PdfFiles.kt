package io.github.scooper4711.chroniclekeeper.device.pdf

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** A folder of PDFs for one instrumented test class, in the app's cache, removed by `clear`. */
class PdfFiles(name: String) {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, name)

    /** A demo PDF of `text` in a file called `fileName`. */
    fun pdf(fileName: String, text: String = "Sample Boon\n\nA made-up boon."): File =
        File(folder.apply { mkdirs() }, fileName).apply { writeBytes(DemoPdf.page(text)) }

    /** A file of bytes that are not a PDF. */
    fun damaged(fileName: String): File =
        File(folder.apply { mkdirs() }, fileName).apply { writeBytes(ByteArray(64) { (it * 37).toByte() }) }

    fun file(fileName: String): File = File(folder.apply { mkdirs() }, fileName)

    fun clear() {
        folder.deleteRecursively()
    }
}

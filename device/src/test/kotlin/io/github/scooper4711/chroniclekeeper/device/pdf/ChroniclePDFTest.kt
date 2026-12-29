package io.github.scooper4711.chroniclekeeper.device.pdf

import io.github.scooper4711.chroniclekeeper.device.image.UprightPicture
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Swift's `ChroniclePDFTests`, read from the PDF's own text, as the JVM has no PDF reader (Android's opens one in
 * `ChroniclePdfRendererTest`). The JPEG is never looked into, so any bytes stand in for it.
 */
class ChroniclePDFTest {
    private val jpeg = ByteArray(256) { it.toByte() }

    // Latin-1 has a character for every byte, so the picture's bytes can be found in the text.
    private fun textOf(width: Int, height: Int) =
        String(ChroniclePdf.of(UprightPicture(width, height, jpeg)), Charsets.ISO_8859_1)

    @Test
    fun aPortraitScanMakesAPortraitLetterPage() {
        assertContains(textOf(850, 1100), "/MediaBox [0 0 612 792]")
    }

    @Test
    fun aLandscapeScanStaysLandscape() {
        assertContains(textOf(1100, 850), "/MediaBox [0 0 792 612]")
    }

    @Test
    fun theJPEGGoesInWithoutBeingCompressedAgain() {
        val picture = String(jpeg, Charsets.ISO_8859_1)
        assertContains(textOf(850, 1100), "/Filter /DCTDecode /Length 256 >>\nstream\n$picture\nendstream")
    }

    @Test
    fun thePictureFillsThePageAndNamesItsOwnSize() {
        val text = textOf(2000, 1000)
        assertContains(text, "/Width 2000 /Height 1000 ")
        assertContains(text, "q 792 0 0 396 0 0 cm /Im0 Do Q")
    }

    @Test
    fun everyObjectIsWhereTheTableAtTheEndSaysItIs() {
        val text = textOf(60, 80)
        val start = text.substringAfterLast("startxref\n").substringBefore("\n").toInt()
        val table = text.substring(start).lines()
        assertEquals(listOf("xref", "0 6", "0000000000 65535 f "), table.take(3))
        for (number in 1..5) {
            val offset = table[2 + number].substringBefore(" ").toInt()
            assertTrue(text.startsWith("$number 0 obj\n", offset), "object $number is at $offset")
        }
    }
}

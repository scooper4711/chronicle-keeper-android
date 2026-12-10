package io.github.scooper4711.chroniclekeeper.device.card

import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.scooper4711.chroniclekeeper.record.card.CardRectangle
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardTrimmer
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `CardTrimmer` on Letter pages made in the test (the Swift suite `OrganizedPlayCardTrimmerTests`). The ink is
 * looked for in the result by the same arithmetic that found it in the page, with the page's rows top down.
 */
@RunWith(AndroidJUnit4::class)
class CardTrimmerTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "card-trimmer-test")
        .apply { mkdirs() }
    private val trimmer = CardTrimmer(folder)

    @After
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    /** Checks the trimmed page is a 252 x 144 card holding all of the ink, flush with its left and top edges. */
    private fun assertCard(pdf: ByteArray, ink: RectF) {
        val trimmed = runBlocking { trimmer.trim(pdf) }
        val (size, found) = measured(trimmed)
        assertEquals("the card's width", 252.0, size.width, 1.0)
        assertEquals("the card's height", 144.0, size.height, 1.0)
        assertEquals("the ink's left edge", 0.0, found.x, 1.0)
        assertEquals("the ink's top edge", 0.0, found.y, 1.0)
        assertEquals("the ink's width", ink.width().toDouble(), found.width, 1.0)
        assertEquals("the ink's height", ink.height().toDouble(), found.height, 1.0)
    }

    /** The only page's size in points, and where its ink is. */
    private fun measured(pdf: ByteArray): Pair<CardRectangle, CardRectangle> {
        val file = File(folder, "measured.pdf").apply { writeBytes(pdf) }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                assertEquals("the trimmed PDF's pages", 1, renderer.pageCount)
                renderer.openPage(0).use { page ->
                    val picture = CardDrawing.grayPicture(page, OrganizedPlayCardTrimmer.SCALE)
                    val ink = OrganizedPlayCardTrimmer.inkBounds(picture)
                    val found = requireNotNull(ink) { "ink on the trimmed page" }
                    return CardRectangle(0.0, 0.0, page.width.toDouble(), page.height.toDouble()) to found
                }
            }
        }
    }

    @Test
    fun trimsTheLetterPageToACardAsTallAsItsShape() {
        assertCard(CardPdfs.letterPageWithCard(CardPdfs.sampleInk), CardPdfs.sampleInk)
    }

    @Test
    fun findsTheCardOnAPageWhoseBoxDoesNotStartAtZero() {
        assertCard(CardPdfs.pageWhoseBoxDoesNotStartAtZero(CardPdfs.sampleInk), CardPdfs.sampleInk)
    }

    @Test
    fun leavesABlankPageAsItWas() {
        val blank = CardPdfs.letterPageWithCard(null)
        assertArrayEquals(blank, runBlocking { trimmer.trim(blank) })
    }

    @Test
    fun leavesWhatIsNoPDFAsItWas() {
        val page = "<html>Sign in</html>".toByteArray()
        assertArrayEquals(page, runBlocking { trimmer.trim(page) })
    }

    @Test
    fun leavesAPDFWithNoPageAsItWas() {
        val empty = CardPdfs.noPages()
        assertArrayEquals(empty, runBlocking { trimmer.trim(empty) })
    }

    @Test
    fun cardInkLowOnThePageKeepsItsPlaceFromTheTop() {
        // The same card 600 points down: a flipped axis would cut the card from the page's top instead.
        val low = RectF(63f, 600f, 63f + 252f, 600f + 135f)
        assertCard(CardPdfs.letterPageWithCard(low), low)
    }

    @Test
    fun leavesNoTemporaryFileBehind() {
        val pdfs = listOf(
            CardPdfs.letterPageWithCard(CardPdfs.sampleInk), CardPdfs.letterPageWithCard(null), "no PDF".toByteArray()
        )
        for (pdf in pdfs) runBlocking { trimmer.trim(pdf) }
        assertTrue("files left in the cache folder: ${folder.list()?.toList()}", folder.list().orEmpty().isEmpty())
    }
}

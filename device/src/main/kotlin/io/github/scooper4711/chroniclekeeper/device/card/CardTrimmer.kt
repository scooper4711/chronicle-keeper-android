package io.github.scooper4711.chroniclekeeper.device.card

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardTrimmer
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Trims paizo.com's ID card PDF, a Letter page with the card in its top left corner, down to the card (the Swift's
 * `OrganizedPlayCardTrimmer.trim`; where the card is comes from `record`'s `OrganizedPlayCardTrimmer`).
 *
 * **The output is a new one-page PDF the card's size in points, with the card's region of the page as a picture.**
 * Android has no way to crop a PDF's page boxes the way PDFKit does without a PDF library, and the app shows the card
 * as a picture anyway, so the page's region is drawn into a bitmap `CardDrawing.PICTURE_WIDTH` pixels wide and the
 * bitmap is drawn on the new page.
 *
 * `PdfRenderer` reads a seekable file, so the bytes go to a temporary file in `cacheFolder` first, deleted on every
 * path. `trim` runs on `Dispatchers.Default` itself, so the store names no thread.
 */
class CardTrimmer(private val cacheFolder: File) {
    /**
     * The PDF cropped to the card, or the bytes as they came when they are no PDF the renderer can read (paizo.com's
     * sign-in page, a password protected file), when the PDF has no page, or when its first page has no ink.
     */
    suspend fun trim(pdf: ByteArray): ByteArray = withContext(Dispatchers.Default) { trimmed(pdf) }

    private fun trimmed(pdf: ByteArray): ByteArray = try {
        withTemporaryFile(pdf, ::cropped) ?: pdf
    } catch (_: IOException) {
        pdf
    } catch (_: SecurityException) {
        pdf
    } catch (_: RuntimeException) {
        // Whatever else the renderer or a bitmap refuses (a page under a point wide, a renderer in a bad state): the
        // card is kept as it came rather than lost to a failed refresh.
        pdf
    } catch (_: OutOfMemoryError) {
        // A page far larger than a Letter page: the same.
        pdf
    }

    @Suppress("kotlin:S899") // A copy that can't be deleted now is swept at the next start (`TemporaryCards`).
    private fun <T> withTemporaryFile(bytes: ByteArray, use: (File) -> T): T {
        val file = File.createTempFile(TemporaryCards.TRIMMER_PREFIX, TemporaryCards.SUFFIX, cacheFolder)
        try {
            file.writeBytes(bytes)
            return use(file)
        } finally {
            file.delete()
        }
    }

    private fun cropped(file: File): ByteArray? =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount == 0) return@use null
                val card = cardOf(renderer) ?: return@use null
                CardDrawing.pdfOf(renderer, card)
            }
        }

    /** The card's place on the first page, in points from its top left corner; null for a blank page. */
    private fun cardOf(renderer: PdfRenderer) = renderer.openPage(0).use { page ->
        OrganizedPlayCardTrimmer.cardBounds(CardDrawing.grayPicture(page, OrganizedPlayCardTrimmer.SCALE))
    }
}

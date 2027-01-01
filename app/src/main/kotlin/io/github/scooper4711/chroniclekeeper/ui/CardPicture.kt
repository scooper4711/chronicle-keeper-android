package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import io.github.scooper4711.chroniclekeeper.device.pdf.PdfPageRenderer
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * The ID card's first page as a picture (the Swift's `CardPicture`): `PdfPageRenderer` opens a file, so the PDF goes to
 * a temporary file in `cacheFolder` for the length of the drawing and is deleted on every path. The picture is
 * `PICTURE_WIDTH` pixels wide, so the card stays sharp drawn large. Null for bytes that are no PDF the renderer can
 * read or draw, or that have no page: the card then shows as a white box.
 */
internal object CardPicture {
    const val PICTURE_WIDTH = 1400

    suspend fun draw(cacheFolder: File, pdf: ByteArray): ImageBitmap? {
        val file = withContext(Dispatchers.IO) { written(cacheFolder, pdf) } ?: return null
        try {
            return PdfPageRenderer.open(file).use { renderer ->
                if (renderer.pageCount == 0) null else renderer.render(0, PICTURE_WIDTH).asImageBitmap()
            }
        } catch (_: IOException) {
            return null
        } catch (_: SecurityException) {
            return null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            return null
        } catch (_: OutOfMemoryError) {
            return null
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { file.delete() }
        }
    }

    private fun written(cacheFolder: File, pdf: ByteArray): File? = try {
        File.createTempFile(TemporaryCards.VIEW_PREFIX, TemporaryCards.SUFFIX, cacheFolder).also { it.writeBytes(pdf) }
    } catch (_: IOException) {
        null
    }
}

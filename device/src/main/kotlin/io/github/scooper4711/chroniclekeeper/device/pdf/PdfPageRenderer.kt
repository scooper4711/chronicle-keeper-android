package io.github.scooper4711.chroniclekeeper.device.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The pages of a PDF file, drawn with Android's `PdfRenderer` (the Swift shows them with PDFKit). `PdfRenderer` is not
 * thread-safe and has one open page at a time, so everything it does runs in `lane`, one thread at a time and never
 * the caller's: opening, reading page sizes, drawing and closing. Closing may be called from any thread, more than
 * once; it waits its turn in the lane behind a page being drawn.
 */
class PdfPageRenderer private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val lane: CoroutineDispatcher,
    /** Every page's size in points, read when the file was opened. */
    val pageSizes: List<PdfPageSize>
) : Closeable {
    private val isClosed = AtomicBoolean(false)

    val pageCount: Int
        get() = pageSizes.size

    /**
     * Page `index`, counting from 0, in a bitmap `columnPixels` wide (at most `PdfPageSize.MAX_WIDTH`, and narrower
     * for a very tall page: `PdfPageSize.bitmapWidthFor`), filled white first: the renderer draws on transparency. A
     * renderer already closed cancels the caller, as a screen that has gone away expects.
     */
    suspend fun render(index: Int, columnPixels: Int): Bitmap = withContext(lane) {
        if (isClosed.get()) throw CancellationException("render page ${index + 1}: the renderer is closed")
        val width = pageSizes[index].bitmapWidthFor(columnPixels)
        val bitmap = Bitmap.createBitmap(width, pageSizes[index].heightFor(width), Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        renderer.openPage(index).use { it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) }
        bitmap
    }

    /**
     * The page as `render` draws it; null for one the device can't draw (too large a bitmap for the memory left, a
     * page the renderer fails on), which must not take the screen down with it.
     */
    suspend fun renderedOrNull(index: Int, columnPixels: Int): Bitmap? = try {
        render(index, columnPixels)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: RuntimeException) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    override fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        // The lane's one thread finishes a page being drawn before it closes the renderer.
        CoroutineScope(lane).launch {
            renderer.close()
            descriptor.close()
        }
    }

    companion object {
        /**
         * Opens `file` in the renderer's own lane. Throws an `IOException` for a file that is not a PDF the renderer
         * can read, a `SecurityException` for a password protected one, and `IOException` for a missing file.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        suspend fun open(file: File): PdfPageRenderer {
            val lane = Dispatchers.IO.limitedParallelism(1)
            var made: PdfPageRenderer? = null
            try {
                return withContext(lane) { make(file, lane).also { made = it } }
            } catch (cancelled: CancellationException) {
                // The caller went away while the file opened: nobody else will close it.
                made?.close()
                throw cancelled
            }
        }

        private fun make(file: File, lane: CoroutineDispatcher): PdfPageRenderer {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val renderer = PdfRenderer(descriptor)
                return PdfPageRenderer(descriptor, renderer, lane, sizesOf(renderer, file.name))
            } catch (error: IOException) {
                descriptor.close()
                throw error
            } catch (error: SecurityException) {
                descriptor.close()
                throw error
            }
        }

        /**
         * Every page's size. A page that can't be loaded makes the file one that can't be read: Android is believed to
         * throw an `IllegalStateException` then. No file we made has done it.
         */
        private fun sizesOf(renderer: PdfRenderer, fileName: String): List<PdfPageSize> = try {
            (0 until renderer.pageCount).map { index ->
                renderer.openPage(index).use { PdfPageSize(it.width, it.height) }
            }
        } catch (error: IllegalStateException) {
            renderer.close()
            throw IOException("open $fileName: a page can't be loaded", error)
        }
    }
}

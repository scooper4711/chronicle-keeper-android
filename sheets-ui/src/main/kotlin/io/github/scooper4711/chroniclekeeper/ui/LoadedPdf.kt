package io.github.scooper4711.chroniclekeeper.ui

import io.github.scooper4711.chroniclekeeper.device.pdf.PdfPageRenderer
import io.github.scooper4711.chroniclekeeper.screens.PdfFailure
import io.github.scooper4711.chroniclekeeper.screens.PdfOpening
import io.github.scooper4711.chroniclekeeper.screens.PdfViewState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A PDF file as the viewer has it: being opened, open with its renderer, or not to be shown. */
sealed interface LoadedPdf {
    /** What the screen decides to show for it. */
    val state: PdfViewState

    data object Loading : LoadedPdf {
        override val state: PdfViewState = PdfViewState.Loading
    }

    /** Opened with at least one page; whoever holds this closes the renderer. */
    data class Shown(val renderer: PdfPageRenderer) : LoadedPdf {
        override val state: PdfViewState = PdfViewState.Pages(renderer.pageCount)
    }

    data class Failed(override val state: PdfViewState) : LoadedPdf

    companion object {
        /**
         * Opens `file` off the main thread. A file that isn't there, is damaged or is password protected, or has no
         * pages, comes back as `Failed`, with its renderer closed.
         */
        suspend fun open(file: File): LoadedPdf {
            val opening = withContext(Dispatchers.IO) { file.isFile }
            if (!opening) return failed(PdfOpening.Missing)
            return try {
                val renderer = PdfPageRenderer.open(file)
                if (renderer.pageCount > 0) Shown(renderer) else failed(PdfOpening.Opened(0)).also { renderer.close() }
            } catch (_: IOException) {
                failed(PdfOpening.Failed(PdfFailure.DAMAGED))
            } catch (_: SecurityException) {
                failed(PdfOpening.Failed(PdfFailure.PROTECTED))
            }
        }

        private fun failed(opening: PdfOpening): LoadedPdf = Failed(PdfViewState.of(opening))
    }
}

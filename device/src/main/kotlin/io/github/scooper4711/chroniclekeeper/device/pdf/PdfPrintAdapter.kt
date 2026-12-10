package io.github.scooper4711.chroniclekeeper.device.pdf

import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** How a copy to the print system ended; the adapter passes each on to the system's own callback. */
interface PrintAnswer {
    fun written()

    fun cancelled()

    fun failed(message: String)
}

/**
 * Prints a PDF as it is: the print system takes the file's bytes (the Swift hands the file to the system's print
 * panel). `jobName` is the file's title; `pageCount` is the PDF's page count where it is known. The copy runs in the
 * background, one chunk at a time, and stops at the next chunk once the system cancels; every answer to the system
 * is given on the main thread.
 */
class PdfPrintAdapter(
    private val file: File,
    private val jobName: String,
    private val pageCount: Int = PrintDocumentInfo.PAGE_COUNT_UNKNOWN
) : PrintDocumentAdapter() {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) return callback.onLayoutCancelled()
        callback.onLayoutFinished(info(), newAttributes != oldAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        write(destination, cancellationSignal, object : PrintAnswer {
            override fun written() = callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))

            override fun cancelled() = callback.onWriteCancelled()

            override fun failed(message: String) = callback.onWriteFailed(message)
        })
    }

    /** What the print system is told of the document: a document named for the job, with its pages if known. */
    internal fun info(): PrintDocumentInfo = PrintDocumentInfo.Builder(jobName)
        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
        .setPageCount(pageCount)
        .build()

    /** Copies the file into `destination` in the background, then gives `answer` on the main thread. */
    internal fun write(destination: ParcelFileDescriptor, signal: CancellationSignal?, answer: PrintAnswer) {
        scope.launch {
            val outcome: () -> Unit = try {
                if (copy(destination, signal)) answer::written else answer::cancelled
            } catch (_: IOException) {
                // No path and no exception text: the print system shows the failure to the user.
                { answer.failed(FAILURE) }
            }
            main.post(outcome)
        }
    }

    /** Copies the file into `destination`; false when the system cancelled before the end. */
    private fun copy(destination: ParcelFileDescriptor, signal: CancellationSignal?): Boolean =
        FileInputStream(file).use { input ->
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                val chunk = ByteArray(CHUNK)
                var read = input.read(chunk)
                while (read >= 0 && signal?.isCanceled != true) {
                    output.write(chunk, 0, read)
                    read = input.read(chunk)
                }
                signal?.isCanceled != true
            }
        }

    companion object {
        private const val CHUNK = 64 * 1024

        /** What the print system tells the user when the file can't be read or written. */
        const val FAILURE = "The PDF couldn't be printed."
    }
}

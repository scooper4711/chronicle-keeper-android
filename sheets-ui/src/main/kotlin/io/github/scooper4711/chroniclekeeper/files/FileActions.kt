package io.github.scooper4711.chroniclekeeper.files

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import io.github.scooper4711.chroniclekeeper.device.pdf.PdfPrintAdapter
import io.github.scooper4711.chroniclekeeper.screens.FileActionResult
import io.github.scooper4711.chroniclekeeper.screens.PdfText
import java.io.File

/**
 * Open, Share and Print of a PDF the app keeps (the Swift's `BoonFileButtons`, `ChronicleMenu` and `BoonPrinter`).
 * Open and Share hand the file to another app through the app's `FileProvider`, which serves only the folders in
 * `PdfFolders`; Print gives it to the print system. A file outside those folders is refused: nothing happens, and
 * the result says so. `start` starts an activity, the context's by default.
 *
 * `context` must be an activity's: `PrintManager.print` throws `IllegalStateException` from any other context (the
 * viewer passes `LocalContext`, its activity).
 */
class FileActions(private val context: Context, private val start: (Intent) -> Unit = context::startActivity) {
    /** Offers the file to the apps that open PDFs. */
    fun open(file: File): FileActionResult = when {
        !hasPdfApp(file) -> FileActionResult.NO_APP
        else -> send(file, ::openChooser)
    }

    /** Offers the file, of this MIME type (a PDF unless said), to the apps that take a file to send on. */
    fun share(file: File, mimeType: String = PDF): FileActionResult = send(file) { shareChooser(it, mimeType) }

    /**
     * Prints the file: the print system's own dialog shows, with `jobName` as the job's name (the file's title) and
     * `pageCount` the PDF's pages where they are known.
     */
    fun print(file: File, jobName: String, pageCount: Int = PrintDocumentInfo.PAGE_COUNT_UNKNOWN): FileActionResult {
        val manager = context.getSystemService(PrintManager::class.java) ?: return FileActionResult.NO_APP
        manager.print(jobName, PdfPrintAdapter(file, jobName, pageCount), null)
        return FileActionResult.DONE
    }

    /** The chooser for Open: a view of the file as a PDF, for the chosen app to read. */
    fun openChooser(file: File): Intent = Intent.createChooser(viewIntent(file), null)

    private fun viewIntent(file: File): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uriOf(file), PDF)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /** The chooser for Share: the file and nothing else, with a read grant that reaches the chosen app. */
    fun shareChooser(file: File, mimeType: String = PDF): Intent {
        val uri = uriOf(file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // So the read grant reaches the app the user chooses.
        send.clipData = ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, PdfText.SHARE_TITLE)
    }

    /** The content address of `file`; an `IllegalArgumentException` for a file outside the provider's folders. */
    private fun uriOf(file: File): Uri =
        FileProvider.getUriForFile(context, PdfFolders.authority(context.packageName), file)

    /** Whether some app can show a PDF; a file outside the folders counts as yes, so `send` refuses it. */
    private fun hasPdfApp(file: File): Boolean = try {
        viewIntent(file).resolveActivity(context.packageManager) != null
    } catch (_: IllegalArgumentException) {
        true
    }

    private fun send(file: File, chooser: (File) -> Intent): FileActionResult {
        val intent = try {
            chooser(file)
        } catch (_: IllegalArgumentException) {
            // The provider's own refusal; the path is not logged or shown.
            return FileActionResult.REFUSED
        }
        return try {
            start(intent)
            FileActionResult.DONE
        } catch (_: ActivityNotFoundException) {
            FileActionResult.NO_APP
        }
    }

    private companion object {
        const val PDF = "application/pdf"
    }
}

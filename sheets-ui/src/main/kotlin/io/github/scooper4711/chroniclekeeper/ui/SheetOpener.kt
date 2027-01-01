package io.github.scooper4711.chroniclekeeper.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import io.github.scooper4711.chroniclekeeper.files.FileActions
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.CharacterSheetText
import io.github.scooper4711.chroniclekeeper.screens.FileActionResult
import io.github.scooper4711.chroniclekeeper.screens.PageFailure
import io.github.scooper4711.chroniclekeeper.screens.SheetState
import java.io.File

/**
 * Opens a character's sheet as the header and the row do (`CharacterSheetOpenButton`): a link in the browser, a PDF
 * in the app's own viewer (`showPdf` shows it), and a Foundry export is shared instead, as nothing on a phone can
 * usefully show one. What can't be done shows in the status bar, as a failed change does.
 */
class SheetOpener(
    private val context: Context,
    private val screen: CharacterPageScreen,
    private val showPdf: (File) -> Unit
) {
    fun open(sheet: SheetState) {
        when (sheet) {
            is SheetState.Link -> if (sheet.canOpen) openLink(sheet.address)
            is SheetState.Stored -> openFile(sheet.file)
            is SheetState.Empty -> Unit
        }
    }

    /** Offers the file to the apps that take a file to send on. */
    fun share(file: CharacterSheetFile) =
        report(FileActions(context).share(file.file, CharacterSheetText.mimeType(file.kind)), PageFailure.NotHandedOn)

    /** Shows a PDF the app keeps (a boon's) in the app's own viewer. */
    fun view(file: File) = showPdf(file)

    /** Offers a PDF the app keeps to the apps that take a file to send on. */
    fun sharePdf(file: File) = report(FileActions(context).share(file), PageFailure.BoonNotHandedOn)

    /** Prints a PDF the app keeps, with its name as the job's. */
    fun printPdf(file: File) =
        report(FileActions(context).print(file, file.nameWithoutExtension), PageFailure.BoonNotHandedOn)

    /** What can't be done shows in the status bar, as a failed change does. */
    private fun report(result: FileActionResult, failure: PageFailure) {
        if (result != FileActionResult.DONE) screen.reportFailure(failure)
    }

    private fun openFile(file: CharacterSheetFile) {
        if (file.kind == CharacterSheetFile.Kind.Pdf) showPdf(file.file) else share(file)
    }

    private fun openLink(address: String) = openInBrowser(context, screen, address)
}

/** Opens `address` in the browser; with none on the device, the status bar says so. */
fun openInBrowser(context: Context, screen: CharacterPageScreen, address: String) {
    try {
        // Android matches schemes by case: "HTTPS://" would find no browser.
        val uri = address.toUri().normalizeScheme()
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        screen.reportFailure(PageFailure.NoBrowser)
    }
}

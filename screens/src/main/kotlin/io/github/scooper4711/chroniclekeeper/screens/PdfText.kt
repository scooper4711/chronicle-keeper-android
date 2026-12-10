package io.github.scooper4711.chroniclekeeper.screens

/** What happened when the user asked to open, share or print a PDF. */
enum class FileActionResult {
    /** The request went to the system. */
    DONE,

    /** No app on the device opens PDFs. */
    NO_APP,

    /** The file is not one of the folders the app hands on from. */
    REFUSED
}

/**
 * The words of the PDF viewer that the screens decide or the file actions show: the labels ("Open", "Share", "Print"),
 * their descriptions and "Page 1 of 3" are the app module's string resources.
 */
object PdfText {
    /** What replaces the pages of a file that can't be shown. */
    const val UNREADABLE = "This PDF can't be shown."

    /** What an Open request says when no app handles PDFs. */
    const val NO_APP = "No app on this device opens PDFs."

    /** What a request says when the file is not one the app may hand on. */
    const val REFUSED = "This PDF can't be handed on."

    /** The chooser's title when sharing. */
    const val SHARE_TITLE = "Share"

    /** The message a result calls for, or an empty text when there is nothing to say. */
    fun message(result: FileActionResult): String = when (result) {
        FileActionResult.DONE -> ""
        FileActionResult.NO_APP -> NO_APP
        FileActionResult.REFUSED -> REFUSED
    }
}

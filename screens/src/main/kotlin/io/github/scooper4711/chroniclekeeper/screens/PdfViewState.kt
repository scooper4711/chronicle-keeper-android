package io.github.scooper4711.chroniclekeeper.screens

/** Why a PDF could not be opened, as the device reports it, without Android's types. */
enum class PdfFailure {
    /** The file is not a PDF the renderer can read (an `IOException`). */
    DAMAGED,

    /** The PDF is password protected, or the system refused to read it (a `SecurityException`). */
    PROTECTED
}

/** What opening a PDF file came to, as plain values the device hands over. */
sealed interface PdfOpening {
    /** There is no such file. */
    data object Missing : PdfOpening

    /** The file opened and has `pageCount` pages. */
    data class Opened(val pageCount: Int) : PdfOpening

    /** The renderer refused the file. */
    data class Failed(val reason: PdfFailure) : PdfOpening
}

/** What the PDF viewer shows: a wait, the pages, or why there are none. */
sealed interface PdfViewState {
    /** The file is being opened. */
    data object Loading : PdfViewState

    /** The file has `count` pages, at least one. */
    data class Pages(val count: Int) : PdfViewState

    /** The file can't be shown; `message` says so to the user, without a path or the failure's own words. */
    data class Unreadable(val message: String) : PdfViewState

    /**
     * Whether Open, Share and Print may hand the file on: only once it has opened with pages. While it loads, or when
     * it is damaged or missing, another app or the printer would get nothing it can read.
     */
    val canHandOn: Boolean
        get() = this is Pages

    /** The page count where it is known, else `unknown` (what a print job is told). */
    fun pageCount(unknown: Int): Int = if (this is Pages) count else unknown

    companion object {
        /** The state that follows opening a file: a file with no pages is as unreadable as a damaged one. */
        fun of(opening: PdfOpening): PdfViewState = when (opening) {
            PdfOpening.Missing, is PdfOpening.Failed -> Unreadable(PdfText.UNREADABLE)
            is PdfOpening.Opened ->
                if (opening.pageCount > 0) Pages(opening.pageCount) else Unreadable(PdfText.UNREADABLE)
        }
    }
}

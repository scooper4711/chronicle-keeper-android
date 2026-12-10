package io.github.scooper4711.chroniclekeeper.device.pdf

/** The words on the demo's PDFs, apart from the drawing, so they can be checked without Android. */
object DemoPdfText {
    /** A demo boon's page: its name and description, and a note that it is a demo (the Swift's `pdf(title:text:)`). */
    fun boon(title: String, text: String): String = "$title\n\n$text\n\nDemo boon: not a real Organized Play document."

    /**
     * The demo note: the text's last line. The Swift's text frame cuts a text that is too tall off at the bottom
     * margin, note and all; here the note is always kept (see `noteTop`).
     */
    fun note(text: String): String = text.substringAfterLast('\n')

    /** The text above the note, up to and including the line break that precedes it. */
    fun aboveNote(text: String): String = text.substring(0, text.length - note(text).length)

    /**
     * Where the note starts when the whole text is taller than the space inside the margins: at the bottom of that
     * space, in points from the top margin, or at the top for a note taller than the space. The text above the note
     * is cut off there.
     */
    fun noteTop(noteHeight: Float, available: Float): Float = (available - noteHeight).coerceAtLeast(0f)
}

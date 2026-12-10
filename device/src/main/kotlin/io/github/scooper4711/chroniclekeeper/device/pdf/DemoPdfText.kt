package io.github.scooper4711.chroniclekeeper.device.pdf

/** The words on the demo's PDFs, apart from the drawing, so they can be checked without Android. */
object DemoPdfText {
    /** A demo boon's page: its name and description, and a note that it is a demo (the Swift's `pdf(title:text:)`). */
    fun boon(title: String, text: String): String = "$title\n\n$text\n\nDemo boon: not a real Organized Play document."
}

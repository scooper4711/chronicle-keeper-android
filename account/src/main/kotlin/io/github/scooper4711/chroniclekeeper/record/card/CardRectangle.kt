package io.github.scooper4711.chroniclekeeper.record.card

/**
 * A rectangle with its origin at the top left and its y axis pointing down, as an Android bitmap has it (the Swift's
 * `CGRect` has its origin at the bottom left of a PDF page). In pixels of a picture or in points of a page.
 */
data class CardRectangle(val x: Double, val y: Double, val width: Double, val height: Double) {
    /** The y of the rectangle's bottom edge. */
    val maxY: Double
        get() = y + height
}

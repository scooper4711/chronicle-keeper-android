package io.github.scooper4711.chroniclekeeper.screens

/**
 * How far a PDF's pages are zoomed and where they sit: a pinch zooms from 1x to 4x about the middle of the view, a
 * drag moves the page sideways and a double tap returns to 1x. The offsets are those of the zoomed content's top left
 * corner, in pixels, never positive: a zoomed page never leaves a gap at an edge. Going up and down is the list's
 * scrolling (`scrollFor`).
 */
data class PdfZoom(val scale: Float = MIN, val offsetX: Float = 0f, val offsetY: Float = 0f) {
    val isZoomed: Boolean
        get() = scale > MIN

    /** This zoom after a pinch by `factor` about the middle of a view of `width` by `height` pixels. */
    fun zoomed(factor: Float, width: Float, height: Float): PdfZoom {
        val newScale = (scale * factor).coerceIn(MIN, MAX)
        if (newScale == MIN) return RESET
        val ratio = newScale / scale
        return PdfZoom(
            newScale,
            keptInside(width / 2 - (width / 2 - offsetX) * ratio, width, newScale),
            keptInside(height / 2 - (height / 2 - offsetY) * ratio, height, newScale)
        )
    }

    /** This zoom after a drag of `deltaX` pixels: only sideways, and only while zoomed. */
    fun panned(deltaX: Float, width: Float): PdfZoom =
        if (isZoomed) copy(offsetX = keptInside(offsetX + deltaX, width, scale)) else this

    /** How far the list scrolls for a drag of `deltaY` pixels: against the drag, in the content's own pixels. */
    fun scrollFor(deltaY: Float): Float = -deltaY / scale

    private fun keptInside(offset: Float, size: Float, scale: Float): Float = offset.coerceIn(size * (1 - scale), 0f)

    companion object {
        const val MIN = 1f
        const val MAX = 4f

        /** Life size: where a double tap returns to. */
        val RESET = PdfZoom()
    }
}

package io.github.scooper4711.chroniclekeeper.device.pdf

/** A PDF page's size in points, and the size of the bitmap it is drawn into. */
data class PdfPageSize(val width: Int, val height: Int) {
    /**
     * The page's height for a bitmap `pixels` wide, in the page's own proportions: at least one pixel, and at most
     * `Int.MAX_VALUE` rather than a height that wraps around.
     */
    fun heightFor(pixels: Int): Int {
        if (width <= 0) return 1
        val exact = Math.round(pixels.toLong() * height.toDouble() / width)
        return exact.coerceIn(1, Int.MAX_VALUE.toLong()).toInt()
    }

    /**
     * The width of the bitmap for a column `columnPixels` wide: the column's, at most `MAX_WIDTH`, and narrower still
     * where the page is so tall that the bitmap would pass `MAX_PIXELS` (the page is then softer, not refused).
     */
    fun bitmapWidthFor(columnPixels: Int): Int {
        val width = bitmapWidth(columnPixels)
        if (width.toLong() * heightFor(width) <= MAX_PIXELS) return width
        val fitting = Math.sqrt(MAX_PIXELS.toDouble() * this.width / height).toInt()
        return fitting.coerceIn(1, width)
    }

    /**
     * Width over height, for the room a page takes before it is drawn; a letter page's where the size is unknown. At
     * least `NARROWEST_RATIO`: a screen can't lay out a page hundreds of times as tall as it is wide.
     */
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) maxOf(NARROWEST_RATIO, width.toFloat() / height) else LETTER_RATIO

    companion object {
        private const val LETTER_RATIO = 612f / 792f

        /** Compose refuses a height of 262,143 pixels: this keeps a page below it on a screen 5,000 pixels wide. */
        const val NARROWEST_RATIO = 1f / 50

        /**
         * The widest bitmap made for a page: a tablet's column at 4x zoom would otherwise take hundreds of
         * megabytes (2048 x 2650 pixels is about 22 MB for a letter page).
         */
        const val MAX_WIDTH = 2048

        /**
         * The most pixels in one page's bitmap, about 64 MB: Android refuses to draw a bitmap past about 100 MB, and a
         * page much taller than it is wide would pass that at `MAX_WIDTH`.
         */
        const val MAX_PIXELS = 16_000_000L

        /** The width of the bitmap for a column `columnPixels` wide: the column's, between 1 and `MAX_WIDTH`. */
        fun bitmapWidth(columnPixels: Int): Int = columnPixels.coerceIn(1, MAX_WIDTH)
    }
}

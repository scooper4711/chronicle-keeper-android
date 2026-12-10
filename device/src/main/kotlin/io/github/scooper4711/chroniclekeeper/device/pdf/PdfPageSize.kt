package io.github.scooper4711.chroniclekeeper.device.pdf

/** A PDF page's size in points, and the size of the bitmap it is drawn into. */
data class PdfPageSize(val width: Int, val height: Int) {
    /** The page's height for a bitmap `pixels` wide, in the page's own proportions, at least one pixel. */
    fun heightFor(pixels: Int): Int =
        if (width <= 0) 1 else Math.round(pixels.toLong() * height.toDouble() / width).toInt().coerceAtLeast(1)

    /** Width over height, for the room a page takes before it is drawn; a letter page's where the size is unknown. */
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) width.toFloat() / height else LETTER_RATIO

    companion object {
        private const val LETTER_RATIO = 612f / 792f

        /**
         * The widest bitmap made for a page: a tablet's column at 4x zoom would otherwise take hundreds of
         * megabytes (2048 x 2650 pixels is about 22 MB for a letter page).
         */
        const val MAX_WIDTH = 2048

        /** The width of the bitmap for a column `columnPixels` wide: the column's, between 1 and `MAX_WIDTH`. */
        fun bitmapWidth(columnPixels: Int): Int = columnPixels.coerceIn(1, MAX_WIDTH)
    }
}

package io.github.scooper4711.chroniclekeeper.device.image

/** How a picture is cut down to a portrait: the arithmetic of `PortraitPng`, which needs no Android. */
object PortraitSizing {
    /** The longest side a portrait keeps, in pixels (`PortraitStore.maximumSide` in the Swift). */
    const val MAXIMUM_SIDE = 512

    /** A picture's width and height, in pixels. */
    data class Size(val width: Int, val height: Int) {
        val longestSide: Int
            get() = maxOf(width, height)
    }

    /**
     * The power of two a decoder may divide a picture by while its longest side stays at `maximum` or more, so that
     * a large photo is never decoded in full (the scale after it does the rest).
     */
    fun sampleSize(size: Size, maximum: Int = MAXIMUM_SIDE): Int {
        var sample = 1
        while (size.longestSide / (sample * 2) >= maximum) sample *= 2
        return sample
    }

    /** The size with its longest side cut to `maximum`, in proportion; a smaller picture is not enlarged. */
    fun fit(size: Size, maximum: Int = MAXIMUM_SIDE): Size {
        if (size.longestSide <= maximum) return size
        val factor = maximum.toDouble() / size.longestSide
        return Size(scaled(size.width, factor), scaled(size.height, factor))
    }

    private fun scaled(side: Int, factor: Double): Int = maxOf(1, Math.round(side * factor).toInt())
}

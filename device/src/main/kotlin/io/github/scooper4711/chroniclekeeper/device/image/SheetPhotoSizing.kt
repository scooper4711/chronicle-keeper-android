package io.github.scooper4711.chroniclekeeper.device.image

/** How far a photo of a paper sheet is cut down: the arithmetic of `SheetPhoto`, which needs no Android. */
internal object SheetPhotoSizing {
    /** The longer side a photo keeps, in pixels: about 280 for each inch of a letter-size sheet, a scanner's detail. */
    const val MAXIMUM_SIDE = 3072

    /** The longest side that is decoded, in pixels. At 4 bytes for each pixel, a photo then takes 64 MB at most. */
    private const val DECODED_SIDE = MAXIMUM_SIDE * 3 / 2

    /**
     * The power of two the decoder divides a photo by, so that its longer side is `DECODED_SIDE` at most. A photo a
     * little above that keeps three quarters of `MAXIMUM_SIDE`, about 210 pixels an inch, which still reads well.
     */
    fun sampleSize(longerSide: Int): Int {
        var sample = 1
        while (longerSide / sample > DECODED_SIDE) sample *= 2
        return sample
    }

    /** What the decoded photo is scaled by: 1 for one that is small enough, as no photo is enlarged. */
    fun scale(longerSide: Int): Float = minOf(1f, MAXIMUM_SIDE.toFloat() / longerSide)
}

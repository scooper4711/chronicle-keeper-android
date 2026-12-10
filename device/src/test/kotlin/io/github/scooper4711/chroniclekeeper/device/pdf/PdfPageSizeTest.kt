package io.github.scooper4711.chroniclekeeper.device.pdf

import kotlin.test.Test
import kotlin.test.assertEquals

class PdfPageSizeTest {
    private val letter = PdfPageSize(612, 792)

    @Test
    fun theHeightKeepsThePagesProportions() {
        assertEquals(1294, letter.heightFor(1000))
        assertEquals(792, letter.heightFor(612))
    }

    @Test
    fun aPageIsNeverLessThanOnePixelHigh() {
        assertEquals(1, PdfPageSize(1000, 1).heightFor(10))
        assertEquals(1, PdfPageSize(0, 0).heightFor(100))
    }

    @Test
    fun theBitmapIsAsWideAsTheColumnUpToTheLimit() {
        assertEquals(1080, PdfPageSize.bitmapWidth(1080))
        assertEquals(2048, PdfPageSize.bitmapWidth(2048))
        assertEquals(2048, PdfPageSize.bitmapWidth(5000))
    }

    @Test
    fun theBitmapIsAtLeastOnePixelWide() {
        assertEquals(1, PdfPageSize.bitmapWidth(0))
        assertEquals(1, PdfPageSize.bitmapWidth(-5))
    }

    @Test
    fun theRatioIsWidthOverHeightOrALetterPagesWhereUnknown() {
        assertEquals(0.5f, PdfPageSize(100, 200).aspectRatio)
        assertEquals(612f / 792f, PdfPageSize(0, 0).aspectRatio)
    }
}

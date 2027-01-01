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
    fun anImpossiblyTallPagesHeightStopsAtTheLargestIntInsteadOfWrapping() {
        assertEquals(Int.MAX_VALUE, PdfPageSize(1, Int.MAX_VALUE).heightFor(2048))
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
    fun anOrdinaryPageKeepsTheColumnsWidth() {
        assertEquals(1080, letter.bitmapWidthFor(1080))
        assertEquals(2048, letter.bitmapWidthFor(5000))
    }

    @Test
    fun aVeryTallPageIsMadeNarrowerToStayUnderThePixelLimit() {
        val strip = PdfPageSize(612, 792 * 20)
        val width = strip.bitmapWidthFor(2048)
        assert(width < 2048) { "width $width" }
        assert(width.toLong() * strip.heightFor(width) <= PdfPageSize.MAX_PIXELS) { "pixels at width $width" }
        assert(width > 600) { "not narrower than needed: $width" }
    }

    @Test
    fun anImpossiblyTallPageIsStillAtLeastOnePixelWide() {
        assertEquals(1, PdfPageSize(1, Int.MAX_VALUE).bitmapWidthFor(2048))
    }

    @Test
    fun theRatioIsWidthOverHeightOrALetterPagesWhereUnknown() {
        assertEquals(0.5f, PdfPageSize(100, 200).aspectRatio)
        assertEquals(612f / 792f, PdfPageSize(0, 0).aspectRatio)
    }

    @Test
    fun anImpossiblyTallPageTakesNoMoreRoomThanAScreenCanLayOut() {
        for (page in listOf(PdfPageSize(1, 14_400), PdfPageSize(1, Int.MAX_VALUE), PdfPageSize(612, 792 * 1_000))) {
            assertEquals(PdfPageSize.NARROWEST_RATIO, page.aspectRatio, "$page")
            val heightOnTheWidestScreen = 5_000 / page.aspectRatio
            assert(heightOnTheWidestScreen < 262_143) { "$page is $heightOnTheWidestScreen high" }
        }
    }
}

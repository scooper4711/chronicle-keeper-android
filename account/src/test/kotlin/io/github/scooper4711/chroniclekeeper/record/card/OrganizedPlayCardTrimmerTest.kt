package io.github.scooper4711.chroniclekeeper.record.card

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The card's arithmetic: where the card is in a page, from the ink on it (`OrganizedPlayCardTrimmerTests`). */
class OrganizedPlayCardTrimmerTest {
    /** A white picture with a gray rectangle (in pixels, from the top left corner) of `gray` in it. */
    private fun picture(width: Int, height: Int, ink: CardRectangle? = null, gray: Int = 77): GrayPicture {
        val bytes = ByteArray(width * height) { 0xFF.toByte() }
        if (ink != null) {
            for (row in ink.y.toInt() until ink.maxY.toInt()) {
                val columns = ink.x.toInt() until (ink.x + ink.width).toInt()
                for (column in columns) bytes[row * width + column] = gray.toByte()
            }
        }
        return GrayPicture(width, height, bytes)
    }

    @Test
    fun keepsInkTallerThanACard() {
        val card = OrganizedPlayCardTrimmer.cardBounds(CardRectangle(10.0, 100.0, 100.0, 80.0))
        assertEquals(CardRectangle(10.0, 100.0, 100.0, 80.0), card)
    }

    @Test
    fun inkWiderThanACardGrowsDownwardFromItsTop() {
        // 100 wide holds a card 57.14 tall; the ink is 40, so the card reaches below it, not above. A flip would put
        // the card's bottom at the ink's bottom (90), not its top at the ink's top (50).
        val card = assertNotNull(OrganizedPlayCardTrimmer.cardBounds(CardRectangle(10.0, 50.0, 100.0, 40.0)))
        assertEquals(50.0, card.y)
        assertEquals(100.0 / OrganizedPlayCardTrimmer.CARD_ASPECT_RATIO, card.height)
        assertEquals(10.0, card.x)
        assertEquals(100.0, card.width)
    }

    @Test
    fun aRectangleWithoutWidthOrHeightHasNoCard() {
        assertNull(OrganizedPlayCardTrimmer.cardBounds(CardRectangle(0.0, 0.0, 0.0, 10.0)))
        assertNull(OrganizedPlayCardTrimmer.cardBounds(CardRectangle(0.0, 0.0, 10.0, 0.0)))
    }

    @Test
    fun aBlankPictureHasNoInk() {
        assertNull(picture(20, 10).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
        assertNull(OrganizedPlayCardTrimmer.inkBounds(picture(20, 10)))
        assertNull(OrganizedPlayCardTrimmer.cardBounds(picture(20, 10)))
        assertNull(GrayPicture(0, 0, ByteArray(0)).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
    }

    @Test
    fun onePixelOfInkIsFound() {
        val found = picture(8, 6, CardRectangle(3.0, 4.0, 1.0, 1.0)).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD)
        assertEquals(CardRectangle(3.0, 4.0, 1.0, 1.0), found)
    }

    @Test
    fun aRectangleOfInkIsFoundFromTheTopLeft() {
        val ink = CardRectangle(2.0, 1.0, 5.0, 3.0)
        assertEquals(ink, picture(12, 9, ink).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
    }

    @Test
    fun theThresholdsEdgeIs244ForInkAnd245ForPaper() {
        val ink = CardRectangle(1.0, 1.0, 2.0, 2.0)
        assertEquals(ink, picture(6, 6, ink, gray = 244).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
        assertNull(picture(6, 6, ink, gray = 245).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
    }

    @Test
    fun aLightPixelAndADarkOneAreToldApartAsUnsignedBytes() {
        // 200 is -56 as a signed byte: it must still be ink, and 250 (-6) must not be.
        val ink = CardRectangle(0.0, 0.0, 1.0, 1.0)
        assertEquals(ink, picture(3, 3, ink, gray = 200).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
        assertNull(picture(3, 3, ink, gray = 250).inkBounds(OrganizedPlayCardTrimmer.INK_THRESHOLD))
    }

    @Test
    fun inkIsMeasuredInPointsFromThePagesTopLeftCorner() {
        // At two pixels to the point: 504 x 270 pixels of ink at (126, 20) is 252 x 135 points at (63, 10).
        val page = picture(1224, 1584, CardRectangle(126.0, 20.0, 504.0, 270.0))
        assertEquals(CardRectangle(63.0, 10.0, 252.0, 135.0), OrganizedPlayCardTrimmer.inkBounds(page))
    }

    @Test
    fun theCardOfALetterPageIsAsTallAsItsShapeAndHangsFromTheInkTop() {
        // Ink of 252 x 135 points, 17 points below the page's top: the card is 252 x 144 points from the same top.
        val page = picture(1224, 1584, CardRectangle(126.0, 34.0, 504.0, 270.0))
        val card = assertNotNull(OrganizedPlayCardTrimmer.cardBounds(page))
        assertEquals(CardRectangle(63.0, 17.0, 252.0, 144.0), card)
    }

    @Test
    fun aPictureNeedsAByteForEveryPixel() {
        assertFailsWith<IllegalArgumentException> { GrayPicture(3, 3, ByteArray(8)) }
    }
}

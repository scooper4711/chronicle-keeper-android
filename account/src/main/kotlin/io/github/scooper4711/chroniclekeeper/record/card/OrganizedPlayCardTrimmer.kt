package io.github.scooper4711.chroniclekeeper.record.card

/**
 * The arithmetic of trimming paizo.com's ID card PDF, a Letter page with the card in its top left corner, down to the
 * card (the Swift's `OrganizedPlayCardTrimmer`; the device module draws the page and the new PDF).
 *
 * The card is found where the page has ink, not at a fixed place, so a card with another title or a page laid out
 * anew still comes out whole. The card's own white bottom has no ink, so the found area is made as tall as a
 * 3.5 x 2 inch card from its top edge.
 *
 * Everything here is top down, as the bitmaps are; the Swift works bottom up, as a PDF page's coordinates go. So the
 * card hangs from the ink's top edge, its smaller y, where the Swift's grows down from the ink's `maxY`.
 */
object OrganizedPlayCardTrimmer {
    /** A wallet card's width over its height: 3.5 by 2 inches. */
    const val CARD_ASPECT_RATIO = 3.5 / 2

    /** Pixels per point of the picture that ink is looked for in. */
    const val SCALE = 2.0

    /** A pixel darker than this, of 255, is ink. */
    const val INK_THRESHOLD = 245

    /**
     * The card that holds the ink: as wide as the ink, and at least as tall as a card that wide, from the top. Null
     * for a rectangle without width or height.
     */
    fun cardBounds(ink: CardRectangle): CardRectangle? {
        if (ink.width <= 0 || ink.height <= 0) return null
        val height = maxOf(ink.height, ink.width / CARD_ASPECT_RATIO)
        return CardRectangle(ink.x, ink.y, ink.width, height)
    }

    /**
     * Where the page has ink, in the page's points counted from its top left corner; null for a blank page.
     * `picture` is the page drawn `SCALE` pixels to the point. The Swift adds the page box's origin here, as PDFKit
     * counts from the page's coordinates; the renderer on Android draws the page's box from its own corner.
     */
    fun inkBounds(picture: GrayPicture): CardRectangle? = picture.inkBounds(INK_THRESHOLD)?.let { found ->
        CardRectangle(found.x / SCALE, found.y / SCALE, found.width / SCALE, found.height / SCALE)
    }

    /** The card of a page drawn in `picture`, in points from the page's top left corner; null for a blank page. */
    fun cardBounds(picture: GrayPicture): CardRectangle? = inkBounds(picture)?.let(::cardBounds)
}

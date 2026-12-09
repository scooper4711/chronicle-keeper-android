package io.github.scooper4711.chroniclekeeper.record.wealth

import kotlin.test.Test
import kotlin.test.assertEquals

class LinkedLegalityTest {
    private val link = AccessLink(LinkFactory.cannon)

    @Test
    fun aWarningGivesEachReason() {
        val text = PurchaseLegality.warning(listOf(LegalityMark.NotCommon(Rarity.Uncommon)))
        assertEquals(
            "This purchase may not be Society legal. " +
                "Uncommon: needs Access, such as from a boon or a Chronicle Sheet.",
            text
        )
    }

    @Test
    fun aLinkSaysWhatItWaivesAndWhoseItIs() {
        val marks = listOf(LegalityMark.AboveLevel(5, 2), LegalityMark.NotCommon(Rarity.Rare))
        val text = PurchaseLegality.explanation(marks, link)
        assertEquals(
            "Level 5: above the highest item level the character could buy here (2), allowed by " +
                "Sample Friend's boon #6-00: Sample Boon. " +
                "Rare: Access from Sample Friend's boon #6-00: Sample Boon.",
            text
        )
    }

    @Test
    fun aLinkOnAPurchaseWithoutMarksOnlyNamesItself() {
        assertEquals(
            "Linked to Sample Friend's boon #6-00: Sample Boon.",
            PurchaseLegality.explanation(emptyList(), link)
        )
    }
}

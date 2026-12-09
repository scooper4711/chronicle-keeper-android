package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PurchaseLegalityTest {
    private fun item(level: Int, rarity: Rarity = Rarity.Common): Purchase =
        Purchase(name = "Thing", level = level, rarity = rarity, unitPrice = 100)

    private fun marks(purchase: Purchase, characterLevel: Int): List<LegalityMark> =
        PurchaseLegality.marks(purchase, characterLevel, Campaign.Pathfinder2)

    @Test
    fun aFirstLevelCharacterMayBuySecondLevelItems() {
        assertEquals(2, PurchaseLegality.itemLevelLimit(1))
        assertTrue(marks(item(level = 2), characterLevel = 1).isEmpty())
        assertEquals(listOf<LegalityMark>(LegalityMark.AboveLevel(3, 2)), marks(item(level = 3), characterLevel = 1))
    }

    @Test
    fun itemsAboveTheCharactersLevelAreMarked() {
        assertTrue(marks(item(level = 5), characterLevel = 5).isEmpty())
        assertEquals(listOf<LegalityMark>(LegalityMark.AboveLevel(6, 5)), marks(item(level = 6), characterLevel = 5))
    }

    @Test
    fun itemsThatArentCommonAreMarkedWithTheReason() {
        val marks = marks(item(level = 1, rarity = Rarity.Uncommon), characterLevel = 1)
        assertEquals(listOf<LegalityMark>(LegalityMark.NotCommon(Rarity.Uncommon)), marks)
        assertEquals("Uncommon: needs Access, such as from a boon or a Chronicle Sheet.", marks[0].explanation)
        assertTrue(LegalityMark.AboveLevel(5, 2).explanation.contains("(2)"))
    }

    @Test
    fun anUnknownRarityReadsAsUncommon() {
        assertEquals(listOf(Rarity.Rare, Rarity.Uncommon), listOf("Rare", "mythic").map(Rarity::parse))
    }

    @Test
    fun aPurchaseWithBothMarksGetsBothInOrder() {
        val marks = marks(item(level = 9, rarity = Rarity.Rare), characterLevel = 5)
        assertEquals(listOf(LegalityMark.AboveLevel(9, 5), LegalityMark.NotCommon(Rarity.Rare)), marks)
        assertEquals("This purchase may not be Society legal. ${marks[0].explanation} ${marks[1].explanation}",
            PurchaseLegality.warning(marks))
    }
}

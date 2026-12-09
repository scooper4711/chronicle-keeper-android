package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The items every Pathfinder Society character has Access to (R5.7), and the ones that still need it. The item
 * names are the ones the access table holds, which the tests look up: the table's names are kept as they are.
 */
class SocietyAccessTest {
    private fun purchase(name: String, id: String = "", rarity: Rarity = Rarity.Uncommon): Purchase =
        Purchase(itemID = id, name = name, level = 2, rarity = rarity, unitPrice = 2_800)

    private fun marks(purchase: Purchase, campaign: Campaign = Campaign.Pathfinder2): List<LegalityMark> =
        PurchaseLegality.marks(purchase, 5, campaign)

    private val notCommon = listOf<LegalityMark>(LegalityMark.NotCommon(Rarity.Uncommon))

    private val hummingbird: String
        get() = SocietyAccess.table.firstOrNull { it.name == "Hummingbird Wayfinder" }?.ids?.firstOrNull() ?: ""

    @Test
    fun theSocietyGuidesAeonStonesAndWayfindersNeedNoAccess() {
        assertTrue(marks(purchase("Aeon Stone (Agate Ellipsoid)", id = "pf2e/47FmnpSOE96SJ8H4")).isEmpty())
        assertTrue(marks(purchase("Hummingbird Wayfinder", id = hummingbird)).isEmpty())
    }

    @Test
    fun theWayfinderNeedsNoAccess() {
        val wayfinder = assertNotNull(SocietyAccess.table.firstOrNull { it.name == "Wayfinder" })
        assertTrue(wayfinder.ids.isNotEmpty())
        assertTrue(wayfinder.ids.all { marks(purchase("Wayfinder", id = it)).isEmpty() })
    }

    /** The Core Rulebook's and GM Core's aeon stones are uncommon with no Society access. */
    @Test
    fun otherAeonStonesStillNeedAccess() {
        assertEquals(notCommon, marks(purchase("Aeon Stone (Tourmaline Sphere)", id = "pf2e/tourmaline")))
        assertEquals(notCommon, marks(purchase("Aeon Stone (Tourmaline Sphere)")))
    }

    /** Limited items need a boon, however common: the Chronicler and Razmiri wayfinders are left out. */
    @Test
    fun limitedWayfindersStillNeedAccess() {
        assertFalse("chronicler wayfinder" in SocietyAccess.names)
        assertFalse("razmiri wayfinder" in SocietyAccess.names)
        assertEquals(notCommon, marks(purchase("Chronicler Wayfinder")))
    }

    @Test
    fun anItemTypedByHandIsKnownByItsName() {
        assertTrue(marks(purchase("  hummingbird   WAYFINDER ")).isEmpty())
        assertTrue(marks(purchase("Thieves\u2019 Tools (Concealable)")).isEmpty())
    }

    /** An item from the data is known by its ID, so another printing with the same name isn't let through. */
    @Test
    fun anItemFromTheDataIsKnownByItsID() {
        assertEquals(notCommon, marks(purchase("Hummingbird Wayfinder", id = "pf2e/someOtherPrinting")))
    }

    @Test
    fun onlyPathfinderSocietySecondEditionHasThem() {
        assertEquals(notCommon, marks(purchase("Hummingbird Wayfinder"), Campaign.Starfinder2))
    }

    @Test
    fun theLevelMarkStays() {
        val high = Purchase(name = "Homeward Wayfinder", level = 9, rarity = Rarity.Uncommon, unitPrice = 1)
        assertEquals(listOf<LegalityMark>(LegalityMark.AboveLevel(9, 5)), marks(high))
    }

    @Test
    fun everyEntryHasANameAndTheIDsAreTheItemDatas() {
        assertTrue(SocietyAccess.table.all { it.name.isNotEmpty() })
        assertTrue(SocietyAccess.itemIDs.all { it.startsWith("pf2e/") })
        assertEquals(64, SocietyAccess.table.size)
    }
}

package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.chroniclekeeper.record.wealth.PricedItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import io.github.scooper4711.chroniclekeeper.screens.PurchaseDraft.PriceNote
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The purchase editor's draft, on made-up items. */
class PurchaseDraftTest {
    private val english = Locale.forLanguageTag("en-US")
    private val rope = PricedItem("item-rope", ItemGame.Pathfinder, "Sample Rope", 0, 5L)
    private val torches = PricedItem("item-torch", ItemGame.Pathfinder, "Sample Torch", 0, 10L, batchSize = 10)
    private val wand = PricedItem("item-wand", ItemGame.Pathfinder, "Sample Wand", 5, 16_000L, rarity = Rarity.Uncommon)
    private val starRope = PricedItem("item-star", ItemGame.Starfinder, "Sample Rope of Stars", 1, 30L)
    private val items = ItemPriceList(listOf(rope, torches, wand, starRope))
    private val newOne = Purchase(name = "", unitPrice = 0, boughtAfter = "9001#1")

    private fun draft(initial: Purchase = newOne, game: ItemGame? = ItemGame.Pathfinder) =
        PurchaseDraft.of(initial, Currency.Gold, game, items, english)

    @Test
    fun aNewPurchaseStartsEmptyAndIsAdded() {
        val draft = draft()
        assertEquals("", draft.name)
        assertEquals("", draft.priceText)
        assertEquals(PurchaseText.ADD, draft.finishLabel)
        assertFalse(draft.canFinish)
        assertNull(draft.finish())
    }

    @Test
    fun anEditedPurchaseStartsWithItsNameAndPriceAndIsSaved() {
        val draft = draft(Purchase(itemID = "item-rope", name = "Sample Rope", unitPrice = 5, quantity = 3))
        assertEquals("Sample Rope", draft.name)
        assertEquals("0.05 gp", draft.priceText)
        assertEquals(3, draft.quantity)
        assertEquals(PurchaseText.SAVE, draft.finishLabel)
        assertTrue(draft.canFinish)
    }

    @Test
    fun typingListsTheGamesItemsThatHaveEveryWord() {
        val draft = draft().typeName("rope")
        assertEquals(listOf(rope), draft.suggestions)
        assertEquals(emptyList(), draft(game = null).typeName("rope").suggestions)
        assertEquals(listOf(starRope), draft(game = ItemGame.Starfinder).typeName("rope").suggestions)
    }

    @Test
    fun pickingAnItemFillsItsNamePriceLevelAndRarity() {
        val draft = draft().typeName("wand").pick(wand)
        assertEquals("Sample Wand", draft.name)
        assertEquals("160 gp", draft.priceText)
        assertEquals(5, draft.item.level)
        assertEquals(Rarity.Uncommon, draft.item.rarity)
        assertFalse(draft.isCustom)
        assertEquals(emptyList(), draft.suggestions)
        assertNull(draft.priceNote)
    }

    @Test
    fun anItemSoldInBatchesIsNamedForItsBatch() {
        val draft = draft().typeName("torch").pickFirst()
        assertEquals("Sample Torch (10)", draft.name)
        assertEquals("0.1 gp for 10", draft().typeName("torch").suggestionRows.single().price)
    }

    @Test
    fun returnWithoutSuggestionsChangesNothing() {
        val draft = draft().typeName("nothing like it")
        assertEquals(draft, draft.pickFirst())
    }

    @Test
    fun renamingAPickedItemMakesItCustomAgain() {
        val draft = draft().pick(rope).typeName("Sample Rope, knotted")
        assertTrue(draft.isCustom)
    }

    @Test
    fun aPriceOtherThanTheItemDatasIsAnOverrideWithAWayBack() {
        val draft = draft().pick(rope).setPriceText("1 gp")
        val note = draft.priceNote as PriceNote.Overridden
        assertEquals("Your price overrides the item data's 0.05 gp.", note.text)
        assertEquals("Use 0.05 gp", note.buttonLabel)
        assertEquals(null, draft.setPriceText(note.catalogText).priceNote)
    }

    @Test
    fun aNameNothingMatchesIsACustomItem() {
        val draft = draft().typeName("A made-up trinket")
        assertEquals(PriceNote.Custom, draft.priceNote)
        assertEquals(PurchaseText.CUSTOM_NOTE, PriceNote.Custom.TEXT)
        assertNull(draft().priceNote)
    }

    @Test
    fun theSuggestionsRowsSayRarityWhereItIsntCommonAndTheLevel() {
        val row = draft().typeName("wand").suggestionRows.single()
        assertEquals("Uncommon", row.rarity)
        assertEquals("Level 5", row.level)
        assertEquals("160 gp", row.price)
        assertNull(draft().typeName("rope").suggestionRows.single().rarity)
    }

    @Test
    fun quantityAndLevelStayInTheirRanges() {
        assertEquals(1, draft().setQuantity(0).quantity)
        assertEquals(999, draft().setQuantity(5_000).quantity)
        assertEquals(0, draft().setLevel(-1).item.level)
        assertEquals(30, draft().setLevel(31).item.level)
        assertEquals(Rarity.Rare, draft().setRarity(Rarity.Rare).item.rarity)
    }

    @Test
    fun finishingKeepsTheTrimmedNameThePriceTypedAndThePurchasesPlace() {
        val sold = Purchase(name = "Sample Rope", unitPrice = 5, boughtAfter = "9001#1").soldAt("9002#2")
        val saved = draft(sold).typeName("  Sample Rope  ").setPriceText("2 sp").setQuantity(4).finish()
        assertEquals("Sample Rope", saved?.name)
        assertEquals(20L, saved?.unitPrice)
        assertEquals(4, saved?.quantity)
        assertEquals(sold.id, saved?.id)
        assertEquals("9002#2", saved?.soldAfter)
        assertEquals("9001#1", saved?.boughtAfter)
    }

    @Test
    fun aPriceThatIsntMoneyOrABlankNameCantBeFinished() {
        assertNull(draft().typeName("Sample Rope").setPriceText("lots").finish())
        assertNull(draft().typeName("   ").setPriceText("1").finish())
    }
}

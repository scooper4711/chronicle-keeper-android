package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthFactory.key
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthFactory.purchase
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class WealthLedgerTest {
    private fun record(
        sessions: Int = 3,
        campaign: Campaign = Campaign.Pathfinder2,
        wealth: CharacterWealth = CharacterWealth(),
        startingLevel: Int = 1
    ) = WealthFactory.record(sessions, campaign, wealth, startingLevel)

    private fun marksOf(id: String, ledger: WealthLedger): List<LegalityMark>? {
        for (line in ledger.groups.flatMap { it.lines }) {
            val entry = line.entry
            if (entry is LedgerLine.Entry.PurchaseMade && entry.purchase.id == id) return entry.marks
        }
        return null
    }

    @Test
    fun theBalanceRunsThroughGoldPurchasesAndSales() {
        val wealth = CharacterWealth(earned = mapOf(key(1) to 1_400L))
            .add(purchase("rope", price = 400))
            .add(purchase("sword", price = 1_000, after = key(1)))
            .sell("rope", after = key(2), order = LedgerOrder((1..3).map(::key)))
        val ledger = WealthLedger(record(wealth = wealth))
        assertEquals(listOf("", key(1), key(2), key(3)), ledger.groups.map { it.id })
        assertEquals(listOf(1_500L, 1_100L), ledger.groups[0].lines.map { it.balance })
        assertEquals(listOf(2_500L, 2_500L, 1_500L), ledger.groups[1].lines.map { it.balance })
        assertEquals(listOf("earned", "earnedIncome", "sale-rope"), ledger.groups[2].lines.map { it.id })
        assertEquals(listOf(1_500L, 1_500L, 1_700L), ledger.groups[2].lines.map { it.balance })
        assertEquals(1_700L, ledger.balance)
        assertEquals(2, ledger.adventuresWithoutGold)
        assertFalse(ledger.isOverspent)
        assertEquals(Currency.Gold, ledger.currency)
    }

    @Test
    fun aFoldedGroupSaysWhatItHoldsAndTheBalanceAfterIt() {
        val wealth = CharacterWealth(earned = mapOf(key(1) to 1_400L))
            .add(purchase("rope", price = 400, after = key(1)))
            .add(purchase("sword", price = 1_000, after = key(1), second = 1))
            .sell("rope", after = key(2), order = LedgerOrder((1..3).map(::key)))
        val ledger = WealthLedger(record(wealth = wealth))
        assertEquals(
            listOf(
                "Nothing bought or sold \u00B7 15 gp", "2 purchases \u00B7 15 gp", "1 sale \u00B7 17 gp",
                "Nothing bought or sold \u00B7 17 gp"
            ),
            ledger.groups.map { it.foldedSummary(Currency.Gold, Locale.US) }
        )
        assertEquals(listOf("start", key(1), key(2), key(3)), ledger.groups.map { it.foldingKey })
    }

    @Test
    fun anEmptyGoldFieldCountsAsNothing() {
        val ledger = WealthLedger(record(sessions = 2))
        assertEquals(LedgerLine.Entry.Earned(null), ledger.groups[1].lines[0].entry)
        assertEquals(0L, ledger.groups[1].lines[0].amount)
        assertEquals(1_500L, ledger.balance)
        assertEquals(2, ledger.adventuresWithoutGold)
    }

    @Test
    fun salesComeBeforePurchasesAfterTheSameAdventure() {
        val wealth = CharacterWealth()
            .add(purchase("old", price = 1_000))
            .add(purchase("new", price = 1_000, after = key(1)))
            .sell("old", after = key(1), order = LedgerOrder(listOf(key(1))))
        val lines = WealthLedger(record(sessions = 1, wealth = wealth)).groups[1].lines
        assertEquals(listOf("earned", "earnedIncome", "sale-old", "purchase-new"), lines.map { it.id })
    }

    @Test
    fun anItemBoughtAndSoldAfterTheSameAdventureIsBoughtFirst() {
        val order = LedgerOrder(listOf(key(1)))
        val wealth = CharacterWealth(earned = mapOf(key(1) to 0L))
            .add(purchase("old", price = 1_000))
            .add(purchase("rope", price = 10, after = key(1)))
            .sell("old", after = key(1), order = order)
            .sell("rope", after = key(1), order = order)
        val lines = WealthLedger(record(sessions = 1, wealth = wealth)).groups[1].lines
        assertEquals(
            listOf("earned", "earnedIncome", "sale-old", "purchase-rope", "sale-rope"), lines.map { it.id }
        )
        assertEquals(listOf(500L, 500L, 1_000L, 990L, 995L), lines.map { it.balance })
    }

    @Test
    fun overspendingIsShownAndMovingThePurchaseLaterClearsIt() {
        var wealth = CharacterWealth(earned = mapOf(key(1) to 1_400L)).add(purchase("armor", price = 2_000))
        val before = WealthLedger(record(wealth = wealth))
        assertTrue(before.isOverspent)
        assertEquals(-500L, before.groups[0].lines.last().balance)
        wealth = wealth.move("armor", to = key(1), order = before.order)
        assertFalse(WealthLedger(record(wealth = wealth)).isOverspent)
    }

    @Test
    fun theLevelMarkFollowsThePurchaseWhenItMoves() {
        var wealth = CharacterWealth().add(purchase("wand", price = 100, level = 3))
        val before = WealthLedger(record(sessions = 6, wealth = wealth))
        assertEquals(listOf<LegalityMark>(LegalityMark.AboveLevel(3, 2)), marksOf("wand", before))
        // Six scenarios of 4 XP take a 1st-level character to 3rd.
        wealth = wealth.move("wand", to = key(6), order = before.order)
        val after = WealthLedger(record(sessions = 6, wealth = wealth))
        assertEquals(3, after.groups.last().characterLevel)
        assertEquals(emptyList(), marksOf("wand", after))
    }

    @Test
    fun rarityIsMarkedWherever() {
        val wealth = CharacterWealth().add(purchase("charm", price = 100, rarity = Rarity.Rare))
        assertEquals(
            listOf<LegalityMark>(LegalityMark.NotCommon(Rarity.Rare)),
            marksOf("charm", WealthLedger(record(wealth = wealth)))
        )
    }

    @Test
    fun purchasesOfAnAdventureNoLongerListedAreKeptLast() {
        val wealth = CharacterWealth().add(purchase("lost", price = 100, after = "9999#9"))
        val ledger = WealthLedger(record(sessions = 1, wealth = wealth))
        assertEquals(LedgerGroup.Place.Unlisted, ledger.groups.last().place)
        assertEquals(listOf("purchase-lost"), ledger.groups.last().lines.map { it.id })
        assertEquals(1_400L, ledger.balance)
        assertNotEquals(LedgerGroup.Place.Unlisted, WealthLedger(record(sessions = 1)).groups.last().place)
    }

    @Test
    fun purchasesAfterOneAdventureKeepTheOrderTheyWereAdded() {
        val wealth = CharacterWealth()
            .add(purchase("b", price = 1, second = 2))
            .add(purchase("a", price = 1, second = 3))
            .add(purchase("c", price = 1, second = 2))
        val lines = WealthLedger(record(sessions = 0, wealth = wealth)).groups[0].lines
        assertEquals(listOf("start", "purchase-b", "purchase-c", "purchase-a"), lines.map { it.id })
    }

    @Test
    fun startingFundsFollowTheStartingLevelUnlessChanged() {
        assertEquals(27_000L, WealthLedger(record(sessions = 0, startingLevel = 5)).balance)
        val credits = WealthLedger(record(sessions = 0, campaign = Campaign.Starfinder2))
        assertTrue(credits.balance == 1_500L && credits.currency == Currency.Credits)
        val changed = WealthLedger(record(sessions = 0, wealth = CharacterWealth(startingFunds = 42)))
        assertEquals(42L, changed.balance)
    }
}

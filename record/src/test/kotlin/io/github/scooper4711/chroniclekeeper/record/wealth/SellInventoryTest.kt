package io.github.scooper4711.chroniclekeeper.record.wealth

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.DuplicateFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Sell Inventory (R5.15): what can be sold after an adventure, and selling several at once. */
class SellInventoryTest {
    private val order = LedgerOrder(listOf("a", "b", "c"))

    private fun wealth(vararg purchases: Pair<String, String>): CharacterWealth =
        purchases.fold(CharacterWealth()) { wealth, (id, key) ->
            wealth.add(WealthFactory.purchase(id, price = 100, after = key))
        }

    private fun CharacterWealth.sellableIDs(after: String, order: LedgerOrder = this@SellInventoryTest.order) =
        sellable(after, order).map { it.id }

    @Test
    fun onlyWhatWasBoughtBeforeTheAdventureIsOffered() {
        val wealth = wealth("gear" to "", "sword" to "a", "rope" to "b", "later" to "c")
        assertEquals(listOf("gear", "sword"), wealth.sellableIDs(after = "b"))
        assertEquals(listOf("gear", "sword", "rope"), wealth.sellableIDs(after = "c"))
    }

    @Test
    fun nothingIsOfferedBeforeTheFirstAdventureOrUnderStartingGold() {
        val wealth = wealth("gear" to "", "sword" to "a")
        assertTrue(wealth.sellableIDs(after = "").isEmpty())
        assertEquals(listOf("gear"), wealth.sellableIDs(after = "a"))
    }

    @Test
    fun whatIsSoldIsntOfferedAgain() {
        val wealth = wealth("gear" to "", "sword" to "a").sell("sword", after = "b", order = order)
        assertEquals(listOf("gear"), wealth.sellableIDs(after = "c"))
    }

    @Test
    fun theListRunsInTheOrderThingsWereBoughtThenByName() {
        val wealth = wealth("rope" to "b", "axe" to "b", "gear" to "")
        assertEquals(listOf("gear", "axe", "rope"), wealth.sellableIDs(after = "c"))
    }

    @Test
    fun severalSellTogetherAfterTheAdventure() {
        val wealth = wealth("gear" to "", "sword" to "a", "rope" to "a")
            .sell(listOf("gear", "rope"), after = "b", order = order)
        assertEquals("b", wealth.purchases["gear"]?.soldAfter)
        assertEquals("b", wealth.purchases["rope"]?.soldAfter)
        assertFalse(wealth.purchases.getValue("sword").isSold)
    }

    @Test
    fun somethingSoldWhileTheListWasOpenStaysWhereItWasSold() {
        val wealth = wealth("gear" to "", "sword" to "a")
            .sell("gear", after = "a", order = order)
            .sell(listOf("gear", "sword"), after = "c", order = order)
        assertEquals("a", wealth.purchases["gear"]?.soldAfter)
        assertEquals("c", wealth.purchases["sword"]?.soldAfter)
    }

    @Test
    fun nothingIsOfferedUnderALockedAdventure() {
        val locked = LedgerOrder(listOf("a", "b", "c"), locked = setOf("b"))
        assertTrue(wealth("gear" to "").sellableIDs(after = "b", order = locked).isEmpty())
        assertEquals(listOf("gear"), wealth("gear" to "").sellableIDs(after = "c", order = locked))
    }

    @Test
    fun nothingIsOfferedAfterAKeyTheLedgerDoesntKnow() {
        assertTrue(wealth("gear" to "").sellableIDs(after = "unlisted").isEmpty())
    }

    @Test
    fun nothingBoughtAfterARepeatNoReplayCoversIsOffered() {
        val wheels = "#6-08: Upon Wheels and Rime"
        val sessions = listOf(
            DuplicateFactory.session(wheels, day = 1), DuplicateFactory.session(wheels, day = 2),
            DuplicateFactory.session("#6-09: Tides of the Glass Sea", day = 3)
        )
        val (repeated, later) = sessions[1].keyWithinCharacter to sessions[2].keyWithinCharacter
        val cloak = WealthFactory.purchase("cloak", price = 100, after = repeated)
        val wealth = CharacterWealth().add(cloak)
        val locked = DuplicateFactory.record(sessions, CharacterSettings(wealth = wealth))
        assertTrue(wealth.sellableIDs(after = later, order = WealthLedger(locked).order).isEmpty())
        val covered = wealth.copy(replays = mapOf(repeated to true))
        val replayed = DuplicateFactory.record(sessions, CharacterSettings(wealth = covered))
        assertEquals(listOf("cloak"), covered.sellableIDs(after = later, order = WealthLedger(replayed).order))
    }
}

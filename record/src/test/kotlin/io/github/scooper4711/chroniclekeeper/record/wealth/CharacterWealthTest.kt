package io.github.scooper4711.chroniclekeeper.record.wealth

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CharacterWealthTest {
    private val order = LedgerOrder(listOf("a", "b", "c"))

    private fun wealth(boughtAfter: String, soldAfter: String? = null): CharacterWealth {
        var wealth = CharacterWealth().add(WealthFactory.purchase("x", price = 100, after = boughtAfter))
        if (soldAfter != null) wealth = wealth.sell("x", after = soldAfter, order = order)
        return wealth
    }

    @Test
    fun movingAPurchasePastItsSaleTakesTheSaleAlong() {
        val value = wealth(boughtAfter = "a", soldAfter = "b").move("x", to = "c", order = order)
        assertEquals("c", value.purchases["x"]?.boughtAfter)
        assertEquals("c", value.purchases["x"]?.soldAfter)
    }

    @Test
    fun movingAPurchaseEarlierLeavesTheSaleWhereItIs() {
        val value = wealth(boughtAfter = "b", soldAfter = "c").move("x", to = "", order = order)
        assertEquals("", value.purchases["x"]?.boughtAfter)
        assertEquals("c", value.purchases["x"]?.soldAfter)
    }

    @Test
    fun aSaleIsNeverPlacedBeforeItsPurchase() {
        var value = wealth(boughtAfter = "b", soldAfter = "a")
        assertEquals("b", value.purchases["x"]?.soldAfter)
        value = value.sell("x", after = "c", order = order)
        assertEquals("c", value.purchases["x"]?.soldAfter)
        value = value.undoSale(of = "x")
        assertEquals(false, value.purchases["x"]?.isSold)
    }

    @Test
    fun aSaleGivesBackHalfOfWhatWasPaid() {
        val purchase = WealthFactory.purchase("arrows", price = 5).copy(quantity = 3)
        assertEquals(15L, purchase.cost)
        assertEquals(7L, purchase.saleValue)
    }

    @Test
    fun anUnknownKeyComesLast() {
        assertEquals(0, order.position(of = ""))
        assertEquals(3, order.position(of = "c"))
        assertEquals("gone", order.later("gone", "c"))
        val value = wealth(boughtAfter = "a").move("missing", to = "b", order = order).remove("x")
        assertTrue(value.isEmpty)
    }

    @Test
    fun purchaseDatesAreWholeSeconds() {
        val purchase = Purchase(name = "x", unitPrice = 1, addedAt = Instant.ofEpochMilli(10_750))
        assertEquals(Instant.ofEpochSecond(10), purchase.addedAt)
    }

    @Test
    fun aCostBeyondTwoBillionCopperStaysExact() {
        val purchase = Purchase(name = "Sample Statue", unitPrice = 3_000_000_000L, quantity = 4)
        assertEquals(12_000_000_000L, purchase.cost)
        assertEquals(6_000_000_000L, purchase.saleValue)
    }

    @Test
    fun aLedgerIsEmptyOnlyWhenNothingWasEntered() {
        assertTrue(CharacterWealth().isEmpty)
        assertFalse(CharacterWealth(replays = mapOf("a" to true)).isEmpty)
        assertFalse(CharacterWealth(startingFunds = 0).isEmpty)
    }

    @Test
    fun anUnknownRarityCountsAsUncommon() {
        assertEquals(Rarity.Rare, Rarity.parse("RARE"))
        assertEquals(Rarity.Uncommon, Rarity.parse("mythic"))
        assertEquals(Rarity.Common, Rarity.parse("Common"))
    }

    @Test
    fun aLedgerOrderIgnoresARepeatedKey() {
        val repeated = LedgerOrder(listOf("a", "b", "a"))
        assertEquals(1, repeated.position(of = "a"))
        assertEquals(Int.MAX_VALUE, repeated.position(of = "z"))
    }
}

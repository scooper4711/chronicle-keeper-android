package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Sell Inventory beside Add Purchase (R5.15), on the demo's ledgers (`SellInventoryButton`, `SellInventorySheet`). */
class SellInventoryStateTest {
    @TempDir
    lateinit var base: File

    private val valeria = LedgerCharacters.VALERIA

    @Test
    fun anAdventureOffersWhatWasBoughtBeforeItWithWhereAndWhatItGivesBack() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, valeria).ledger()
        val sale = ledger.group("9002#2").sellInventory
        assertTrue(sale.isShown)
        assertEquals(
            listOf("Healing Potion (Minor) \u00d72", "Longsword", "Healing Potion (Lesser)"),
            sale.items.map { it.title }
        )
        assertEquals(ledger.group("").title, sale.items[0].boughtWhere)
        assertEquals("Bought after ${ledger.group("9001#1").title}", sale.items[2].boughtWhere)
        assertEquals(listOf("+4 gp", "+0.5 gp", "+6 gp"), sale.items.map { it.saleText })
        assertEquals("Sells things bought before ${ledger.group("9002#2").title}", sale.hint)
    }

    @Test
    fun startingGoldAndALockedRepeatOfferNothing() = storeTest { lane ->
        assertFalse(ledgerDemo(lane, base, valeria).ledger().group("").sellInventory.isShown)
        val pip = ledgerDemo(lane, base, LedgerCharacters.PIP).ledger()
        val locked = pip.groups.filter { it.isLocked }
        assertTrue(locked.isNotEmpty())
        assertTrue(locked.none { it.sellInventory.isShown })
    }

    @Test
    fun theSellButtonCountsAndTotalsWhatIsTickedAndStillListed() = storeTest { lane ->
        val sale = ledgerDemo(lane, base, valeria).ledger().group("9002#2").sellInventory
        val (potions, longsword) = sale.items[0].id to sale.items[1].id
        assertEquals("Sell", sale.sellTitle(emptySet()))
        assertEquals("Sell 1 \u00b7 +0.5 gp", sale.sellTitle(setOf(longsword, "sold-meanwhile")))
        assertEquals(listOf(potions, longsword), sale.ticked(setOf(longsword, potions)).map { it.id })
        assertEquals("Sell 2 \u00b7 +4.5 gp", sale.sellTitle(setOf(potions, longsword)))
    }

    @Test
    fun whatIsTickedSellsAfterTheAdventureAndIsntOfferedAgain() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        val ids = screens.ledger().group("9002#2").sellInventory.items.take(2).map { it.id }
        screens.ledgerScreen.sell(valeria, ids, after = "9002#2")
        testScheduler.advanceUntilIdle()
        val ledger = screens.ledger()
        assertEquals(ids.toSet(), ledger.group("9002#2").rowsOf<SaleRow>().map { it.purchaseId }.toSet())
        assertEquals(listOf("Healing Potion (Lesser)"), ledger.group("9003#3").sellInventory.items.map { it.title })
    }
}

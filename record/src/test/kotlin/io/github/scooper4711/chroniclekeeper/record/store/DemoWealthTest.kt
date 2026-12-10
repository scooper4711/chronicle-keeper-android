package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerLine
import io.github.scooper4711.chroniclekeeper.record.wealth.LegalityMark
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlinx.coroutines.CoroutineScope

/** The demo's ledgers, built by a store as the app builds them. Its repository test is `storage/DemoWealthTest`. */
class DemoWealthTest {
    private suspend fun CoroutineScope.demoLedger(number: String): WealthLedger {
        val store = store(InMemoryCharacterRepository(DemoWealth.settings)) { DemoAccount.snapshot() }
        store.load()
        store.refresh()
        return WealthLedger(record(number, store))
    }

    private fun lines(ledger: WealthLedger): List<LedgerLine> = ledger.groups.flatMap { it.lines }

    @Test
    fun valeriasLedgerShowsAMarkedPurchaseASaleAndMissingGold() = storeTest { scope ->
        val ledger = scope.demoLedger("123456-2001")
        val marked = lines(ledger).filter { (it.entry as? LedgerLine.Entry.PurchaseMade)?.marks?.isNotEmpty() == true }
        val sales = lines(ledger).filter { it.entry is LedgerLine.Entry.Sale }
        assertEquals(1, marked.size)
        assertEquals(1, sales.size)
        assertEquals(2, ledger.adventuresWithoutGold)
        assertFalse(ledger.isOverspent)
        assertEquals(9_600L, ledger.balance)
    }

    @Test
    fun zixsLedgerIsInCreditsWithAnUncommonItemLinkedToHisBoon() = storeTest { scope ->
        val ledger = scope.demoLedger("123456-701")
        val marked = lines(ledger).mapNotNull { line ->
            val bought = line.entry as? LedgerLine.Entry.PurchaseMade
            bought?.purchase?.takeIf { bought.marks == listOf(LegalityMark.NotCommon(Rarity.Uncommon)) }
        }
        assertEquals(Currency.Credits, ledger.currency)
        assertEquals(listOf("Holo-Skin Drone"), marked.map { it.name })
        assertEquals("Zix-7's boon Drift Beacon", marked.firstOrNull()?.accessLink?.sourceDescription)
        val sourceID = assertNotNull(marked.firstOrNull()?.accessLink?.sourceID)
        assertEquals(true, DemoBoons.boons.any { it.id == sourceID })
        assertFalse(ledger.isOverspent)
    }
}

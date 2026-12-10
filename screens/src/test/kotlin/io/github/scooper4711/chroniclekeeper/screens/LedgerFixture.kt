package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope

/** The demo characters with a ledger, for the ledger's tests. */
object LedgerCharacters {
    /** A Pathfinder character with sales, a warned purchase and a sheet's gold. */
    const val VALERIA = "123456-2001"

    /** A Pathfinder character with a repeat no Replay covers, and a sheet paizo.com doesn't list yet. */
    const val PIP = "123456-2002"

    /** A Starfinder character: credits, and a purchase linked to a boon. */
    const val ZIX = "123456-701"
}

/** The demo's screens with `selected` shown, once the lane is idle. */
fun TestScope.ledgerDemo(lane: CoroutineScope, folder: java.io.File, selected: String): ScreenFixture {
    val screens = ScreenFixture(lane, folder)
    screens.app.startDemo()
    testScheduler.advanceUntilIdle()
    screens.browser.select(selected)
    testScheduler.advanceUntilIdle()
    return screens
}

fun ScreenFixture.ledger(): LedgerState = assertNotNull(browser.characterPage.page.value).ledger

val ScreenFixture.ledgerScreen: LedgerScreen
    get() = browser.characterPage.ledger

fun LedgerState.group(id: String): LedgerGroupState = groups.first { it.id == id }

inline fun <reified T : LedgerRowState> LedgerGroupState.rowsOf(): List<T> = rows.filterIsInstance<T>()

fun LedgerGroupState.purchase(purchaseId: String): PurchaseRow =
    assertIs<PurchaseRow>(rows.first { it is PurchaseRow && it.purchaseId == purchaseId })

/** The first purchase row with this ID anywhere in the ledger. */
fun LedgerState.purchase(purchaseId: String): PurchaseRow =
    groups.flatMap { it.rows }.filterIsInstance<PurchaseRow>().first { it.purchaseId == purchaseId }

/** A made-up purchase of an item, bought after the adventure with this key (empty for starting gold). */
fun madeUpPurchase(id: String, after: String = "", price: Long = 100L): Purchase =
    Purchase(id = id, name = "Sample Item $id", level = 0, unitPrice = price, boughtAfter = after)

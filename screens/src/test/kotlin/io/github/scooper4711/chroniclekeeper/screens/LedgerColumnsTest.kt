package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where the ledger has room for its columns, and the keys and words it keeps. */
class LedgerColumnsTest {
    @Test
    fun theColumnsNeedTheirWidthsTheGapsAndTheLabelsMinimum() {
        // 120 + 110 + 90 + 90 + 48, four gaps of 8, and 6 at each side.
        assertEquals(502, 120 + 110 + 90 + 90 + 48 + 4 * 8 + 2 * 6)
        assertTrue(LedgerColumns.fit(502))
        assertFalse(LedgerColumns.fit(501))
        assertFalse(LedgerColumns.fit(360))
    }

    @Test
    fun aFoldIsKeptUnderTheSwiftsKey() {
        assertEquals("ledger.123456-2001.start.folded", LedgerFolds.key("123456-2001", "start"))
        assertEquals("ledger.123456-2001.9001#1.folded", LedgerFolds.key("123456-2001", "9001#1"))
    }

    @Test
    fun aGroupsFoldedStateIsSaidToTheScreenReader() {
        assertEquals("Collapsed, 2 purchases \u00B7 1 gp", LedgerText.foldedValue(true, "2 purchases \u00B7 1 gp"))
        assertEquals("Expanded", LedgerText.foldedValue(false, "ignored"))
        assertEquals("Show this adventure's gold and purchases", LedgerText.foldedHelp(true))
        assertEquals("Hide this adventure's gold and purchases", LedgerText.foldedHelp(false))
    }

    @Test
    fun anAmountThatComesInHasAPlusAndOneThatGoesOutTheMinusSign() {
        val gold = Currency.Gold
        assertEquals("+0.5 gp", LedgerText.change(50L, gold))
        assertEquals("\u22121 gp", LedgerText.change(-100L, gold))
        assertEquals("0 gp", LedgerText.change(0L, gold))
    }

    @Test
    fun everyMenuItemHasItsTitleAndMoveToIsTheSameForPurchasesAndSales() {
        val places = emptyList<Destination>()
        val titles = listOf(
            MenuItem.Edit, MenuItem.Unlink("Unlink Boon"), MenuItem.Link, MenuItem.SellAfter(places),
            MenuItem.MoveTo(places), MenuItem.MoveSaleTo(places), MenuItem.UndoSale, MenuItem.Remove
        ).map { LedgerText.title(it) }
        assertEquals(
            listOf(
                "Edit\u2026", "Unlink Boon", "Link a Boon or Chronicle Sheet\u2026", "Sell After", "Move To",
                "Move To", "Undo Sale", "Remove"
            ),
            titles
        )
        assertEquals("Hides its gold and purchases", LedgerText.foldedAction(false))
        assertEquals("Shows its gold and purchases", LedgerText.foldedAction(true))
    }
}

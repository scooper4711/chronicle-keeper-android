package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** What the user does on the ledger: the editor's state and every change the rows' menus and fields make. */
class LedgerScreenTest {
    @TempDir
    lateinit var base: File

    private val valeria = LedgerCharacters.VALERIA

    @Test
    fun theEditorOpensOnARowOrOnAGroupAndCloses() = storeTest { lane ->
        val screen = ledgerDemo(lane, base, valeria).ledgerScreen
        assertEquals(LedgerEditing.None, screen.editing.value)
        screen.edit(valeria, "demo-longsword")
        assertEquals(LedgerEditing.Editing(valeria, "demo-longsword"), screen.editing.value)
        screen.add(valeria, "9001#1")
        assertEquals(LedgerEditing.Adding(valeria, "9001#1"), screen.editing.value)
        screen.close()
        assertEquals(LedgerEditing.None, screen.editing.value)
    }

    /** The list and its ticks are the screen's, so they outlive the page that drew them (#118). */
    @Test
    fun theSellInventoryListKeepsItsTicksUntilItCloses() = storeTest { lane ->
        val screen = ledgerDemo(lane, base, valeria).ledgerScreen
        assertNull(screen.selling.value)
        screen.choose("demo-longsword", isChosen = true)
        assertNull(screen.selling.value)
        screen.openSale(valeria, "9002#2")
        screen.choose("demo-longsword", isChosen = true)
        screen.choose("demo-potion", isChosen = true)
        screen.choose("demo-potion", isChosen = false)
        assertEquals(LedgerSelling(valeria, "9002#2", listOf("demo-longsword")), screen.selling.value)
        screen.closeSale()
        assertNull(screen.selling.value)
        screen.openSale(valeria, "9002#2")
        assertEquals(emptyList(), screen.selling.value?.chosen)
    }

    @Test
    fun savingAddsThePurchaseToTheLedgerAndClosesTheEditor() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        screens.ledgerScreen.add(valeria, "9001#1")
        screens.ledgerScreen.save(valeria, madeUpPurchase("new-one", after = "9001#1", price = 300L))
        testScheduler.advanceUntilIdle()
        assertEquals(LedgerEditing.None, screens.ledgerScreen.editing.value)
        val row = screens.ledger().group("9001#1").purchase("new-one")
        assertEquals("Sample Item new-one", row.name)
        assertEquals("\u22123 gp", row.change.text)
    }

    @Test
    fun savingAnEditedPurchaseReplacesItInPlace() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        val before = screens.session.store.value.settings(valeria).wealth.purchases.getValue("demo-longsword")
        screens.ledgerScreen.edit(valeria, before.id)
        screens.ledgerScreen.save(valeria, before.withQuantity(3))
        testScheduler.advanceUntilIdle()
        assertEquals("Longsword \u00D73", screens.ledger().purchase(before.id).name)
        assertEquals(LedgerEditing.None, screens.ledgerScreen.editing.value)
    }

    @Test
    fun movingAPurchaseMovesItToAfterAnotherAdventure() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        screens.ledgerScreen.move(valeria, "demo-longsword", "9002#2")
        testScheduler.advanceUntilIdle()
        val ledger = screens.ledger()
        assertTrue(ledger.group("9002#2").rows.any { it is PurchaseRow && it.purchaseId == "demo-longsword" })
        assertFalse(ledger.group("").rows.any { it is PurchaseRow && it.purchaseId == "demo-longsword" })
    }

    @Test
    fun aPurchaseMovedPastItsSaleTakesTheSaleAlong() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        // The leather armor is sold after 9004#4: moving it to 9006#6 puts its sale there too (R5.5).
        screens.ledgerScreen.move(valeria, "demo-leatherarmor", "9006#6")
        testScheduler.advanceUntilIdle()
        val group = screens.ledger().group("9006#6")
        assertEquals(listOf("sale-demo-leatherarmor"), group.rowsOf<SaleRow>().map { it.id })
        assertTrue(group.rows.any { it is PurchaseRow && it.purchaseId == "demo-leatherarmor" })
    }

    @Test
    fun sellingAfterAnAdventureAddsASaleThereAndUndoingItTakesItBack() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        screens.ledgerScreen.sell(valeria, "demo-longsword", "9003#3")
        testScheduler.advanceUntilIdle()
        assertEquals("Sold: Longsword", screens.ledger().group("9003#3").rowsOf<SaleRow>().single().name)
        screens.ledgerScreen.undoSale(valeria, "demo-longsword")
        testScheduler.advanceUntilIdle()
        assertTrue(screens.ledger().group("9003#3").rowsOf<SaleRow>().isEmpty())
    }

    @Test
    fun aSaleNeverLandsBeforeItsPurchase() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        screens.ledgerScreen.sell(valeria, "demo-chainmail", "9001#1")
        testScheduler.advanceUntilIdle()
        // Chain mail was bought after 9004#4: its sale lands there (R5.4).
        assertEquals(1, screens.ledger().group("9004#4").rowsOf<SaleRow>().count { it.purchaseId == "demo-chainmail" })
        assertTrue(screens.ledger().group("9001#1").rowsOf<SaleRow>().isEmpty())
    }

    @Test
    fun removingAPurchaseTakesItOutOfTheLedger() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        screens.ledgerScreen.remove(valeria, "demo-longsword")
        testScheduler.advanceUntilIdle()
        assertFalse(screens.ledger().group("").rows.any { it is PurchaseRow && it.purchaseId == "demo-longsword" })
        assertEquals("97 gp", screens.ledger().balance.text)
    }

    @Test
    fun unlinkingBringsAPurchasesMarksBack() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, LedgerCharacters.ZIX)
        screens.ledgerScreen.unlink(LedgerCharacters.ZIX, "demo-holoskindrone")
        testScheduler.advanceUntilIdle()
        val row = screens.ledger().purchase("demo-holoskindrone")
        assertTrue(row.isWarned)
        assertTrue(MenuItem.Link in row.menu)
    }

    @Test
    fun aTypedAmountIsKeptAndAnEmptiedFieldGoesBackToNone() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        screens.ledgerScreen.commit(valeria, MoneyTarget.StartingFunds, 2000L)
        screens.ledgerScreen.commit(valeria, MoneyTarget.Earned("9005#5"), 500L)
        testScheduler.advanceUntilIdle()
        var ledger = screens.ledger()
        assertEquals(2000L, startingField(ledger).amount)
        assertEquals(500L, earnedField(ledger, "9005#5").amount)
        screens.ledgerScreen.commit(valeria, MoneyTarget.StartingFunds, null)
        screens.ledgerScreen.commit(valeria, MoneyTarget.Earned("9005#5"), null)
        testScheduler.advanceUntilIdle()
        ledger = screens.ledger()
        assertNull(startingField(ledger).amount)
        assertNull(earnedField(ledger, "9005#5").amount)
    }

    /** The Swift's `testIncomeEarnedAfterAnAdventureCountsInTheBalance`, below the composables (R5.14). */
    @Test
    fun incomeTypedAfterAnAdventureMovesTheBalance() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        val before = screens.ledger()
        val row = incomeRow(before, "9001#1")
        assertEquals(LedgerText.INCOME_EARNED, row.label)
        assertEquals(
            MoneyFieldState(
                "Income earned after #6-02: The Lantern Fair (1\u20134)", null, "Off sheet",
                MoneyTarget.EarnedIncome("9001#1"), isEnabled = true
            ),
            row.field
        )
        assertEquals("96 gp", before.balance.text)
        screens.ledgerScreen.commit(valeria, MoneyTarget.EarnedIncome("9001#1"), 1_000L)
        testScheduler.advanceUntilIdle()
        assertEquals(1_000L, incomeRow(screens.ledger(), "9001#1").field?.amount)
        assertEquals("106 gp", screens.ledger().balance.text)
        screens.ledgerScreen.commit(valeria, MoneyTarget.EarnedIncome("9001#1"), null)
        testScheduler.advanceUntilIdle()
        assertNull(incomeRow(screens.ledger(), "9001#1").field?.amount)
        assertEquals("96 gp", screens.ledger().balance.text)
    }

    @Test
    fun aChangeForACharacterTheStoreDoesNotHaveChangesNothing() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        val before = screens.session.store.value.allSettings.value
        screens.ledgerScreen.remove("123456-2999", "demo-longsword")
        screens.ledgerScreen.commit("123456-2999", MoneyTarget.StartingFunds, 1L)
        screens.ledgerScreen.unlink("123456-2999", "demo-longsword")
        screens.ledgerScreen.useSheetAmount("123456-2999", "9007#7")
        testScheduler.advanceUntilIdle()
        assertEquals(before, screens.session.store.value.allSettings.value)
    }

    @Test
    fun aSheetActionForASessionTheCharacterDoesNotHaveChangesNothing() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        val before = screens.session.store.value.allSettings.value
        screens.ledgerScreen.useSheetAmount(valeria, "no such session")
        screens.ledgerScreen.clearWarning(valeria, "no such session", "funds:1")
        testScheduler.advanceUntilIdle()
        assertEquals(before, screens.session.store.value.allSettings.value)
    }

    @Test
    fun aChangeArrivingAfterTheDemoEndsLeavesTheUsersOwnStoreAlone() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, valeria)
        val ledger = screens.ledgerScreen
        // As a field saving its amount, or a menu's action, arrives after Leave the Demo.
        screens.app.leaveDemo()
        ledger.commit(valeria, MoneyTarget.StartingFunds, 5L)
        ledger.save(valeria, madeUpPurchase("late-one"))
        ledger.move(valeria, "demo-longsword", "9002#2")
        ledger.sell(valeria, "demo-longsword", "9002#2")
        ledger.undoSale(valeria, "demo-longsword")
        ledger.remove(valeria, "demo-longsword")
        ledger.unlink(valeria, "demo-longsword")
        ledger.useSheetAmount(valeria, "9007#7")
        ledger.clearWarning(valeria, "9007#7", "funds:1")
        testScheduler.advanceUntilIdle()
        assertFalse(screens.browser.isDemo.value)
        assertNull(screens.session.store.value.allSettings.value[valeria])
        assertEquals(LedgerEditing.None, ledger.editing.value)
    }

    private fun startingField(ledger: LedgerState) = (ledger.group("").rows.first() as OpeningRow).field!!

    private fun incomeRow(ledger: LedgerState, key: String) =
        ledger.group(key).rows.single { it.id == "earnedIncome" } as OpeningRow

    private fun earnedField(ledger: LedgerState, key: String) = (ledger.group(key).rows.first() as OpeningRow).field!!
}

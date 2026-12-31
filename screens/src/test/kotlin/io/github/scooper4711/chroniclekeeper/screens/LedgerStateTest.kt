package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** What the ledger shows, worked out from the demo characters' records (`WealthSection`, `WealthRows`). */
class LedgerStateTest {
    @TempDir
    lateinit var base: File

    @Test
    fun aGoldCampaignsLedgerHasItsTitleBalanceAndNotes() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        assertEquals("Gold & Purchases", ledger.title)
        assertEquals(Figure("96 gp", isNegative = false), ledger.balance)
        assertEquals("Balance: 96 gp", ledger.balanceDescription)
        assertEquals(ItemGame.Pathfinder, ledger.game)
        assertNull(ledger.notes.overspent)
        assertEquals(
            "2 adventures have no gold entered yet, so the balance may be short. Type what each chronicle gave.",
            ledger.notes.missingGold
        )
        assertEquals(
            listOf("Adventure or Item", "Treasure & Earned Income", "Bought & Sold", "Balance"), ledger.columnTitles
        )
    }

    @Test
    fun aCreditsCampaignsLedgerSaysCreditsEverywhere() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.ZIX).ledger()
        assertEquals("Credits & Purchases", ledger.title)
        assertEquals("105 credits", ledger.balance.text)
        assertEquals(ItemGame.Starfinder, ledger.game)
        assertEquals(
            "1 adventure has no credits entered yet, so the balance may be short. Type what each chronicle gave.",
            ledger.notes.missingGold
        )
        assertEquals("Credits & Earned Income", ledger.columnTitles[1])
        val opening = ledger.groups.first().rows.first()
        assertEquals("Starting credits", assertIs<OpeningRow>(opening).label)
    }

    @Test
    fun aBalanceBelowZeroIsRedAndSaysWhatToDo() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, LedgerCharacters.ZIX)
        screens.ledgerScreen.commit(LedgerCharacters.ZIX, MoneyTarget.StartingFunds, 0L)
        testScheduler.advanceUntilIdle()
        val ledger = screens.ledger()
        assertEquals(Figure("\u221245 credits", isNegative = true), ledger.balance)
        assertEquals(
            "The balance drops below zero. Move a purchase to after a later adventure, or check the credits entered.",
            ledger.notes.overspent
        )
    }

    @Test
    fun aGroupHasItsTitleLevelAndWhatItHoldsWhileFolded() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        val start = ledger.group("")
        assertEquals("Before the First Adventure", start.title)
        assertNull(start.levelText)
        assertEquals("3 purchases \u00B7 4 gp", start.summary)
        assertEquals("start", start.foldingKey)
        val adventure = ledger.group("9004#4")
        assertEquals("Played at level 1, waits for level 3", adventure.levelText)
        assertEquals("1 purchase, 1 sale \u00B7 66 gp", adventure.summary)
        assertEquals("9004#4", adventure.foldingKey)
        assertEquals("Nothing bought or sold \u00B7 26 gp", ledger.group("9002#2").summary)
    }

    @Test
    fun theStripesAlternateAcrossGroupsAsASpreadsheetsRowsDo() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        val firsts = ledger.groups.map { it.firstRow }
        // Each adventure that counts has its gold and its income line (R5.14).
        assertEquals(listOf(0, 4, 7, 9, 11, 13, 17, 19), firsts)
        assertEquals(listOf(false, true, false, true), (0..3).map { ledger.groups[0].isStriped(it) })
        // The second group's first line is the ledger's fifth (number 4), which is not filled.
        assertFalse(ledger.groups[1].isStriped(0))
        assertTrue(ledger.groups[1].isStriped(1))
        assertTrue(ledger.groups[2].isStriped(0))
    }

    @Test
    fun anOpeningLineHasItsFieldWithAHintAndAStartingFieldWithTheCampaignsAmount() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        val start = assertIs<OpeningRow>(ledger.group("").rows.first())
        assertEquals(
            MoneyFieldState("Starting funds", null, "15 gp", MoneyTarget.StartingFunds, isEnabled = true), start.field
        )
        val earned = assertIs<OpeningRow>(ledger.group("9001#1").rows.first())
        assertEquals("Gold earned", earned.label)
        assertEquals(
            MoneyFieldState(
                "Earned on #6-02: The Lantern Fair (1\u20134)", 1400L, "up to 14 gp", MoneyTarget.Earned("9001#1"),
                isEnabled = true
            ),
            earned.field
        )
        assertEquals(null, assertIs<OpeningRow>(ledger.group("9005#5").rows.first()).field?.amount)
    }

    @Test
    fun aRepeatNoReplayCoversIsLockedAndItsGoldCannotBeTyped() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.PIP).ledger()
        val repeat = ledger.groups.single { it.isLocked }
        assertTrue(repeat.isLocked)
        assertFalse(repeat.canAdd)
        val opening = assertIs<OpeningRow>(repeat.rows.single())
        assertFalse(assertNotNull(opening.field).isEnabled)
        assertEquals(
            "Not counted: a repeat without a Replay. Purchases can only be moved out or removed.",
            opening.duplicateNote
        )
        assertFalse(ledger.group("9007#7").isLocked)
        assertTrue(ledger.group("9007#7").canAdd)
        assertEquals("Adds a purchase made after #6-02: The Lantern Fair (1\u20134)", repeat.addHint)
    }

    @Test
    fun aSheetNotListedYetIsNamedAsSuchAndItsGoldIsFromTheSheet() = storeTest { lane ->
        val group = ledgerDemo(lane, base, LedgerCharacters.PIP).ledger().group("unreported/demo-sheet")
        assertEquals("#6-05: Ashes Over Highhelm (1\u20134) \u00B7 not reported", group.title)
        assertEquals(FundsNote.FromSheet, assertIs<OpeningRow>(group.rows.first()).fundsNote)
    }

    @Test
    fun goldThatIsNotTheSheetsGetsTheSheetsWarningWhichCanBeTakenOrCleared() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, LedgerCharacters.VALERIA)
        val key = "9007#7"
        screens.ledgerScreen.commit(LedgerCharacters.VALERIA, MoneyTarget.Earned(key), 100L)
        testScheduler.advanceUntilIdle()
        val note = assertIs<FundsNote.Warning>(assertIs<OpeningRow>(screens.ledger().group(key).rows.first()).fundsNote)
        assertTrue(note.message.isNotEmpty())
        screens.ledgerScreen.clearWarning(LedgerCharacters.VALERIA, key, note.id)
        testScheduler.advanceUntilIdle()
        assertEquals(FundsNote.None, assertIs<OpeningRow>(screens.ledger().group(key).rows.first()).fundsNote)
        screens.ledgerScreen.useSheetAmount(LedgerCharacters.VALERIA, key)
        testScheduler.advanceUntilIdle()
        val row = assertIs<OpeningRow>(screens.ledger().group(key).rows.first())
        assertEquals(3000L, row.field?.amount)
        assertEquals(FundsNote.FromSheet, row.fundsNote)
    }

    @Test
    fun aPurchaseAboveTheLevelHasAWarningSignAndOrangeNameAndALinkedOneACheck() = storeTest { lane ->
        val valeria = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        val warned = valeria.purchase("demo-healingpotionlesser")
        assertTrue(warned.isWarned)
        val sign = assertIs<LegalitySign.Warning>(warned.sign)
        assertEquals("May not be Society legal", sign.label)
        assertEquals("Level 3: above the highest item level the character could buy here (2).", sign.hint)
        assertEquals("This purchase may not be Society legal. ${sign.hint}", sign.why)
        assertEquals("Level 3", warned.levelText)
        assertEquals(LegalitySign.None, valeria.purchase("demo-longsword").sign)
        val zix = ledgerDemo(lane, base, LedgerCharacters.ZIX).ledger().purchase("demo-holoskindrone")
        assertFalse(zix.isWarned)
        assertEquals(
            LegalitySign.Check("Linked to a boon", "Uncommon: Access from Zix-7's boon Drift Beacon."), zix.sign
        )
    }

    @Test
    fun aPurchaseShowsItsQuantityItsChangeAndTheBalanceAfterIt() = storeTest { lane ->
        val row = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger().purchase("demo-healingpotionminor")
        assertEquals("Healing Potion (Minor) \u00D72", row.name)
        assertEquals("Healing Potion (Minor), 2 of them", row.spokenName)
        assertEquals(Figure("\u22128 gp", isNegative = true), row.change)
        assertEquals(Figure("4 gp", isNegative = false), row.balance)
        assertEquals("Actions for Healing Potion (Minor)", row.actionsLabel)
    }

    @Test
    fun aSaleSaysWhatItBroughtBackAndItsMenuMovesOrUndoesIt() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        val sale = ledger.group("9004#4").rowsOf<SaleRow>().single()
        assertEquals("Sold: Leather Armor", sale.name)
        assertEquals(Figure("+1 gp", isNegative = false), sale.change)
        assertEquals("Actions for the sale of Leather Armor", sale.actionsLabel)
        // Sold after the adventure it was bought after, or later; never before its purchase (R5.4).
        val move = assertIs<MenuItem.MoveSaleTo>(sale.menu.first())
        assertEquals(
            listOf("", "9001#1", "9002#2", "9003#3", "9005#5", "9004#4", "9006#6", "9007#7"), move.places.map { it.id }
        )
        assertEquals(MenuItem.UndoSale, sale.menu.last())
    }

    @Test
    fun aPurchasesMenuHasEditSellAfterMoveToAndRemoveAndOnlyWhatAppliesAfterItSoldOut() = storeTest { lane ->
        val ledger = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        val menu = ledger.purchase("demo-longsword").menu
        assertEquals(
            listOf(MenuItem.Edit::class, MenuItem.SellAfter::class, MenuItem.MoveTo::class, MenuItem.Remove::class),
            menu.map { it::class }
        )
        val sold = ledger.purchase("demo-leatherarmor").menu
        assertEquals(
            listOf(MenuItem.Edit::class, MenuItem.MoveTo::class, MenuItem.Remove::class),
            sold.map { it::class }
        )
        val moveTo = assertIs<MenuItem.MoveTo>(menu[2])
        assertEquals("Before the First Adventure", moveTo.places.first().title)
        assertEquals(8, moveTo.places.size)
    }

    @Test
    fun aMarkedPurchaseCanBeLinkedAndALinkedOneUnlinked() = storeTest { lane ->
        val valeria = ledgerDemo(lane, base, LedgerCharacters.VALERIA).ledger()
        assertTrue(MenuItem.Link in valeria.purchase("demo-healingpotionlesser").menu)
        assertFalse(MenuItem.Link in valeria.purchase("demo-longsword").menu)
        val zix = ledgerDemo(lane, base, LedgerCharacters.ZIX).ledger().purchase("demo-holoskindrone")
        assertEquals(MenuItem.Unlink("Unlink Boon"), zix.menu[1])
        assertFalse(MenuItem.Link in zix.menu)
    }

    @Test
    fun aPurchaseInALockedGroupCanOnlyBeMovedOrRemoved() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, LedgerCharacters.PIP)
        val lockedKey = screens.ledger().groups.single { it.isLocked }.id
        screens.ledgerScreen.save(LedgerCharacters.PIP, madeUpPurchase("locked-one", after = lockedKey))
        testScheduler.advanceUntilIdle()
        val row = screens.ledger().group(lockedKey).purchase("locked-one")
        assertTrue(row.isLocked)
        assertEquals(listOf(MenuItem.MoveTo::class, MenuItem.Remove::class), row.menu.map { it::class })
        // Nothing can be moved into it: its place is not among the destinations.
        val places = assertIs<MenuItem.MoveTo>(row.menu.first()).places
        assertFalse(lockedKey in places.map { it.id })
        assertFalse("unlisted" in places.map { it.id })
    }

    @Test
    fun aBoonLinkedToTwoPurchasesSaysSoOnBoth() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, LedgerCharacters.ZIX)
        val link = assertIs<AccessLink>(screens.session.store.value.settings(LedgerCharacters.ZIX)
            .wealth.purchases.getValue("demo-holoskindrone").accessLink)
        screens.ledgerScreen.save(LedgerCharacters.ZIX, madeUpPurchase("twin").linked(link))
        testScheduler.advanceUntilIdle()
        val ledger = screens.ledger()
        assertTrue(assertNotNull(ledger.purchase("twin").conflictNote).startsWith("This boon is also linked to"))
        assertNotNull(ledger.purchase("demo-holoskindrone").conflictNote)
        assertNull(ledger.purchase("demo-laserpistol").conflictNote)
    }

    @Test
    fun aCampaignWithoutALedgerHasNoLedgerState() = storeTest { lane ->
        val screens = ledgerDemo(lane, base, LedgerCharacters.VALERIA)
        val store = screens.session.store.value
        val record = store.roster.value.characters.first { it.id == LedgerCharacters.VALERIA }
        val firstEdition = record.copy(summary = record.summary.copy(campaign = Campaign.Pathfinder1))
        assertEquals(LedgerState.None, LedgerState.ofCampaign(firstEdition, store.roster.value))
        assertTrue(LedgerState.ofCampaign(record, store.roster.value).groups.isNotEmpty())
    }
}

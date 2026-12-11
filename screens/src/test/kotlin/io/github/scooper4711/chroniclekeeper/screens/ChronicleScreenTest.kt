package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoChronicles
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import org.junit.jupiter.api.io.TempDir

/** A session's chronicle sheet on the demo account: the section, the confirmation and every change to the sheet. */
class ChronicleScreenTest {
    @TempDir
    lateinit var base: File

    private val valeria = "123456-2001"
    private val pip = "123456-2002"
    private val pdf = "%PDF-1.4 a made-up sheet".toByteArray()

    private fun TestScope.demo(lane: CoroutineScope, selected: String = valeria): ScreenFixture {
        val screens = ScreenFixture(lane, base)
        screens.app.startDemo()
        testScheduler.advanceUntilIdle()
        screens.browser.select(selected)
        testScheduler.advanceUntilIdle()
        return screens
    }

    private val ScreenFixture.characters
        get() = browser.characterPage

    private val ScreenFixture.chronicle
        get() = characters.chronicle

    private fun TestScope.open(screens: ScreenFixture, sessionId: String): ChronicleSheetState {
        screens.characters.openSession(sessionId)
        testScheduler.advanceUntilIdle()
        val page = assertIs<SessionPageState.Details>(assertNotNull(screens.characters.sessionPage.value))
        return assertNotNull(page.session.chronicle)
    }

    private fun ScreenFixture.rows() = assertNotNull(characters.page.value).adventures.rows(AdventureSort.Date)

    /** The newest session has the demo's sheet; the oldest has none. */
    private fun ScreenFixture.withSheet() = rows().first().sessionId

    private fun ScreenFixture.withoutSheet() = rows().last().sessionId

    private fun ScreenFixture.store() = session.store.value

    @Test
    fun aSessionWithASheetShowsWhatWasKeptFromItAndItsWarnings() = storeTest { lane ->
        val screens = demo(lane)
        val sheet = open(screens, screens.withSheet())
        assertTrue(sheet.hasFile)
        assertTrue(assertNotNull(sheet.summary).startsWith("From the sheet: "))
        assertEquals(listOf("character"), sheet.warnings.map { it.id.substringBefore(':') })
        assertEquals(
            listOf(ChronicleItem.Open, ChronicleItem.Share, ChronicleItem.Check, ChronicleItem.Remove), sheet.items
        )
        assertEquals("Sheet", sheet.menuLabel)
        assertNull(sheet.invitation)
        assertTrue(sheet.needsAttention)
    }

    @Test
    fun aSessionWithoutASheetInvitesTheUserToAttachOne() = storeTest { lane ->
        val screens = demo(lane)
        val sheet = open(screens, screens.withoutSheet())
        assertFalse(sheet.hasFile)
        assertNull(sheet.summary)
        assertEquals(listOf(ChronicleItem.AttachPdf), sheet.items)
        assertEquals("Attach", sheet.menuLabel)
        assertEquals(ChronicleSheetState.INVITATION, sheet.invitation)
    }

    @Test
    fun aPdfOpensTheConfirmationWithEmptyFieldsAndTheStoreIsLeftAloneUntilKeep() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withoutSheet()
        screens.chronicle.attach(valeria, id, pdf)
        testScheduler.advanceUntilIdle()
        val confirmation = assertNotNull(screens.chronicle.confirmation.value)
        assertEquals(listOf("", "", ""), confirmation.fields.map { it.text })
        assertEquals(listOf("Character Number", "XP", "Gold"), confirmation.fields.map { it.title })
        assertTrue(confirmation.canKeep)
        assertFalse(confirmation.isAttached)
        assertNull(screens.store().chronicleFiles.value[id])
    }

    @Test
    fun aFileThatIsNoPdfIsRefusedAsAFailedChange() = storeTest { lane ->
        val screens = demo(lane)
        screens.chronicle.attach(valeria, screens.withoutSheet(), "not a pdf".toByteArray())
        testScheduler.advanceUntilIdle()
        assertNull(screens.chronicle.confirmation.value)
        assertNotNull(screens.store().errorMessage.value)
    }

    @Test
    fun typedValuesAreCheckedAsTheyAreTyped() = storeTest { lane ->
        val screens = demo(lane)
        screens.chronicle.attach(valeria, screens.withoutSheet(), pdf)
        testScheduler.advanceUntilIdle()
        screens.chronicle.type(SheetField.Xp, "lots")
        testScheduler.advanceUntilIdle()
        val wrong = assertNotNull(screens.chronicle.confirmation.value)
        assertFalse(wrong.canKeep)
        assertEquals(SheetConfirmationText.NUMBER_ERROR, wrong.fields.first { it.field == SheetField.Xp }.error)
        screens.chronicle.type(SheetField.Xp, "4")
        screens.chronicle.type(SheetField.CharacterNumber, pip)
        testScheduler.advanceUntilIdle()
        val another = assertNotNull(screens.chronicle.confirmation.value)
        assertTrue(another.canKeep)
        assertNotNull(another.fields.first { it.field == SheetField.CharacterNumber }.warning)
    }

    @Test
    fun keepSavesThePdfAndTheTypedValues() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withoutSheet()
        screens.chronicle.attach(valeria, id, pdf)
        testScheduler.advanceUntilIdle()
        screens.chronicle.type(SheetField.Xp, "4")
        screens.chronicle.keep()
        testScheduler.advanceUntilIdle()
        assertNull(screens.chronicle.confirmation.value)
        assertEquals(pdf.toList(), assertNotNull(screens.store().chronicleFiles.value[id]).readBytes().toList())
        val sheet = open(screens, id)
        assertEquals("From the sheet: 4 XP", sheet.summary)
        assertEquals(ChronicleItem.Check, sheet.items[2])
    }

    @Test
    fun keepWaitsWhileAFieldHoldsTextThatIsNoValue() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withoutSheet()
        screens.chronicle.attach(valeria, id, pdf)
        testScheduler.advanceUntilIdle()
        screens.chronicle.type(SheetField.Funds, "plenty")
        screens.chronicle.keep()
        testScheduler.advanceUntilIdle()
        assertNotNull(screens.chronicle.confirmation.value)
        assertNull(screens.store().chronicleFiles.value[id])
    }

    @Test
    fun cancelLeavesTheStoreAsItWas() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withoutSheet()
        screens.chronicle.attach(valeria, id, pdf)
        testScheduler.advanceUntilIdle()
        screens.chronicle.cancel()
        testScheduler.advanceUntilIdle()
        assertNull(screens.chronicle.confirmation.value)
        assertNull(screens.store().chronicleFiles.value[id])
        assertFalse(open(screens, id).hasFile)
    }

    @Test
    fun checkingTheAttachedSheetStartsFromWhatWasKeptAndSavesNoNewFile() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withSheet()
        val before = assertNotNull(screens.store().chronicleFiles.value[id]).readBytes().toList()
        screens.chronicle.check(valeria, id)
        testScheduler.advanceUntilIdle()
        val confirmation = assertNotNull(screens.chronicle.confirmation.value)
        assertTrue(confirmation.isAttached)
        assertEquals(SheetConfirmationText.KEPT_NOTE, confirmation.note)
        assertEquals(listOf("123456-2002", "4", "30 gp"), confirmation.fields.map { it.text })
        screens.chronicle.type(SheetField.Xp, "5")
        screens.chronicle.keep()
        testScheduler.advanceUntilIdle()
        assertEquals(before, assertNotNull(screens.store().chronicleFiles.value[id]).readBytes().toList())
        assertTrue(assertNotNull(open(screens, id).summary).contains("5 XP"))
    }

    @Test
    fun removingASheetTakesItAwayAndAnotherCanBeAttachedAfterwards() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withSheet()
        screens.chronicle.remove(valeria, id)
        testScheduler.advanceUntilIdle()
        val removed = open(screens, id)
        assertFalse(removed.hasFile)
        assertNull(removed.summary)
        screens.chronicle.attach(valeria, id, pdf)
        screens.chronicle.keep()
        testScheduler.advanceUntilIdle()
        assertTrue(open(screens, id).hasFile)
    }

    @Test
    fun aWarningIsClearedAndTheSheetsAmountReplacesTheLedgers() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withSheet()
        val warning = open(screens, id).warnings.single()
        screens.chronicle.clearWarning(valeria, id, warning.id)
        testScheduler.advanceUntilIdle()
        assertTrue(open(screens, id).warnings.isEmpty())
        // The ledger holds what the user typed, so the sheet's gold disagrees with it.
        val earned = MoneyTarget.Earned(DemoChronicles.SESSION_KEY)
        screens.characters.ledger.commit(valeria, earned, 7 * Money.COPPER_PER_GOLD)
        screens.chronicle.check(valeria, id)
        testScheduler.advanceUntilIdle()
        screens.chronicle.type(SheetField.Funds, "5")
        screens.chronicle.keep()
        testScheduler.advanceUntilIdle()
        val funds = open(screens, id).warnings.single { it.isFunds }
        assertTrue(funds.offersSheetAmount)
        screens.chronicle.useSheetAmount(valeria, id)
        testScheduler.advanceUntilIdle()
        assertTrue(open(screens, id).warnings.none { it.isFunds })
    }

    @Test
    fun aSheetAddedAheadOfItsReportAsksForItsScenarioNumberAndTheDay() = storeTest { lane ->
        val screens = demo(lane)
        screens.chronicle.addChronicle(valeria, pdf)
        testScheduler.advanceUntilIdle()
        val confirmation = assertNotNull(screens.chronicle.confirmation.value)
        assertEquals(SheetConfirmationText.NEW_SHEET, confirmation.adventure)
        assertEquals("Scenario Number", confirmation.fields.first().title)
        assertNotNull(confirmation.day)
        assertNotNull(confirmation.unreportedNote)
        assertFalse(confirmation.canKeep)
        screens.chronicle.type(SheetField.Code, "6-04")
        testScheduler.advanceUntilIdle()
        assertTrue(assertNotNull(screens.chronicle.confirmation.value).canKeep)
        val before = assertNotNull(screens.characters.page.value).adventures.rows(AdventureSort.Date).size
        screens.chronicle.keep()
        testScheduler.advanceUntilIdle()
        assertEquals(before + 1, assertNotNull(screens.characters.page.value).adventures.rows(AdventureSort.Date).size)
    }

    @Test
    fun anUnreportedSheetIsRemovedByAsking() = storeTest { lane ->
        val screens = demo(lane, selected = pip)
        val id = screens.rows().first { !it.isReported }.sessionId
        val sheet = open(screens, id)
        val items = listOf(ChronicleItem.Open, ChronicleItem.Share, ChronicleItem.Check, ChronicleItem.RemoveAsking)
        assertEquals(items, sheet.items)
        assertTrue(assertNotNull(sheet.removal).message.startsWith("Deleting removes the sheet"))
        // Nothing here seems to be for another character, so these two change nothing.
        assertNull(sheet.elsewhere)
        screens.chronicle.keepWaiting(pip, id)
        screens.chronicle.move(pip, id)
        testScheduler.advanceUntilIdle()
        assertNull(open(screens, id).elsewhere)
        assertTrue(open(screens, id).hasFile)
    }

    @Test
    fun anUnreportedSheetIsDeletedOrFiledUnderAnAdventureTheCharacterHasPlayed() = storeTest { lane ->
        val screens = demo(lane, selected = pip)
        val id = screens.rows().first { !it.isReported }.sessionId
        val choices = assertNotNull(open(screens, id).removal).choices
        screens.chronicle.attachTo(pip, id, choices.first().sessionId)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
        assertTrue(assertNotNull(screens.characters.page.value).adventures.rows(AdventureSort.Date).all { it.isReported })
    }

    @Test
    fun deletingAnUnreportedSheetClosesItsPage() = storeTest { lane ->
        val screens = demo(lane, selected = pip)
        val id = screens.rows().first { !it.isReported }.sessionId
        open(screens, id)
        screens.chronicle.delete(pip, id)
        testScheduler.advanceUntilIdle()
        assertNull(screens.characters.sessionPage.value)
    }

    @Test
    fun theAdventuresButtonsShowTheSheetsSign() = storeTest { lane ->
        val screens = demo(lane)
        val buttons = screens.chronicle.buttons.value
        assertEquals(ChronicleButtonState.Kind.Warning, buttons.getValue(screens.withSheet()).kind)
        assertEquals(ChronicleButtonState.Kind.Add, buttons.getValue(screens.withoutSheet()).kind)
    }

    @Test
    fun aChangeArrivingAfterTheDemoEndsLeavesTheUsersOwnStoreAlone() = storeTest { lane ->
        val screens = demo(lane)
        val id = screens.withoutSheet()
        screens.chronicle.attach(valeria, id, pdf)
        testScheduler.advanceUntilIdle()
        screens.app.leaveDemo()
        testScheduler.advanceUntilIdle()
        screens.chronicle.keep()
        screens.chronicle.attach(valeria, id, pdf)
        screens.chronicle.remove(valeria, id)
        screens.chronicle.addChronicle(valeria, pdf)
        screens.chronicle.clearWarning(valeria, id, "any")
        testScheduler.advanceUntilIdle()
        val own = screens.store()
        assertFalse(screens.browser.isDemo.value)
        assertNull(own.allSettings.value[valeria])
        assertTrue(own.chronicleFiles.value.isEmpty())
        assertNull(screens.chronicle.confirmation.value)
    }
}

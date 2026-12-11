package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoChronicles
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a session's chronicle sheet section says (`ChronicleSheetSection`, `ChronicleMenu`, `SheetWarningViews`). */
class ChronicleSheetStateTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria = record("123456-2001")
    private val pip = record("123456-2002")

    private fun record(id: String): CharacterRecord = roster.characters.first { it.id == id }

    private val reported = valeria.sessions.first().session
    private val unreported = pip.sessions.first { !it.isReported }.session

    private fun mismatch(kind: SheetMismatch.Kind) = SheetMismatch.of(kind, "value", "A made-up disagreement")

    @Test
    fun aReportedSessionsSheetCanBeOpenedSharedCheckedAndRemoved() {
        val state = ChronicleSheetState.of(reported, valeria, SheetParts(hasFile = true))
        val items = listOf(ChronicleItem.Open, ChronicleItem.Share, ChronicleItem.Check, ChronicleItem.Remove)
        assertEquals(items, state.items)
        assertEquals(listOf("Open", "Share", "Check What Was Read…", "Remove"), state.items.map { it.title })
        assertNull(state.removal)
        assertTrue(state.hasReading)
    }

    @Test
    fun aSheetWithNothingKeptIsReadNotChecked() {
        val bare = valeria.sessions.last().session
        val state = ChronicleSheetState.of(bare, valeria, SheetParts(hasFile = true))
        assertEquals(ChronicleItem.Read, state.items[2])
        assertEquals("Read Sheet…", ChronicleItem.Read.title)
        assertNull(state.summary)
        assertFalse(state.hasReading)
    }

    @Test
    fun aSessionWithoutASheetOffersToAttachOneAndNothingElse() {
        val state = ChronicleSheetState.of(valeria.sessions.last().session, valeria, SheetParts(hasFile = false))
        assertEquals(listOf(ChronicleItem.AttachPdf), state.items)
        assertEquals("Attach PDF…", state.items.single().title)
        assertEquals("Attach", state.menuLabel)
        assertNotNull(state.invitation)
        assertTrue(state.warnings.isEmpty())
    }

    @Test
    fun anUnreportedSheetIsRemovedByAskingNeverAtOnce() {
        val choice = valeria.sessions.last()
        val parts = SheetParts(hasFile = true, withoutSheet = listOf(choice))
        val state = ChronicleSheetState.of(unreported, pip, parts)
        assertEquals(ChronicleItem.RemoveAsking, state.items.last())
        assertFalse(ChronicleItem.Remove in state.items)
        val removal = assertNotNull(state.removal)
        assertTrue(removal.offersAttaching)
        assertEquals(listOf(choice.id), removal.choices.map { it.sessionId })
        assertTrue(removal.message.contains("attach the sheet to that adventure"))
        assertFalse(ChronicleSheetState.of(unreported, pip, SheetParts(hasFile = true)).removal!!.offersAttaching)
    }

    @Test
    fun theWarningsOfAKeptSheetCarryTheirButtons() {
        val parts = SheetParts(
            hasFile = true, warnings = listOf(mismatch(SheetMismatch.Kind.Funds), mismatch(SheetMismatch.Kind.Xp))
        )
        val state = ChronicleSheetState.of(reported, valeria, parts)
        assertEquals(listOf(true, false), state.warnings.map { it.offersSheetAmount })
        assertEquals("Use the Sheet's Amount", SheetWarningState.USE_AMOUNT)
        assertEquals("Clear Warning", SheetWarningState.CLEAR)
        assertTrue(state.needsAttention)
    }

    @Test
    fun aSheetElsewhereNamesTheCharacterItSeemsToBeFor() {
        val elsewhere = ElsewhereState("A made-up sentence", "Sample Friend")
        val state = ChronicleSheetState.of(unreported, pip, SheetParts(hasFile = true, elsewhere = elsewhere))
        assertEquals("Move to Sample Friend", assertNotNull(state.elsewhere).moveText)
        assertEquals("Keep Waiting", ElsewhereState.KEEP_WAITING)
        assertTrue(state.needsAttention)
    }

    @Test
    fun theButtonShowsTheWarningThenTheSheetThenTheWayToAttach() {
        val warning = ChronicleButtonState(isAttached = true, hasWarnings = true)
        assertEquals(ChronicleButtonState.Kind.Warning, warning.kind)
        assertEquals("Chronicle sheet, with warnings", warning.label)
        assertTrue(warning.help.startsWith("This adventure's chronicle sheet has a warning"))
        val attached = ChronicleButtonState(isAttached = true, hasWarnings = false)
        assertEquals(ChronicleButtonState.Kind.Attached, attached.kind)
        assertEquals("Chronicle sheet", attached.label)
        assertEquals("This adventure's chronicle sheet", attached.help)
        val none = ChronicleButtonState(isAttached = false, hasWarnings = false)
        assertEquals(ChronicleButtonState.Kind.Add, none.kind)
        assertEquals("Attach chronicle sheet", none.label)
        assertEquals("Attach this adventure's chronicle sheet", none.help)
    }

    @Test
    fun theDemosKeptSheetIsSummarizedInTheSwiftsWords() {
        val state = ChronicleSheetState.of(reported, valeria, SheetParts(hasFile = true))
        assertTrue(assertNotNull(state.summary).startsWith("From the sheet: 4 XP"))
        assertEquals(DemoChronicles.reading.xp, 4.0)
    }
}

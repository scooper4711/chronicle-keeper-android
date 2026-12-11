package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoChronicles
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetDraft
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The confirmation's fields, notes and Keep (`SheetFields`, `SheetConfirmation`), from what the user typed. */
class SheetConfirmationStateTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val valeria = record("123456-2001")
    private val pip = record("123456-2002")
    private val credits = roster.characters.first { it.id.endsWith("-701") }
    private val now = Instant.parse("2026-12-01T10:00:00Z")
    private val pdf = "%PDF-1.4 a made-up sheet".toByteArray()

    private fun record(id: String): CharacterRecord = roster.characters.first { it.id == id }

    private fun candidate(
        record: CharacterRecord,
        session: PlayedSession,
        isAttached: Boolean = false,
        edit: (SheetDraft) -> SheetDraft = { it }
    ): SheetCandidate {
        val key = session.keyWithinCharacter
        val kept = if (isAttached) record.settings.wealth.sheetReadings[key] else null
        val currency = Currency.Gold
        val draft = SheetConfirmations.startingDraft(kept, session, currency, now)
        return SheetCandidate(record.id, session, pdf, isAttached, kept, edit(draft))
    }

    private fun stateOf(candidate: SheetCandidate, record: CharacterRecord) =
        SheetConfirmations.of(candidate, record, roster)

    private val reported
        get() = valeria.sessions.first().session

    @Test
    fun aReportedSessionHasTheThreeFieldsAndKeepsWithEmptyOnes() {
        val state = stateOf(candidate(valeria, reported), valeria)
        assertEquals(listOf("Character Number", "XP", "Gold"), state.fields.map { it.title })
        assertEquals(listOf("123456-2001", "4", "11.2"), state.fields.map { it.prompt })
        assertEquals(reported.adventure.title, state.adventure)
        assertEquals(SheetConfirmationText.TYPED_NOTE, state.note)
        assertNull(state.unreportedNote)
        assertNull(state.day)
        assertTrue(state.canKeep)
        assertEquals("Chronicle Sheet", state.title)
        assertEquals("Keep", state.keepText)
        assertEquals("Cancel", state.cancelText)
    }

    @Test
    fun aCampaignWithCreditsWritesCreditsAndItsOwnPrompt() {
        val session = UnreportedSheet.session("sample-sheet", SheetReading(), credits.summary)
        val state = stateOf(candidate(credits, session), credits)
        val funds = state.fields.last()
        assertEquals("Credits", funds.title)
        assertEquals("220", funds.prompt)
        assertTrue(state.fundsNote.startsWith("Credits includes Earn Income only where"))
    }

    @Test
    fun textThatIsNoValueIsAnErrorAndStopsKeep() {
        val typed = candidate(valeria, reported) { it.with(SheetField.Xp, "lots").with(SheetField.Funds, "x") }
        val state = stateOf(typed, valeria)
        assertFalse(state.canKeep)
        val errors = state.fields.associate { it.field to it.error }
        assertEquals(SheetConfirmationText.NUMBER_ERROR, errors[SheetField.Xp])
        assertEquals(SheetConfirmationText.NUMBER_ERROR, errors[SheetField.Funds])
        assertNull(errors[SheetField.CharacterNumber])
    }

    @Test
    fun aCharacterNumberOfAnotherCharacterWarnsUnderItsField() {
        val typed = candidate(valeria, reported) { it.with(SheetField.CharacterNumber, "123456-2002") }
        val field = stateOf(typed, valeria).fields.first { it.field == SheetField.CharacterNumber }
        assertNotNull(field.warning)
        assertNull(field.error)
    }

    @Test
    fun aKeptSheetReadAgainStartsFromWhatWasKeptAndSaysSo() {
        val state = stateOf(candidate(valeria, reported, isAttached = true), valeria)
        assertEquals(SheetConfirmationText.KEPT_NOTE, state.note)
        assertEquals(listOf("123456-2002", "4", "30 gp"), state.fields.map { it.text })
        assertTrue(state.isAttached)
        // The gold the sheet's own earlier reading put in the ledger isn't a disagreement.
        assertNull(state.fields.last().warning)
    }

    @Test
    fun aSheetAheadOfItsReportAsksForTheScenarioNumberAndStartsOnToday() {
        val session = pip.sessions.first { !it.isReported }.session
        val fresh = candidate(pip, session)
        assertEquals(DemoChronicles.unreportedReading.playedOn, "2026-11-16")
        val state = stateOf(fresh, pip)
        assertEquals(SheetField.Code, state.fields.first().field)
        assertEquals("Scenario Number", state.fields.first().title)
        assertEquals(SheetConfirmationText.UNREPORTED_NOTE, state.unreportedNote)
        assertEquals("Day Played", state.dayTitle)
        assertNotNull(state.day)
    }

    @Test
    fun aNewSheetCannotBeKeptWithoutAScenarioNumber() {
        val session = UnreportedSheet.session("sample-sheet", SheetReading(), pip.summary)
        val empty = SheetReadingFreeCandidate.of(pip, session, pdf, now)
        val state = stateOf(empty, pip)
        assertEquals(SheetConfirmationText.NEW_SHEET, state.adventure)
        assertFalse(state.canKeep)
        val typed = empty.withDraft(empty.draft.with(SheetField.Code, "6-04"))
        assertTrue(stateOf(typed, pip).canKeep)
        val wrong = empty.withDraft(empty.draft.with(SheetField.Code, "nonsense"))
        assertEquals(SheetConfirmationText.CODE_ERROR, stateOf(wrong, pip).fields.first().error)
    }

    @Test
    fun theKeptDayIsTheOneTheUserChoseEarlier() {
        val session = pip.sessions.first { !it.isReported }.session
        val kept = DemoChronicles.unreportedReading
        val draft = SheetConfirmations.startingDraft(kept, session, Currency.Gold, now)
        val day = assertNotNull(draft.day).atZone(ZoneId.systemDefault()).toLocalDate()
        assertEquals(LocalDate.parse("2026-11-16"), day)
        assertEquals("6-05", draft.code)
    }

    @Test
    fun theCorrectedReadingHoldsTheTypedValuesOverWhatWasKept() {
        val typed = candidate(valeria, reported, isAttached = true) { it.with(SheetField.Xp, "5") }
        val reading = SheetConfirmations.corrected(typed, valeria)
        assertEquals(5.0, reading.xp)
        assertEquals("6-20", reading.code)
        assertEquals(SheetReading.Source.PdfText, reading.source)
    }
}

/** A candidate for a new unreported sheet: nothing kept, the starting draft of today. */
private object SheetReadingFreeCandidate {
    fun of(record: CharacterRecord, session: PlayedSession, pdf: ByteArray, now: Instant): SheetCandidate {
        val draft = SheetConfirmations.startingDraft(null, session, Currency.Gold, now)
        return SheetCandidate(record.id, session, pdf, false, null, draft)
    }
}

package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The confirmation's fields: what was read as text, and the reading the user's edits make of it (R1.11). */
class SheetDraftTest {
    private val middleDot = "\u00B7"
    private val enDash = "\u2013"

    private fun reading(change: (SheetReading) -> SheetReading = { it }): SheetReading = change(
        SheetReading(source = SheetReading.Source.Recognized, code = "6-04", eventCode = "7654321")
    )

    private fun draft(number: String = "", xp: String = "", funds: String = ""): SheetDraft =
        SheetDraft(characterNumber = number, xp = xp, funds = funds)

    @Test
    fun theFieldsShowWhatWasRead() {
        val draft = SheetDraft.of(
            reading { it.copy(playerNumber = "123456", characterPart = "2001", xp = 4.0, funds = 22_000) },
            Currency.Credits
        )
        assertEquals("123456-2001", draft.characterNumber)
        assertEquals("4", draft.xp)
        assertEquals(Money.format(22_000, Currency.Credits), draft.funds)
    }

    @Test
    fun whatWasNotReadIsAnEmptyField() {
        val draft = SheetDraft.of(reading { it.copy(characterPart = "2001") }, Currency.Gold)
        assertEquals("2001", draft.characterNumber)
        assertTrue(draft.xp.isEmpty())
        assertTrue(draft.funds.isEmpty())
    }

    @Test
    fun anUneditedDraftGivesTheReadingBack() {
        val read = reading { it.copy(playerNumber = "123456", characterPart = "2001", xp = 0.5, funds = 1_120) }
        val draft = SheetDraft.of(read, Currency.Gold)
        assertTrue(draft.unreadableFields(Currency.Gold).isEmpty())
        assertEquals(read, draft.reading(read, Currency.Gold))
    }

    @Test
    fun editsReplaceWhatWasReadAndKeepTheRest() {
        val read = reading { it.copy(playerNumber = "123451", characterPart = "2001", xp = 4.0) }
        val corrected = draft(number = "123456-2001", xp = "2", funds = "11.2 gp").reading(read, Currency.Gold)
        assertEquals("123456", corrected.playerNumber)
        assertEquals(2.0, corrected.xp)
        assertEquals(Money.parse("11.2 gp", Currency.Gold), corrected.funds)
        assertEquals("6-04", corrected.code)
        assertEquals("7654321", corrected.eventCode)
        assertEquals(SheetReading.Source.Recognized, corrected.source)
    }

    @Test
    fun anEmptiedFieldIsAValueLeftUnread() {
        val read = reading { it.copy(characterPart = "2001", xp = 4.0, funds = 1_120) }
        val emptied = draft().reading(read, Currency.Gold)
        assertNull(emptied.characterPart)
        assertNull(emptied.xp)
        assertNull(emptied.funds)
        assertTrue(draft().unreadableFields(Currency.Gold).isEmpty())
    }

    /** An import made the session, and the player types the values of its chronicle sheet. */
    @Test
    fun whatIsTypedFromASheetIsNoLongerTheSpreadsheets() {
        val imported = reading { it.copy(origin = SheetReading.SPREADSHEET) }
        assertNull(draft(xp = "4").reading(imported, Currency.Gold).origin)
    }

    /** What the user typed, then the Organized Play number and the character's part it gives ("" for none). */
    @Test
    fun aCharacterNumberIsReadInItsParts() {
        val cases = listOf(
            listOf("2001", "", "2001"), listOf("-701", "", "701"), listOf("123456", "123456", ""),
            listOf("123456-", "123456", ""), listOf("123456 2001", "123456", "2001"),
            listOf("123456${enDash}2001", "123456", "2001")
        )
        for (typed in cases) {
            val corrected = draft(number = typed[0]).reading(SheetReading(), Currency.Gold)
            assertEquals(typed[1], corrected.playerNumber ?: "", "player number of '${typed[0]}'")
            assertEquals(typed[2], corrected.characterPart ?: "", "character part of '${typed[0]}'")
        }
    }

    @Test
    fun textThatIsNotAValueIsNamed() {
        val gold = Currency.Gold
        assertEquals(setOf(SheetField.CharacterNumber), draft(number = "Sample Hero").unreadableFields(gold))
        assertEquals(setOf(SheetField.CharacterNumber), draft(number = "1-2-3").unreadableFields(gold))
        assertEquals(setOf(SheetField.CharacterNumber), draft(number = "-").unreadableFields(gold))
        assertEquals(setOf(SheetField.Xp), draft(xp = "four").unreadableFields(gold))
        assertEquals(setOf(SheetField.Funds), draft(funds = "lots").unreadableFields(gold))
        assertNull(draft(funds = "lots").reading(SheetReading(), gold).funds)
    }

    // MARK: - A sheet added ahead of its report (R1.14)

    @Test
    fun theScenarioNumberShowsAsReadAndIsCorrectedAsTyped() {
        var draft = SheetDraft.of(reading(), Currency.Gold)
        assertEquals("6-04", draft.code)
        assertTrue(draft.hasCode)
        draft = draft.copy(code = "#6-5")
        assertEquals("6-05", draft.reading(reading(), Currency.Gold).code)
        draft = draft.with(SheetField.Code, "quest 14")
        assertEquals("quest 14", draft[SheetField.Code])
        assertEquals("Quest 14", draft.reading(reading(), Currency.Gold).code)
    }

    @Test
    fun aScenarioNumberThatIsNoneIsNamedAndAnEmptyOneIsMissing() {
        var draft = draft()
        assertFalse(draft.hasCode)
        assertTrue(draft.unreadableFields(Currency.Gold).isEmpty())
        draft = draft.copy(code = "the one with the carnival")
        assertFalse(draft.hasCode)
        assertEquals(setOf(SheetField.Code), draft.unreadableFields(Currency.Gold))
        // The number is the sheet's own on a reported session, where the field isn't shown.
        assertEquals("6-04", draft.reading(reading(), Currency.Gold).code)
    }

    @Test
    fun theDayPlayedIsKeptOnlyForASheetThatHasOne() {
        var draft = draft()
        assertNull(draft.reading(reading(), Currency.Gold).playedOn)
        draft = draft.copy(day = assertNotNull(SheetDay.localDate("2026-11-21")))
        assertEquals("2026-11-21", draft.reading(reading(), Currency.Gold).playedOn)
    }

    @Test
    fun aReadingIsSummedUpOnOneLine() {
        val read = reading { it.copy(playerNumber = "123456", characterPart = "2001", xp = 4.0, funds = 22_000) }
        assertEquals(
            "4 XP $middleDot ${Money.format(22_000, Currency.Credits)} $middleDot character 123456-2001",
            read.summary(Currency.Credits)
        )
        assertEquals("character 2001", reading { it.copy(characterPart = "2001") }.summary(Currency.Gold))
        assertEquals("nothing could be read for certain", SheetReading().summary(Currency.Gold))
    }

    /** Turning a sideways page reads it again: the fields take the new values, except one the user typed. */
    @Test
    fun aSheetReadAgainRefillsOnlyTheFieldsTheUserLeftAlone() {
        val earlier = draft()
        val shown = earlier.copy(xp = "2")
            .refilled(draft(number = "123456-2001", xp = "4", funds = "11.2 gp"), replacing = earlier)
        assertEquals("123456-2001", shown.characterNumber)
        assertEquals("2", shown.xp)
        assertEquals("11.2 gp", shown.funds)
    }

    // MARK: - Added for the port

    @Test
    fun aNewReadingIsTypedAndAFilledDraftOfItKeepsEveryOtherSource() {
        assertEquals(SheetReading.Source.Typed, SheetReading().source)
        val recognized = SheetReading(source = SheetReading.Source.PdfText, xp = 2.0)
        assertEquals(SheetReading.Source.PdfText, draft(xp = "3").reading(recognized, Currency.Gold).source)
    }

    @Test
    fun aLongSingleNumberIsTheOrganizedPlayNumberAndAShortOneTheCharactersPart() {
        assertEquals("12345", draft(number = "12345").reading(SheetReading(), Currency.Gold).playerNumber)
        assertEquals("2001", draft(number = "  2001 ").reading(SheetReading(), Currency.Gold).characterPart)
        assertEquals("701", draft(number = "${enDash}701").reading(SheetReading(), Currency.Gold).characterPart)
    }

    @Test
    fun aDayPlayedKeepsTheReadingsOwnDayWhenTheDraftHasNone() {
        val read = reading { it.copy(playedOn = "2026-05-01") }
        assertEquals("2026-05-01", draft().reading(read, Currency.Gold).playedOn)
    }
}

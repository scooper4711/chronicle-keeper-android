package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch.Kind
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The warnings a chronicle sheet raises against its session and the ledger (R1.12). */
class SheetCheckerTest {
    private val number = "123456-2001"
    private val session = SessionFactory.session(reputation = 4.0)

    /** Sample Hero (2001), who played the session, and Sample Friend (2002), with what Hero's sheet and ledger hold. */
    private fun checker(
        reading: SheetReading? = null,
        earned: Long? = null,
        campaign: Campaign = Campaign.Pathfinder2,
        session: PlayedSession = this.session
    ): SheetChecker {
        val key = session.keyWithinCharacter
        val settings = CharacterSettings(
            wealth = CharacterWealth(
                earned = listOfNotNull(earned?.let { key to it }).toMap(),
                sheetReadings = listOfNotNull(reading?.let { key to it }).toMap()
            )
        )
        val roster = CharacterRoster(
            summaries = listOf(
                CharacterSummary(number, campaign, "Sample Hero", emptyList(), emptyList()),
                CharacterSummary("123456-2002", campaign, "Sample Friend", emptyList(), emptyList())
            ),
            sessions = listOf(session),
            settings = mapOf(number to settings)
        )
        return SheetChecker(roster.characters[0], roster)
    }

    private fun reading(change: (SheetReading) -> SheetReading): SheetReading = change(SheetReading())

    private fun kinds(reading: SheetReading, earned: Long? = null): List<Kind> =
        checker(reading, earned).warnings(session).map { it.kind }

    @Test
    fun aSheetThatAgreesRaisesNothing() {
        val agreeing = reading {
            it.copy(code = "6-04", playerNumber = "123456", characterPart = "2001", xp = 4.0, funds = 2000)
        }
        assertTrue(kinds(agreeing, earned = 2000).isEmpty())
    }

    @Test
    fun aSessionWithoutAReadingRaisesNothing() {
        assertTrue(checker().warnings(session).isEmpty())
    }

    @Test
    fun anUnreadFieldRaisesNothing() {
        assertTrue(kinds(SheetReading(), earned = 2000).isEmpty())
    }

    // MARK: - Character

    @Test
    fun anotherCharactersPartWarnsAndNamesBoth() {
        val warnings = checker(reading { it.copy(characterPart = "2002") }).warnings(session)
        val warning = assertNotNull(warnings.firstOrNull())
        assertEquals(Kind.Character, warning.kind)
        assertEquals(
            "The sheet is for character number 2002, Sample Friend. " +
                "paizo.com reported this session for 2001, Sample Hero.",
            warning.message
        )
    }

    @Test
    fun aPartNoCharacterHasIsNamedByNumberOnly() {
        val warnings = checker(reading { it.copy(characterPart = "2702") }).warnings(session)
        val warning = assertNotNull(warnings.firstOrNull())
        assertTrue(warning.message.startsWith("The sheet is for character number 2702. "))
    }

    /** Recognition misread a digit of the real sheet's Organized Play number with full confidence. */
    @Test
    fun aDifferentOrganizedPlayNumberAloneDoesNotWarn() {
        assertTrue(kinds(reading { it.copy(playerNumber = "123451", characterPart = "2001") }).isEmpty())
    }

    // MARK: - Adventure

    @Test
    fun anotherAdventuresCodeWarns() {
        val warning = assertNotNull(checker(reading { it.copy(code = "6-05") }).warnings(session).firstOrNull())
        assertEquals(Kind.Adventure, warning.kind)
        assertEquals("The sheet is for 6-05. This session is #6-04: Sample Scenario 4.", warning.message)
    }

    @Test
    fun aSessionWithoutACodeIsNotCompared() {
        val unnumbered = SessionFactory.session(title = "Sample Day Adventure", summary = "")
        val checker = checker(reading { it.copy(code = "6-05") }, session = unnumbered)
        assertTrue(checker.warnings(unnumbered).isEmpty())
    }

    // MARK: - XP

    @Test
    fun xpThatDiffersFromTheRecordWarns() {
        val warning = assertNotNull(checker(reading { it.copy(xp = 2.0) }).warnings(session).firstOrNull())
        assertEquals(Kind.Xp, warning.kind)
        assertEquals("The sheet gives 2 XP. paizo.com's record gives 4.", warning.message)
    }

    @Test
    fun xpTheAdventureCannotGiveSaysItIsNotCounted() {
        val warning = assertNotNull(checker(reading { it.copy(xp = 9.0) }).warnings(session).firstOrNull())
        assertEquals(Kind.Xp, warning.kind)
        assertTrue(warning.message.endsWith("which this adventure can't give, so it isn't counted."))
    }

    /**
     * Reputation that is neither the full amount nor its half says nothing of the track, so the record's XP is a
     * guess from the character's default track.
     */
    @Test
    fun aRecordThatOnlyGuessesIsNotCompared() {
        val unclear = SessionFactory.session(reputation = 3.0)
        val checker = checker(reading { it.copy(xp = 2.0) }, session = unclear)
        assertTrue(checker.warnings(unclear).isEmpty())
    }

    @Test
    fun anEstimatedXPIsNotCompared() {
        val unruled = SessionFactory.session(title = "Sample Day Adventure", summary = "", reputation = null)
        val checker = checker(reading { it.copy(xp = 12.0) }, session = unruled)
        assertTrue(checker.warnings(unruled).isEmpty())
    }

    // MARK: - Gold

    @Test
    fun goldThatDiffersFromTheLedgerWarnsInTheCampaignsMoney() {
        val warning = assertNotNull(
            checker(reading { it.copy(funds = 2200) }, earned = 2000).warnings(session).firstOrNull()
        )
        assertEquals(Kind.Funds, warning.kind)
        assertTrue(warning.message.contains("gp"))
        val credits = checker(reading { it.copy(funds = 2200) }, earned = 2000, campaign = Campaign.Starfinder2)
        assertTrue(credits.warnings(session).firstOrNull()?.message?.contains("credits") == true)
    }

    @Test
    fun anEmptyLedgerFieldNeverDisagrees() {
        assertTrue(kinds(reading { it.copy(funds = 2200) }).isEmpty())
    }

    // MARK: - Clearing

    @Test
    fun aClearedWarningStaysAwayUntilTheSheetSaysSomethingElse() {
        var misread = reading { it.copy(characterPart = "2002", xp = 2.0) }
        val ids = checker(misread).warnings(session).map { it.id }
        assertEquals(listOf("character:2002", "xp:2.0"), ids)
        misread = misread.copy(clearedWarnings = ids.toSet())
        assertTrue(kinds(misread).isEmpty())
        misread = misread.copy(characterPart = "2702")
        assertEquals(listOf(Kind.Character), kinds(misread))
    }

    @Test
    fun theConfirmationSeesClearedMismatchesToo() {
        val misread = reading { it.copy(characterPart = "2002", clearedWarnings = setOf("character:2002")) }
        assertEquals(listOf(Kind.Character), checker(misread).mismatches(misread, session).map { it.kind })
    }

    // MARK: - A sheet added ahead of its report (R1.14)

    /** Sample Hero with a sheet paizo.com has no session for, beside the fixture's session of #6-04. */
    private fun unreported(reading: SheetReading): Pair<SheetChecker, PlayedSession> {
        val roster = UnreportedFactory.roster(sheets = mapOf("a" to reading))
        val record = roster.characters[0]
        return Pair(SheetChecker(record, roster), record.sessions[0].session)
    }

    @Test
    fun anUnreportedSheetIsComparedWithNoRecord() {
        // 2 XP on a session of the default track would disagree with a record's 4.
        val (checker, sheet) = unreported(UnreportedFactory.reading { it.copy(xp = 2.0, characterPart = "2001") })
        assertTrue(checker.warnings(sheet).isEmpty())
    }

    @Test
    fun anUnreportedSheetStillCantGiveImpossibleXP() {
        val (checker, sheet) = unreported(UnreportedFactory.reading { it.copy(xp = 7.0) })
        assertEquals(listOf(Kind.Xp), checker.warnings(sheet).map { it.kind })
    }

    @Test
    fun anUnreportedSheetForAnotherCharacterSaysWhoItWasAddedTo() {
        val (checker, sheet) = unreported(UnreportedFactory.reading { it.copy(characterPart = "2002") })
        val warning = assertNotNull(checker.warnings(sheet).firstOrNull())
        assertEquals(Kind.Character, warning.kind)
        assertEquals(
            "The sheet is for character number 2002, Sample Friend. You added it to 2001, Sample Hero.",
            warning.message
        )
    }

    @Test
    fun anUnreportedSheetOfAnAdventurePaizoAlreadyListsSaysSo() {
        val (checker, sheet) = unreported(UnreportedFactory.reading(code = "6-04"))
        val warning = assertNotNull(checker.warnings(sheet).firstOrNull())
        assertEquals(Kind.Adventure, warning.kind)
        assertEquals("adventure:listed:6-04", warning.id)
        assertTrue(
            warning.message.startsWith(
                "paizo.com already lists #6-04: Sample Scenario 4 for this character (played "
            )
        )
        assertTrue(
            warning.message.endsWith("unless a Replay covers this session, so check the scenario number.")
        )
    }

    // MARK: - A chronicle the character already has (#65)

    /** Sample Hero with these sheets and sessions, and the warnings of the session of the sheet with ID `id`. */
    private fun duplicate(
        id: String,
        sheets: Map<String, SheetReading>,
        sessions: List<PlayedSession> = listOf(SessionFactory.session())
    ): List<SheetMismatch> {
        val roster = UnreportedFactory.roster(sheets, sessions)
        val record = roster.characters[0]
        val sheet = assertNotNull(record.sessions.firstOrNull { it.session.unreportedID == id })
        return SheetChecker(record, roster).warnings(sheet.session)
    }

    @Test
    fun aSheetOfANewAdventureRaisesNothing() {
        assertTrue(duplicate("a", mapOf("a" to UnreportedFactory.reading(code = "6-05"))).isEmpty())
    }

    @Test
    fun aSheetOfAnAdventureTheCharacterHadGMCreditForSaysSo() {
        val credit = SessionFactory.session(
            title = "PFS(2ed) #6-05: Sample Tale - [Sample Con 2026]",
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 1.0, campaign = Campaign.Pathfinder2)
        )
        val warnings = duplicate("a", mapOf("a" to UnreportedFactory.reading(code = "6-05")), listOf(credit))
        val warning = assertNotNull(warnings.firstOrNull())
        assertEquals("adventure:listed:6-05", warning.id)
        assertTrue(warning.message.contains("for this character (GM credit, "))
    }

    @Test
    fun aSecondUnreportedSheetOfOneAdventureNamesTheFirst() {
        val first = UnreportedFactory.reading(code = "6-05") { it.copy(playedOn = "2026-05-01") }
        val second = UnreportedFactory.reading(code = "6-05") { it.copy(playedOn = "2026-06-01") }
        val sheets = mapOf("first" to first, "second" to second)
        val warning = assertNotNull(duplicate("second", sheets).firstOrNull())
        assertEquals("adventure:added:6-05", warning.id)
        assertTrue(warning.message.startsWith("This character already has a chronicle sheet of #6-05 (played "))
        assertTrue(duplicate("first", sheets).isEmpty())
    }

    @Test
    fun aSheetNotKeptYetIsComparedWithEveryOtherSheet() {
        val roster = UnreportedFactory.roster(sheets = mapOf("kept" to UnreportedFactory.reading(code = "6-05")))
        val record = roster.characters[0]
        val fresh = UnreportedSheet.session("new", SheetReading(), record.summary)
        val mismatches = SheetChecker(record, roster).mismatches(UnreportedFactory.reading(code = "6-05"), fresh)
        assertEquals(listOf("adventure:added:6-05"), mismatches.map { it.id })
    }

    // MARK: - Added for the port

    /** A typed sheet has no adventure number for a reported session, so the adventure is not compared there. */
    @Test
    fun aReportedSessionWithoutATypedAdventureNumberRaisesNoAdventureWarning() {
        assertTrue(kinds(SheetReading(characterPart = "2001", xp = 4.0)).isEmpty())
    }

    @Test
    fun aSheetOfASecondUnreportedSheetWithoutADuplicateMarkFindsNoEarlierCopy() {
        // Two sheets of one adventure: the first one has no earlier copy, so it takes the other as the only one.
        val sheets = mapOf(
            "first" to UnreportedFactory.reading(code = "6-05") { it.copy(playedOn = "2026-05-01") },
            "second" to UnreportedFactory.reading(code = "6-05") { it.copy(playedOn = "2026-06-01") }
        )
        assertNull(duplicate("first", sheets).firstOrNull())
    }

    @Test
    fun aRecordIdWithoutADashCompareNoCharacter() {
        val roster = CharacterRoster(
            listOf(CharacterSummary("2001", Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList())),
            listOf(SessionFactory.session(playerNumber = "2001")),
            mapOf("2001" to CharacterSettings())
        )
        val checker = SheetChecker(roster.characters[0], roster)
        val misread = SheetReading(characterPart = "2002")
        assertTrue(checker.mismatches(misread, roster.characters[0].sessions[0].session).isEmpty())
    }
}

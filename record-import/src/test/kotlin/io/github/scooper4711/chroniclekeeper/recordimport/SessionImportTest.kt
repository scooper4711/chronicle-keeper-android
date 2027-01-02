package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionImportTest {
    private val trip = ImportTrip()

    private fun sessions(lines: String, headings: String = "Character,Date,Scenario,Gold"): ImportFile =
        ImportFixture.file("$headings\n$lines")

    private fun fills(vararg headings: String): LineOutcome = LineOutcome.Fills(headings.toList())

    @Test
    fun aSinglePlayIsMeantWhateverTheDate() {
        val preview = trip.preview(sessions("2001,2026-01-01,#6-05,13.7"))
        assertEquals(listOf(fills("Gold")), preview.outcomes)
        assertEquals(listOf("1234#2"), preview.changedSessions)
        assertEquals(listOf<Long?>(1370), preview.changes.first().sessions.map { it.earned })
    }

    @Test
    fun ofSeveralPlaysTheNearestDayIsMeantAndATieIsAsked() {
        val near = trip.preview(sessions("2001,2026-12-01,#6-02,1\n2001,2026-10-04,#6-02,2"))
        assertEquals(listOf("1234#3", "1234#1"), near.changedSessions)
        // October 3 and December 5 are 63 days apart across the end of summer time, so make them 62.
        val third = ImportFixture.session("#6-02: The Lantern Fair", 8, "2026-10-05")
        trip.record = ImportFixture.record(sessions = ImportFixture.sessions + third)
        val file = sessions("2001,2026-10-04,#6-02,1")
        val asked = waits(WaitReason.SeveralSessions(listOf("1234#3", "1234#8", "1234#1")))
        assertEquals(listOf<LineOutcome>(asked), trip.preview(file).outcomes)
        trip.answer(2, file) { it.copy(session = "1234#8") }
        assertEquals(listOf("1234#8"), trip.preview(file).changedSessions)
        assertEquals(1, trip.preview(sessions("2001,,#6-02,1")).waiting.size)
    }

    @Test
    fun twoLinesForOneSessionAreAsked() {
        val file = sessions(
            "2001,2026-11-14,#6-05,1\n2001,2026-12-31,#6-05,2\n2001,2026-12-30,#7-01,3\n2001,2026-12-31,#7-01,3"
        )
        assertEquals(4, trip.preview(file).waiting.size)
        trip.answer(3, file) { it.copy(isAnother = true) }
        trip.answer(5, file) { it.copy(isLeftOut = true) }
        val expected = listOf(fills("Gold"), LineOutcome.Adds, LineOutcome.Adds, LineOutcome.LeftOut)
        assertEquals(expected, trip.preview(file).outcomes)
    }

    @Test
    fun aSessionNobodyReportedIsAddedLikeAChronicleSheets() {
        val file = sessions("2001,2026-12-31,7-1,4,A. Gamemaster", "Character,Date,Scenario,Gold,GM")
        val preview = trip.preview(file)
        assertEquals(listOf<LineOutcome>(LineOutcome.Adds), preview.outcomes)
        assertEquals(listOf<LineNote>(LineNote.NotTaken("GM", "A. Gamemaster")), preview.line(2).notes)
        val change = preview.changes.single().sessions.single()
        assertEquals("unreported/import-${file.id}-0000002", change.session.keyWithinCharacter)
        assertEquals("7-01", change.reading?.code)
        assertEquals("2026-12-31", change.reading?.playedOn)
        assertEquals(ImportFixture.now, change.reading?.addedAt)
    }

    @Test
    fun aLineWithoutAnAdventuresNumberIsFoundByTitleOrAsked() {
        val headings = "Character,Date,Scenario,Title,Gold"
        val named = trip.preview(sessions("2001,,,Crown of the made-up king,1", headings))
        assertEquals(listOf(fills("Gold")), named.outcomes)
        val file = sessions("2001,2026-12-31,BBox,,1", headings)
        assertEquals(waits(WaitReason.NeedsAdventure("BBox")), trip.preview(file).line(2).outcome)
        trip.answer(2, file) { it.copy(adventure = "#7-01") }
        assertEquals(listOf<LineOutcome>(LineOutcome.Adds), trip.preview(file).outcomes)
    }

    @Test
    fun seasonZeroIsNoAdventureAndANewSessionNeedsADay() {
        val preview = trip.preview(sessions("2001,2026-01-01,#0-01,1\n2001,,#7-01,1\n2001,soon,#7-02,1"))
        val expected = listOf(
            LineOutcome.Refused(LineRefusal.NoAdventure),
            waits(WaitReason.Missing("Date")),
            waits(WaitReason.Unreadable("Date", "soon"))
        )
        assertEquals(expected, preview.outcomes)
    }

    @Test
    fun anIDCountsOnlyWhenTheCharacterHasIt() {
        val preview = trip.preview(
            sessions("2001,,1,1234#3\n2001,#6-05,1,99#9\n2001,#6-05,1,1234#1", "Character,Scenario,Gold,Session ID")
        )
        val differs = waits(WaitReason.DiffersFromID("Scenario"))
        assertEquals(listOf(fills("Gold"), fills("Gold"), differs), preview.outcomes)
        assertEquals(listOf<LineNote>(LineNote.UnknownID("Session ID")), preview.line(3).notes)
        assertEquals(listOf("1234#3", "1234#2"), preview.changedSessions)
    }

    @Test
    fun whatThePlayerHasStays() {
        trip.have { it.copy(earned = mapOf("1234#2" to 500), earnedIncome = mapOf("1234#2" to 20)) }
        val preview = trip.write(
            sessions(
                "2001,#6-05,9,0.2,3,yes,7,held",
                "Character,Scenario,Gold,Earned Income,Chronicle,Replay,Pregen Level,Credit Applied"
            )
        )
        assertEquals(listOf(fills("Chronicle", "Replay", "Pregen Level", "Credit Applied")), preview.outcomes)
        assertEquals(listOf<LineNote>(LineNote.Keeps("Gold")), preview.line(2).notes)
        assertEquals(mapOf("1234#2" to 500L), trip.wealth.earned)
        assertEquals(mapOf("1234#2" to 3), trip.wealth.chronicleNumbers)
        assertEquals(mapOf("1234#2" to 7), trip.wealth.pregenLevels)
        assertEquals(mapOf("1234#2" to "held"), trip.wealth.creditTimings)
    }

    @Test
    fun nothingNewIsNothingToWrite() {
        val preview = trip.preview(sessions("2001,,#6-05,"))
        assertEquals(listOf<LineOutcome>(LineOutcome.IsThere), preview.outcomes)
        assertTrue(preview.changes.isEmpty())
    }

    @Test
    fun wordsAndNumbersNobodyKnowsAreNamedAndNotTaken() {
        val preview = trip.preview(
            sessions(
                "2001,#6-05,7,guessed,sometime\n2002,#6-02,8,counted,",
                "Character,Scenario,Chronicle,Chronicle From,Credit Applied"
            )
        )
        assertEquals(listOf<LineOutcome>(LineOutcome.IsThere, LineOutcome.IsThere), preview.outcomes)
        val named = listOf(
            LineNote.NotTaken("Chronicle From", "guessed"), LineNote.NotTaken("Credit Applied", "sometime")
        )
        assertEquals<List<LineNote>>(named, preview.line(2).notes)
    }

    @Test
    fun oneNumberCannotBeTwoChronicles() {
        trip.have { it.copy(chronicleNumbers = mapOf("1234#1" to 9)) }
        val preview =
            trip.preview(sessions("2001,#6-05,4\n2001,Crown,4\n2001,#7-01,9", "Character,Scenario,Chronicle"))
        assertEquals(fills("Chronicle"), preview.line(2).outcome)
        val titled = trip.preview(
            sessions(
                "2001,2026-11-14,#6-05,,4\n2001,2026-12-12,,Crown of the Made-Up King,4\n2001,2026-12-30,#7-01,,9",
                "Character,Date,Scenario,Title,Chronicle"
            )
        )
        val twice = waits(WaitReason.SameNumberTwice(4))
        val taken = waits(WaitReason.NumberTaken(9, "1234#1"))
        assertEquals(listOf<LineOutcome>(twice, twice, taken), titled.outcomes)
    }

    @Test
    fun experienceIsKeptOnlyWhereItDiffers() {
        fun experience(cells: String) = sessions("2001,#6-05,$cells", "Character,Scenario,XP,Track")
        assertEquals(LineOutcome.IsThere, trip.preview(experience("4,Normal")).line(2).outcome)
        assertEquals(fills("Track"), trip.preview(experience("2,Slow")).line(2).outcome)
        assertEquals(fills("Track", "XP"), trip.write(experience("3,slow")).line(2).outcome)
        assertEquals(SessionOverride(track = Track.Slow, xp = 3.0), override())
        val later = trip.preview(experience("1,Normal"))
        assertEquals(listOf<LineNote>(LineNote.Keeps("Track"), LineNote.Keeps("XP")), later.line(2).notes)
        assertTrue(later.changes.isEmpty())
    }

    /** A typed XP sets aside what the sheet says, its track too, so the track has to be written with it. */
    @Test
    fun aTrackTheSheetGaveIsKeptBesideAnotherXP() {
        trip.have { it.copy(sheetReadings = mapOf("1234#2" to SheetReading(xp = 2.0))) }
        val preview = trip.write(sessions("2001,#6-05,3,Slow", "Character,Scenario,XP,Track"))
        assertEquals(listOf(fills("XP", "Track")), preview.outcomes)
        assertEquals(SessionOverride(track = Track.Slow, xp = 3.0), override())
    }

    private fun override() = trip.record.settings[ImportFixture.VALERIA]?.overrides?.get("1234#2")

    @Test
    fun goldOfACampaignWithoutALedgerIsNotTaken() {
        val headings = "Character,Date,Scenario,Gold,Earned Income"
        val preview = trip.preview(sessions("701,2026-09-01,#3-01,500,2", headings))
        assertEquals(listOf<LineOutcome>(LineOutcome.IsThere), preview.outcomes)
        val named = listOf(LineNote.NotTaken("Gold", "500"), LineNote.NotTaken("Earned Income", "2"))
        assertEquals<List<LineNote>>(named, preview.line(2).notes)
    }

    @Test
    fun anAmountTheCurrencyCannotPayWaits() {
        val preview = trip.preview(sessions("7001,2026-12-06,#1-02,0.05"))
        assertEquals(waits(WaitReason.Unreadable("Gold", "0.05")), preview.line(2).outcome)
    }
}

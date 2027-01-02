package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Imports one after the other, and the report that comes later. */
class TwoImportsTest {
    private val purchases = ImportFixture.file(
        "Character,Item,Price,Bought After,Sold After\n2001,Healing Potion (Minor),,#6-02,\n" +
            "2001,Healing Potion (Minor),,#6-02,\n2001,Longsword,,,#6-05"
    )
    private val sessions = ImportFixture.file(
        "Character,Date,Scenario,Gold,Chronicle\n2001,2026-10-03,#6-02,13.7,5\n2001,2026-12-31,#7-01,20,"
    )

    @Test
    fun theOrderOfTheFilesDoesNotMatter() {
        val (oneByOne, other, together) = List(3) { ImportTrip() }
        oneByOne.write(purchases)
        oneByOne.write(sessions)
        other.write(sessions)
        other.write(purchases)
        together.write(purchases, sessions)
        assertEquals(together.record.settings, oneByOne.record.settings)
        assertEquals(together.record.settings, other.record.settings)
        assertEquals(3, together.wealth.purchases.size)
        assertTrue(together.preview(purchases, sessions).changes.isEmpty())
    }

    /** The numbers and sessions of a sessions.csv are there for the purchases beside it, wherever it is in the list. */
    @Test
    fun sessionsAreReadFirst() {
        val bought = ImportFixture.file("Character,Item,Bought After\n2001,Longsword,5\n2001,Longsword,#7-01")
        val preview = ImportTrip().preview(bought, sessions)
        assertTrue(preview.numbers.isEmpty())
        val places = listOf("1234#1", "unreported/import-${sessions.id}-0000003")
        assertEquals(places, preview.added.map { it.boughtAfter })
        assertEquals(listOf(bought.id, bought.id, sessions.id, sessions.id), preview.lines.map { it.file })
    }

    /** People download the same table twice, and choose both. */
    @Test
    fun aNewerCopyBesideTheOldOneDoublesNothing() {
        val newer = ImportFixture.file(
            "Character,Item,Price,Bought After,Sold After\n2001,Healing Potion (Minor),,#6-02,\n" +
                "2001,Healing Potion (Minor),,#6-02,#6-05\n2001,Longsword,,,#6-05\n2001,Healing Potion (Lesser),,4,"
        )
        val more = ImportFixture.file("Character,Date,Scenario,Gold\n2001,2026-12-31,#7-01,20\n2001,,#6-05,3")
        val counted = ImportFixture.file("Character,Item,Bought After\n2001,Candle (10),6\n2001,Candle (10),7")
        val also = ImportFixture.file("Character,Item,Bought After\n2001,Odd Ring,1\n2001,Candle (10),8")
        val (together, oneByOne) = List(2) { ImportTrip() }
        val preview = together.write(purchases, sessions, newer, more, counted, also)
        for (file in listOf(sessions, more, purchases, newer, counted, also)) oneByOne.write(file)
        assertEquals(oneByOne.record.settings, together.record.settings)
        assertEquals(3, together.wealth.purchases.size)
        assertEquals(2, preview.added.count { it.soldAfter == "1234#2" })
        assertTrue(preview.changes.flatMap { it.filled }.isEmpty())
        assertEquals(3, preview.numbers.single().lines)
        assertEquals(listOf(6, 7, 8), preview.numbers.single().numbers.map { it.number })
    }

    /** A number that comes to mean another adventure doesn't double the purchase. */
    @Test
    fun aMovedNumberIsAskedAbout() {
        val bought = ImportFixture.file("Character,Item,Bought After\n2001,Longsword,2")
        val confirmed = mapOf(ImportFixture.VALERIA to mapOf(2 to "1234#2"))
        val trip = ImportTrip(answers = ImportAnswers(numbers = confirmed))
        trip.write(bought)
        trip.write(ImportFixture.file("Character,Scenario,Date,Chronicle\n2001,#6-02,2026-10-03,2"))
        assertEquals(listOf<LineOutcome>(LineOutcome.IsThere), trip.preview(bought).outcomes)
        val again = ImportFixture.file("Character,Item,Bought After\n2001,longsword,2")
        val place = Landing("1234#2", "#6-05: Ashes Over Highhelm", day = "2026-11-14")
        assertEquals(waits(WaitReason.AtAnotherPlace(place)), trip.preview(again).line(2).outcome)
    }

    @Test
    fun aReportedSessionWithASheetGetsTheGold() {
        val trip = ImportTrip()
        trip.have { it.copy(sheetReadings = mapOf("1234#2" to SheetReading())) }
        val preview = trip.write(ImportFixture.file("Character,Date,Scenario,Gold\n2001,2026-11-30,#6-05,8"))
        assertEquals(listOf<LineOutcome>(LineOutcome.Fills(listOf("Gold"))), preview.outcomes)
        assertEquals(mapOf("1234#2" to 800L), trip.wealth.earned)
    }

    /** The sheet matcher finds an imported session's report as it finds a chronicle sheet's (R1.15). */
    @Test
    fun theReportTakesOverTheImportedSession() {
        val trip = ImportTrip()
        trip.write(sessions)
        val all = ImportFixture.sessions + ImportFixture.session("#7-01: Made Up", 9, "2026-12-30")
        trip.record = ImportFixture.record(trip.record.settings, all)
        val roster = CharacterRoster(ImportFixture.summaries, all, trip.record.settings)
        val matcher = PendingSheetMatcher(roster.characters) { _, _ -> false }
        assertEquals(listOf("1234#9"), matcher.adoptions.map { it.session.keyWithinCharacter })
        // Before it is matched, the file's line stays with the session it made.
        assertTrue(trip.preview(sessions).changes.isEmpty())
    }

    @Test
    fun theSamePreviewComesOutEachTime() {
        assertEquals(ImportTrip().preview(purchases, sessions), ImportTrip().preview(purchases, sessions))
    }
}

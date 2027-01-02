package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaceTest {
    private val trip = ImportTrip()

    private fun places(bought: String, sold: String = "", ids: String = ","): ImportFile = ImportFixture.file(
        "Character,Item,Bought After,Sold After,Bought After ID,Sold After ID\n2001,Longsword,$bought,$sold,$ids"
    )

    private fun report(bought: String, sold: String = "", ids: String = ","): LineReport =
        trip.preview(places(bought, sold, ids)).line(2)

    @Test
    fun aScenarioMeansItsFirstPlayAndForASaleTheFirstAfterThePurchase() {
        assertEquals("1234#1", report("#6-02").boughtAfter?.key)
        assertEquals("1234#3", report("#6-05", "#6-02").soldAfter?.key)
        assertEquals("1234#1", report("", "#6-02").soldAfter?.key)
        assertEquals(waits(WaitReason.NotPlayed("6-99")), report("#6-99").outcome)
    }

    @Test
    fun aSaleNeverComesBeforeThePurchase() {
        val early = waits(WaitReason.SoldBeforeBought)
        assertEquals(early, report("2026-12-31", "#6-05").outcome)
        assertEquals(early, report("#6-05", "2026-10-31").outcome)
        assertEquals(early, report("#6-05", "start").outcome)
        assertEquals("", report("start", "start").soldAfter?.key)
    }

    @Test
    fun aDayMeansTheLastAdventureUpToIt() {
        val landing = Landing("1234#2", "#6-05: Ashes Over Highhelm", day = "2026-11-14", upTo = "2026-11-20")
        assertEquals(landing, report("2026-11-20").boughtAfter)
        assertEquals("1234#2", report("2026-11-14").boughtAfter?.key)
        assertEquals("", report("2026-09-01").boughtAfter?.key)
    }

    @Test
    fun aRepeatThatDoesNotCountTakesNothing() {
        trip.record = trip.record.copy(settings = emptyMap())
        assertEquals(waits(WaitReason.SoldBeforeBought), report("#6-05", "#6-02").outcome)
        assertEquals("1234#2", report("2026-12-06").boughtAfter?.key)
        val named = report("2026-12-05", ids = "1234#3,")
        assertEquals(waits(WaitReason.DoesNotCount("#6-02: The Lantern Fair")), named.outcome)
    }

    @Test
    fun aColumnAndItsIDMustAgree() {
        assertEquals(LineOutcome.Adds, report("#6-02", ids = "1234#1,").outcome)
        assertEquals("1234#3", report("", ids = "1234#3,").boughtAfter?.key)
        assertNull(report("2026-12-05", ids = "1234#3,").boughtAfter?.upTo)
        val differs = waits(WaitReason.DiffersFromID("Bought After"))
        assertEquals(differs, report("#6-02", ids = "1234#2,").outcome)
        assertEquals(differs, report("#6-99", ids = "1234#2,").outcome)
        assertEquals(LineOutcome.Adds, report("start", "#6-05", ids = "START,1234#2").outcome)
        // The ID says which one, so the number isn't asked about.
        assertEquals(LineOutcome.Adds, report("2", ids = "1234#2,").outcome)
    }

    @Test
    fun anUnknownIDFallsBackToTheReadableColumn() {
        val known = report("#6-05", ids = "99#9,")
        assertEquals("1234#2", known.boughtAfter?.key)
        assertEquals(setOf(LineNote.UnknownID("Bought After ID"), LineNote.ListPrice), known.notes.toSet())
        assertEquals(waits(WaitReason.PlaceUnknown("Bought After")), report("", ids = "99#9,").outcome)
        assertEquals(waits(WaitReason.PlaceUnknown("Sold After")), report("", "", ids = ",99#9").outcome)
    }

    @Test
    fun anAnswerNamesThePlace() {
        val file = places("somewhere", "later")
        assertEquals(waits(WaitReason.Unreadable("Bought After", "somewhere")), trip.preview(file).line(2).outcome)
        trip.answer(2, file) { it.copy(boughtAfter = "1234#2") }
        assertEquals(waits(WaitReason.Unreadable("Sold After", "later")), trip.preview(file).line(2).outcome)
        trip.answer(2, file) { it.copy(soldAfter = "1234#4") }
        assertEquals("1234#4", trip.preview(file).added.single().soldAfter)
        trip.answer(2, file) { it.copy(soldAfter = "gone#1") }
        assertEquals(1, trip.preview(file).waiting.size)
    }

    @Test
    fun aCountedNumberIsConfirmedOnceForACharacter() {
        val file = ImportFixture.file(
            "Character,Item,Bought After,Sold After\n2001,Longsword,2,\n2001,Candle (10),#001,3\n" +
                "2001,Longsword,#6-05,\n2001,Longsword,9,"
        )
        val open = trip.preview(file)
        val counted = waits(WaitReason.CountedNumber)
        val none = waits(WaitReason.NoSuchChronicle(number = 9, last = 4))
        assertEquals(listOf(counted, counted, LineOutcome.Adds, none), open.outcomes)
        assertEquals(2, open.numbers.single().lines)
        assertEquals(listOf(1, 2, 3), open.numbers.single().numbers.map { it.number })
        assertEquals("#6-02: The Lantern Fair", open.numbers.single().numbers.last().session.title)
        val confirmed = mapOf(1 to "1234#1", 2 to "1234#2", 3 to "1234#3")
        trip.answers = ImportAnswers(numbers = mapOf(ImportFixture.VALERIA to confirmed))
        assertEquals(3, trip.preview(file).added.size)
        assertTrue(trip.preview(file).numbers.isEmpty())
        // An older session turns up: every number means another session now, so the question comes back.
        withSession(ImportFixture.session("#6-01: Made Up", 9, "2026-09-01"))
        assertEquals(1, trip.preview(file).added.size)
        val asked = trip.preview(file).numbers.single().numbers.map { it.session.key }
        assertEquals(listOf("1234#9", "1234#1", "1234#2"), asked)
    }

    private fun withSession(session: PlayedSession) {
        trip.record = ImportFixture.record(sessions = ImportFixture.sessions + session)
    }

    @Test
    fun aNumberSomebodyKnowsIsNotAskedAbout() {
        trip.have { it.copy(chronicleNumbers = mapOf("1234#2" to 7, "1234#4" to 7)) }
        assertEquals(waits(WaitReason.SeveralChronicles(7)), report("7").outcome)
        trip.have { it.copy(chronicleNumbers = mapOf("1234#2" to 7)) }
        assertEquals("1234#2", report("7").boughtAfter?.key)
    }
}

package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Files that a player made by hand. */
class HandMadeFileTest {
    private fun purchases(text: String, answers: FileAnswers = FileAnswers()): List<PurchasesFile.Row> =
        PurchasesFile.rows(table(text), answers)

    @Test
    fun twoColumnsAreEnough() {
        val row = purchases("Character,Item\n2001,Rope\n").first()
        assertEquals(Cell.Value("2001"), row.character)
        assertEquals(Cell.Value("Rope"), row.item)
        assertEquals(Cell.Missing, row.price)
        assertNull(row.restored(null, Currency.Gold))
    }

    @Test
    fun placesAreReadAsPeopleWriteThem() {
        val places = mapOf(
            "3" to LedgerPlace.Chronicle(3), "#003" to LedgerPlace.Chronicle(3),
            "#2-13" to LedgerPlace.Adventure("2-13"), "2-13" to LedgerPlace.Adventure("2-13"),
            "02-3" to LedgerPlace.Adventure("2-03"), "#6-02: The Lantern Fair" to LedgerPlace.Adventure("6-02"),
            "Q14" to LedgerPlace.Adventure("Quest 14"), "Q 22" to LedgerPlace.Adventure("Quest 22"),
            "B10" to LedgerPlace.Adventure("Bounty 10"), "quest 3" to LedgerPlace.Adventure("Quest 3"),
            "Start" to LedgerPlace.Start
        )
        for ((text, place) in places) {
            val row = purchases("Character,Item,Bought After\n2001,Rope,$text\n").first()
            assertEquals(Cell.Value(place), row.boughtAfter, text)
        }
        for (text in listOf("0", "123-4", "the fair")) {
            val row = purchases("Character,Item,Bought After\n2001,Rope,$text\n").first()
            assertEquals(Cell.Unreadable(text), row.boughtAfter)
        }
    }

    @Test
    fun aDayThatMeansTwoThingsIsSettledByItsColumnOrAsked() {
        val file = "Character,Item,Bought After\n1,Rope,2/4/2026\n"
        val april = Cell.Value(LedgerPlace.Day(LocalDate.of(2026, 4, 2)))
        assertEquals(Cell.Ambiguous("2/4/2026"), purchases(file).first().boughtAfter)
        assertEquals(april, purchases(file + "1,Oil,14/2/2026\n").first().boughtAfter)
        assertEquals(april, purchases(file, FileAnswers(dayOrder = DayText.Order.DayFirst)).first().boughtAfter)
    }

    @Test
    fun moneyIsReadWithItsUnitAndNeverGuessed() {
        val rows = purchases("Character,Item,Price\n1,A,13.70gp\n1,B,\"1,234\"\n1,C,a lot\n1,D,0.001\n")
        assertEquals(1370L, rows[0].price.value?.copper(Currency.Gold))
        assertEquals(123_400L, rows[1].price.value?.copper(Currency.Gold))
        assertEquals(Cell.Unreadable("a lot"), rows[2].price)
        assertEquals(Cell.Unreadable("0.001"), rows[3].price)
        val alone = "Character,Item,Price\n1,B,\"1,234\"\n"
        assertEquals(Cell.Ambiguous("1,234"), purchases(alone).first().price)
        val point = FileAnswers(decimalMark = NumberText.DecimalMark.Point)
        assertEquals("1234", purchases(alone, point).first().price.value.toString())
        // No coin is worth a thousandth, so the line waits with its text.
        val comma = FileAnswers(decimalMark = NumberText.DecimalMark.Comma)
        assertEquals(Cell.Unreadable("1,234"), purchases(alone, comma).first().price)
        // "1,230" has both readings, so the question is asked for it too.
        val both = alone.replace("1,234", "1,230")
        assertEquals(Cell.Ambiguous("1,230"), purchases(both).first().price)
        assertEquals("1230", purchases(both, point).first().price.value.toString())
        assertEquals("1.23", purchases(both, comma).first().price.value.toString())
    }

    @Test
    fun goldAloneChangesNothingElse() {
        val row = SessionsFile.rows(table("Character,Date,Scenario,Gold\n2001,2026-10-03,#6-02,20\n")).first()
        assertEquals(Cell.Value("6-02"), row.scenario)
        val settings = RecordFixture.settings.getValue(RecordFixture.VALERIA)
        val earned = settings.wealth.earned + ("1234#1" to 2000L)
        assertEquals(
            settings.copy(wealth = settings.wealth.copy(earned = earned)),
            row.restored(settings, "1234#1", RecordFixture.sessions[0], Currency.Gold)
        )
    }

    @Test
    fun aReplayIsReadAsPeopleWriteIt() {
        val words = mapOf("yes" to true, "X" to true, "No" to false, "0" to false)
        for ((word, isReplay) in words) {
            val row = SessionsFile.rows(table("Replay\n$word\n")).first()
            assertEquals(Cell.Value(isReplay), row.replay, word)
        }
        assertEquals(Cell.Unreadable("maybe"), SessionsFile.rows(table("Replay\nmaybe\n")).first().replay)
    }

    @Test
    fun levelsAreReadAsPeopleWriteThem() {
        for (text in listOf("1 to 4", "1-4", "1 \u2013 4")) {
            val reading = SheetsFile.rows(table("Session ID,Levels\n1234#1,$text\n")).first()
                .restored(null, Currency.Gold)
            assertEquals(LevelRange(1, 4), reading?.levels, text)
        }
    }

    @Test
    fun aHandMadeNumberIsATypedOne() {
        val numbers = mapOf(
            "Chronicle\n5\n" to Cell.Value(5), "Chronicle\n1000\n" to Cell.Unreadable("1000"),
            "Chronicle,Chronicle From\n5,Sheet\n" to Cell.Value(5),
            "Chronicle,Chronicle From\n5,dreamed\n" to Cell.Unreadable("dreamed"),
            "Chronicle,Chronicle From\n5,\n" to Cell.Value(5)
        )
        for ((text, number) in numbers) {
            assertEquals(number, SessionsFile.rows(table(text)).first().knownChronicle, text)
        }
    }
}

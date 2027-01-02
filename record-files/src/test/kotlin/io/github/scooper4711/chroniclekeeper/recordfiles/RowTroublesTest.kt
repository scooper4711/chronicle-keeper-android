package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** What a row says of its cells that can't be taken as they are. */
class RowTroublesTest {
    private fun purchase(headings: String, cells: String): PurchasesFile.Row =
        PurchasesFile.rows(table("Character,Item,$headings\n2001,Rope,$cells\n"), FileAnswers()).single()

    private fun session(headings: String, cells: String): SessionsFile.Row =
        SessionsFile.rows(table("Character,$headings\n2001,$cells\n"), FileAnswers()).single()

    @Test
    fun aCellWithTwoMeaningsNamesItsQuestion() {
        val troubles = purchase("Price,Bought After", "\"1,234\",11/12/2026").troubles
        val expected = listOf(
            CellTrouble("Price", "1,234", FileAnswers.Question.DecimalMark),
            CellTrouble("Bought After", "11/12/2026", FileAnswers.Question.DayOrder)
        )
        assertEquals(expected, troubles)
    }

    @Test
    fun whatCannotBeReadHasNoQuestion() {
        assertEquals(listOf(CellTrouble("Quantity", "some")), purchase("Quantity,Level", "some,3").troubles)
        val session = session("Date,XP,Replay", "soon,lots,perhaps")
        assertEquals(listOf("Date", "XP", "Replay"), session.troubles.map { it.heading })
        assertEquals(emptyList(), session("Date,Gold", "2026-12-31,").troubles)
    }

    /** They only keep their own value out. */
    @Test
    fun anUnknownWordOrAdventureIsNoTroubleOfASession() {
        assertEquals(emptyList(), session("Scenario,Chronicle From", "BBox,guessed").troubles)
    }

    @Test
    fun aTextTooLongForANameIsRefusedInARestoreToo() {
        val headings = "Price,Quantity,Purchase ID,Bought After ID,Added"
        val (most, more) = List(2) { "x".repeat(Limits.TEXT_BYTES + it) }
        val added = "start,2026-12-31T10:00:00Z"
        assertNotNull(purchase(headings, "1,1,$most,$added").restored(null, Currency.Gold))
        val long = purchase(headings, "1,1,$more,$added")
        assertEquals(listOf(CellTrouble("Purchase ID", more)), long.troubles)
        assertNull(long.restored(null, Currency.Gold))
    }

    @Test
    fun bytesAreCountedAndNotLetters() {
        val most = "\u00E9".repeat(Limits.TEXT_BYTES / 2)
        assertEquals(emptyList(), purchase("Item ID", most).troubles)
        assertEquals(listOf("Item ID"), purchase("Item ID", most + "x").troubles.map { it.heading })
    }
}

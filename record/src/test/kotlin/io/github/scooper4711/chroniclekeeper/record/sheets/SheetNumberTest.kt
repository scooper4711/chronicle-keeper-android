package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The numbers written in a chronicle sheet's boxes (the Swift's `SheetNumberTests`). */
class SheetNumberTest {
    @Test
    fun xpAsWritten() {
        val cases = listOf(
            "4" to 4.0, "+ 4" to 4.0, "4.0" to 4.0, "2" to 2.0, "0,5" to 0.5, "12" to 12.0, "2 XP" to 2.0,
            "1.50" to 1.5
        )
        for ((text, xp) in cases) assertEquals(xp, SheetNumber.xp(text), "xp of '$text'")
    }

    @Test
    fun whatIsNotXP() {
        for (text in listOf("", "four", "4/4", "4 2", "123", "-4")) {
            assertNull(SheetNumber.xp(text), "xp of '$text'")
        }
    }

    @Test
    fun goldAsWritten() {
        val cases = listOf(
            "220" to 22_000L, "+ 11.2" to 1_120L, "13,2" to 1_320L, "14 gp" to 1_400L, "176.00" to 17_600L,
            "1,234" to 123_400L, "1.234" to 123_400L, "12 345" to 1_234_500L, "0.05" to 5L, "0" to 0L
        )
        for ((text, copper) in cases) assertEquals(copper, SheetNumber.funds(text, Currency.Gold), "gold of '$text'")
    }

    @Test
    fun creditsAsWritten() {
        val cases = listOf("220" to 2_200L, "+ 220" to 2_200L, "220 credits" to 2_200L, "1,400 cr" to 14_000L,
            "38.5" to 385L)
        for ((text, copper) in cases) {
            assertEquals(copper, SheetNumber.funds(text, Currency.Credits), "credits of '$text'")
        }
    }

    @Test
    fun whatIsNotAnAmount() {
        for (text in listOf("", "14 gp 4 sp", "eleven", "11.234.5", "11.2.3", "1,23,4", "-5")) {
            assertNull(SheetNumber.funds(text, Currency.Gold), "gold of '$text'")
        }
    }

    /** A credit is worth a silver piece, so a hundredth of one is less than a copper. */
    @Test
    fun aFractionOfACopperIsNotAnAmount() {
        assertNull(SheetNumber.funds("38.55", Currency.Credits))
    }

    @Test
    fun eventCodesLoseTheirSeparators() {
        assertEquals("1234567", SheetNumber.eventCode("1,234,567"))
        assertEquals("1234567", SheetNumber.eventCode("1 234 567"))
        assertNull(SheetNumber.eventCode("12"))
        assertNull(SheetNumber.eventCode("Sample Con"))
    }

    @Test
    fun digitRunsAreReadLeftToRight() {
        assertEquals(listOf("123456", "2001"), SheetNumber.digitRuns("123456\u2022 2001"))
        assertEquals(listOf("123456", "2001"), SheetNumber.digitRuns("123456-2001"))
        assertTrue(SheetNumber.digitRuns("none").isEmpty())
    }

    @Test
    fun anAmountNobodyMeansIsNotRead() {
        val texts = listOf(
            "100000000.01", "100,000,001", "99999999999999999", "999,999,999,999,999,999", "9223372036854775807"
        )
        for (text in texts) assertNull(SheetNumber.funds(text, Currency.Gold), "gold of '$text'")
        assertEquals(10_000_000_000L, SheetNumber.funds("100,000,000", Currency.Gold))
        assertEquals(1_000_000_000L, SheetNumber.funds("100000000", Currency.Credits))
    }

    // MARK: - Added for the port

    @Test
    fun anAmountTooLargeForACopperCountIsNotAnAmount() {
        assertNull(SheetNumber.funds("99999999999999999999", Currency.Gold))
        assertNull(SheetNumber.funds("92233720368547758", Currency.Gold))
        assertNull(SheetNumber.funds("999,999,999,999,999,999,999", Currency.Gold))
    }
}

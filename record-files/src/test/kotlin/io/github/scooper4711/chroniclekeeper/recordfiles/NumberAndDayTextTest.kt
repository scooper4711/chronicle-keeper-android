package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.recordfiles.NumberText.DecimalMark
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumberTextTest {
    @Test
    fun aClearNumberIsRead() {
        val numbers = listOf(
            "13.7" to "13.7", "13,70" to "13.7", "1,234.50" to "1234.5", "1.234,50" to "1234.5",
            "1,234,567" to "1234567", "0,125" to "0.125", "1 234,5" to "1234.5", "1\u202F234" to "1234",
            "-3" to "-3", "\u22123.5" to "-3.5", ".5" to "0.5", "7" to "7", "1234,567" to "1234.567", "100" to "100"
        )
        for ((text, value) in numbers) {
            assertEquals(Meaning.Clear(BigDecimal(value).stripTrailingZeros()), NumberText.meaning(text), text)
        }
    }

    @Test
    fun aThousandOrAFractionIsAmbiguous() {
        for (text in listOf("1,234", "12.500", "-1,000")) {
            assertEquals(Meaning.Ambiguous, NumberText.meaning(text), text)
        }
    }

    @Test
    fun anythingElseIsNoNumber() {
        val texts = listOf("", "abc", "1,23,4.5", "1.2.3", ".", "12gp", "1-2", "1,2345,678", "\u0663", "9".repeat(40))
        for (text in texts) assertEquals(Meaning.None, NumberText.meaning(text), text)
    }

    @Test
    fun theRestOfTheColumnSettlesIt() {
        assertEquals(DecimalMark.Point, NumberText.decimalMark(listOf("1,234", "0.5")))
        assertEquals(DecimalMark.Comma, NumberText.decimalMark(listOf("1,234", "0,5")))
        assertNull(NumberText.decimalMark(listOf("1,234", "7")))
        assertNull(NumberText.decimalMark(listOf("0.5", "0,5")))
        assertEquals(BigDecimal("1234"), NumberText.value("1,234", DecimalMark.Point))
        assertEquals(BigDecimal("1.234"), NumberText.value("1,234", DecimalMark.Comma))
        assertNull(NumberText.value("rope", DecimalMark.Point))
    }
}

class DayTextTest {
    @Test
    fun aClearDateIsRead() {
        val days = listOf(
            "2026-12-31" to "2026-12-31", "2026/2/4" to "2026-02-04", "12/31/2026" to "2026-12-31",
            "31/12/2026" to "2026-12-31", "4.2.2026" to "2026-02-04", "3/3/2026" to "2026-03-03",
            "12/31/26" to "2026-12-31", "2026-12-31 18:30" to "2026-12-31", "2026-12-31T18:30:00Z" to "2026-12-31",
            "2024-02-29" to "2024-02-29"
        )
        for ((text, day) in days) assertEquals(Meaning.Clear(LocalDate.parse(day)), DayText.meaning(text), text)
    }

    @Test
    fun anythingElseIsNoDay() {
        val texts = listOf(
            "2026-02-30", "2025-02-29", "13/13/2026", "2-13", "#2-13", "3", "", "12/31", "1/2-2026", "123/1/2026",
            "1/2/026", "1899-12-31", "3000-01-01"
        )
        for (text in texts) assertEquals(Meaning.None, DayText.meaning(text), text)
    }

    @Test
    fun theRestOfTheColumnSettlesTheOrder() {
        assertEquals(Meaning.Ambiguous, DayText.meaning("2/4/2026"))
        assertEquals(DayText.Order.MonthFirst, DayText.order(listOf("2/4/2026", "2/14/2026")))
        assertEquals(DayText.Order.DayFirst, DayText.order(listOf("2/4/2026", "14/2/2026")))
        assertNull(DayText.order(listOf("2/4/2026", "2026-12-31")))
        assertNull(DayText.order(listOf("14/2/2026", "2/14/2026")))
        assertEquals(LocalDate.of(2026, 2, 4), DayText.day("2/4/2026", DayText.Order.MonthFirst))
        assertEquals(LocalDate.of(2026, 4, 2), DayText.day("2/4/2026", DayText.Order.DayFirst))
    }
}

package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.adventures.PageText
import java.time.DateTimeException
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Dates as people and spreadsheets write them. 2/4/2026 is February 4 to some and April 2 to others, so it is
 * settled by the rest of the file's dates or asked about, never guessed.
 */
object DayText {
    @Serializable
    enum class Order {
        @SerialName("monthFirst") MonthFirst,
        @SerialName("dayFirst") DayFirst
    }

    fun meaning(text: String): Meaning<LocalDate> {
        val parts = Parts.of(text) ?: return Meaning.None
        val days = listOfNotNull(parts.day(Order.MonthFirst), parts.day(Order.DayFirst)).distinct()
        return when (days.size) {
            0 -> Meaning.None
            1 -> Meaning.Clear(days.single())
            else -> Meaning.Ambiguous
        }
    }

    /** The order that the clear dates of a column show; null when none shows it, or they disagree. */
    fun order(column: List<String>): Order? = column.mapNotNull { Parts.of(it)?.order }.toSet().singleOrNull()

    /** The day when a date without the year in front is written in this order. */
    fun day(text: String, order: Order): LocalDate? = Parts.of(text)?.day(order)

    /** The three numbers of a date, with the year known. A time behind it is left out. */
    private class Parts(private val numbers: List<Int>, private val isYearFirst: Boolean, private val mark: String) {
        /** The order the date itself shows: 14/2/2026 can only have the day first. */
        val order: Order?
            get() = if (isYearFirst) null else Order.entries.filter { day(it) != null }.singleOrNull()

        fun day(order: Order): LocalDate? {
            val (first, second, third) = numbers
            return when {
                isYearFirst -> date(first, second, third)
                order == Order.DayFirst -> date(third, second, first)
                // 31.12.2026: with points, the day always comes first.
                mark == "." -> null
                else -> date(third, first, second)
            }
        }

        companion object {
            private const val CENTURY = 2000
            private const val YEAR_LENGTH = 4
            private val years = 1900..2999
            private val pattern = Regex("([0-9]{1,4})([-/.])([0-9]{1,2})\\2([0-9]{1,4})(?:[T ,].*)?")

            fun of(text: String): Parts? {
                val (first, mark, second, third) =
                    pattern.matchEntire(text.withoutSpacesAround())?.destructured ?: return null
                val numbers = listOf(first, second, third).mapNotNull(PageText::integer)
                return when {
                    first.length == YEAR_LENGTH -> Parts(numbers, isYearFirst = true, mark)
                    first.length > 2 -> null
                    third.length == YEAR_LENGTH -> Parts(numbers, isYearFirst = false, mark)
                    third.length == 2 -> Parts(numbers.dropLast(1) + (CENTURY + numbers.last()), false, mark)
                    else -> null
                }
            }

            private fun date(year: Int, month: Int, day: Int): LocalDate? = try {
                if (year in years) LocalDate.of(year, month, day) else null
            } catch (noSuchDay: DateTimeException) {
                null
            }
        }
    }
}

package io.github.scooper4711.chroniclekeeper.recordfiles

import java.math.BigDecimal
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Numbers as people and spreadsheets write them: 13.7, 13,70, 1,234.50 and 1.234,50. What could mean two things is
 * never guessed: "1,234" is settled by the rest of the file's numbers or asked about.
 */
object NumberText {
    @Serializable
    enum class DecimalMark(val char: Char) {
        @SerialName(".") Point('.'),
        @SerialName(",") Comma(',');

        internal val other: DecimalMark
            get() = if (this == Point) Comma else Point
    }

    /** The most characters a number can have and still be one: the Apple app's own number holds no more exactly. */
    private const val LONGEST = 30
    private const val GROUP = 3

    /** Ambiguous is a mark with three digits behind it: either a decimal mark or one between thousands. */
    fun meaning(text: String): Meaning<BigDecimal> {
        val shape = Shape.of(text) ?: return Meaning.None
        if (shape.couldGroup) return Meaning.Ambiguous
        return value(text, shape.decimalMark ?: DecimalMark.Point)?.let { Meaning.Clear(it) } ?: Meaning.None
    }

    /** The decimal mark that the clear numbers of a column use; null when none shows it, or they disagree. */
    fun decimalMark(column: List<String>): DecimalMark? =
        column.mapNotNull { Shape.of(it)?.decimalMark }.toSet().singleOrNull()

    /** The number when `mark` is the decimal mark; null when the text is none then. */
    fun value(text: String, mark: DecimalMark): BigDecimal? {
        val shape = Shape.of(text) ?: return null
        val parts = shape.digits.split(mark.char)
        val groups = parts.first().split(mark.other.char)
        val fraction = parts.getOrElse(1) { "" }
        if (parts.size > 2 || !isGrouped(groups) || mark.other.char in fraction) return null
        val plain = groups.joinToString("") + "." + fraction
        if (plain.length > LONGEST) return null
        val number = BigDecimal("0" + plain + "0").stripTrailingZeros()
        return if (shape.isNegative) number.negate() else number
    }

    private fun isGrouped(groups: List<String>): Boolean =
        groups.size == 1 || groups.first().length in 1..GROUP && groups.drop(1).all { it.length == GROUP }

    /** The text taken apart: its sign, and its digits with their marks. */
    private class Shape(val isNegative: Boolean, val digits: String) {
        private val marks = digits.mapNotNull { char -> DecimalMark.entries.firstOrNull { it.char == char } }

        /** One mark that could stand between thousands as well as before a fraction. */
        val couldGroup: Boolean
            get() {
                if (marks.size != 1) return false
                val (whole, rest) = digits.split(marks.single().char)
                return whole.length in 1..GROUP && !whole.startsWith("0") && rest.length == GROUP
            }

        /** The mark the number shows by itself; null when it has none, or one that could mean two things. */
        val decimalMark: DecimalMark?
            get() {
                val last = marks.lastOrNull()
                return when {
                    last == null || couldGroup -> null
                    // The same mark twice stands between thousands.
                    marks.size > 1 && marks.toSet().size == 1 -> last.other
                    else -> last
                }
            }

        companion object {
            fun of(text: String): Shape? {
                // Spaces between thousands, also the narrow ones that French and Norwegian spreadsheets write.
                val plain = text.filterNot { it.isSpace() }
                val isNegative = plain.startsWith("-") || plain.startsWith("\u2212")
                val digits = if (isNegative) plain.drop(1) else plain
                val isNumber = digits.any { it in '0'..'9' } && digits.all { it in '0'..'9' || it == '.' || it == ',' }
                return if (isNumber) Shape(isNegative, digits) else null
            }
        }
    }
}

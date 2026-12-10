package io.github.scooper4711.chroniclekeeper.record.catalog

import java.text.Collator
import java.util.Locale

/**
 * The order of Foundation's `localizedStandardCompare`, which sorts titles the way Finder does: numbers by value
 * ("#6-04" before "#6-10"), letters without regard to case or accents. This is an approximation made of Java's
 * collator for the root locale, which no user setting changes: the letters of two names are compared as the
 * collator's first level, and a number as the number it spells.
 */
internal object StandardOrder : Comparator<String> {
    private val digits = Regex("\\p{Nd}+|\\P{Nd}+")
    private val collator: Collator = Collator.getInstance(Locale.ROOT).apply { strength = Collator.PRIMARY }

    override fun compare(first: String, second: String): Int {
        val left = digits.findAll(first).map { it.value }.toList()
        val right = digits.findAll(second).map { it.value }.toList()
        for (index in 0 until minOf(left.size, right.size)) {
            val order = compareParts(left[index], right[index])
            if (order != 0) return order
        }
        return left.size.compareTo(right.size)
    }

    private fun compareParts(first: String, second: String): Int {
        if (isNumber(first) && isNumber(second)) return compareNumbers(first, second)
        return collator.compare(first, second)
    }

    private fun isNumber(part: String): Boolean = Character.isDigit(part.codePointAt(0))

    /** By value without reading the number into an `Int`, which a long run of digits could overflow. */
    private fun compareNumbers(first: String, second: String): Int {
        val left = withoutLeadingZeros(first)
        val right = withoutLeadingZeros(second)
        if (left.length != right.length) return left.length.compareTo(right.length)
        return left.compareTo(right)
    }

    private fun withoutLeadingZeros(number: String): String = number.trimStart { Character.digit(it, 10) == 0 }
}

package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.util.Locale

/**
 * Reads the numbers written in a chronicle sheet's boxes. Each takes a clean number and nothing else: anything it
 * would have to guess at is null (R1.10).
 *
 * Swift's `\d` takes every script's digits, but `Double(_:)` and `Int(_:)` refuse them, so reading ASCII digits
 * only gives the same answers.
 */
internal object SheetNumber {
    private val xpPattern = Regex("[0-9]{1,2}([.,][0-9])?0?")
    private val thousandsPattern = Regex("[0-9]{1,3}([., ][0-9]{3})+")
    private val amountPattern = Regex("([0-9]+)(?:[.,]([0-9]{1,2}))?")
    private val notADigit = Regex("[^0-9]+")

    /** XP as written: "4", "+ 4", "4.0", "0,5" or "2 XP". */
    fun xp(text: String): Double? {
        val cleaned = PageText.trimmedOfSpaces(withoutSign(text.lowercase(Locale.ROOT)).replace("xp", ""))
        if (!xpPattern.matches(cleaned)) return null
        return PageText.decimal(cleaned.replace(",", "."))
    }

    /**
     * An amount of gold or credits in copper: "220", "+ 220", "11.2 gp", "1,234" or "176.00". Sheets are filled in
     * by GMs everywhere, so the decimal mark may be a point or a comma: a mark before exactly three digits
     * separates thousands, one before one or two digits is the decimal mark. "14 gp 4 sp" isn't one clean number.
     * An amount too large for a `Long` is null (the Swift would stop there).
     */
    fun funds(text: String, currency: Currency): Long? {
        val cleaned = withoutUnit(withoutSign(text.lowercase(Locale.ROOT)), currency)
        val unit = if (currency == Currency.Credits) Money.COPPER_PER_CREDIT else Money.COPPER_PER_GOLD
        if (thousandsPattern.matches(cleaned)) {
            return cleaned.filter { it in '0'..'9' }.toLongOrNull()?.let { times(it, unit) }
        }
        val match = amountPattern.matchEntire(cleaned) ?: return null
        val whole = match.groupValues[1].toLongOrNull() ?: return null
        val fraction = match.groupValues[2].padEnd(2, '0')
        val copperTimesHundred = times(whole, 100)?.plus(fraction.toLong())?.let { times(it, unit) } ?: return null
        return if (copperTimesHundred % 100 == 0L) copperTimesHundred / 100 else null
    }

    /** The runs of digits in a line, left to right: "2409341 (a bullet) 2702" is 2409341 and 2702. */
    fun digitRuns(text: String): List<String> = notADigit.split(text).filter { it.isNotEmpty() }

    /** An event code as paizo.com gives it, without the separators a GM or a program adds: "8,538,127". */
    fun eventCode(text: String): String? {
        val cleaned = text.filter { it !in " ,." }
        return if (cleaned.length >= 3 && cleaned.all { it in '0'..'9' }) cleaned else null
    }

    /** The sheet prints a "+" before the boxes a GM adds to, which recognition may read with the number. */
    private fun withoutSign(text: String): String {
        val trimmed = PageText.trimmedOfSpaces(text)
        return if (trimmed.startsWith("+")) PageText.trimmedOfSpaces(trimmed.drop(1)) else trimmed
    }

    private fun withoutUnit(text: String, currency: Currency): String {
        val units = if (currency == Currency.Credits) listOf("credits", "credit", "cr") else listOf("gp")
        val unit = units.firstOrNull { text.endsWith(it) } ?: ""
        return PageText.trimmedOfSpaces(text.dropLast(unit.length))
    }

    private fun times(value: Long, factor: Long): Long? = try {
        Math.multiplyExact(value, factor)
    } catch (overflow: ArithmeticException) {
        null
    }
}

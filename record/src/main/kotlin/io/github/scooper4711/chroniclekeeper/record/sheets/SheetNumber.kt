package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.adventures.PageText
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
     * separates thousands, one before one or two digits is the decimal mark. "14 gp 4 sp" isn't one clean number,
     * and nobody means more than `Money.LARGEST_AMOUNT`.
     */
    fun funds(text: String, currency: Currency): Long? {
        val cleaned = withoutUnit(withoutSign(text.lowercase(Locale.ROOT)), currency)
        if (thousandsPattern.matches(cleaned)) return copper(cleaned.filter { it in '0'..'9' }, "", currency)
        val (whole, fraction) = amountPattern.matchEntire(cleaned)?.destructured ?: return null
        return copper(whole, fraction, currency)
    }

    /** The runs of digits in a line, left to right: "123456 (a bullet) 2001" is 123456 and 2001. */
    fun digitRuns(text: String): List<String> = notADigit.split(text).filter { it.isNotEmpty() }

    /** An event code as paizo.com gives it, without the separators a GM or a program adds: "1,234,567". */
    fun eventCode(text: String): String? {
        val cleaned = text.filter { it !in " ,." }
        return if (cleaned.length >= 3 && cleaned.all { it in '0'..'9' }) cleaned else null
    }

    /** Compared with the largest amount before anything is worked out from it, as that could overflow. */
    private fun copper(whole: String, fraction: String, currency: Currency): Long? {
        val units = whole.toLongOrNull()?.takeIf { it <= Money.LARGEST_AMOUNT } ?: return null
        val copperTimesHundred =
            (units * 100 + fraction.padEnd(2, '0').toLong()) * Money.copperPerUnitOf(currency)
        return if (copperTimesHundred % 100 == 0L) Money.accepted(copperTimesHundred / 100, currency) else null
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
}

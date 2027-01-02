package io.github.scooper4711.chroniclekeeper.record.wealth

import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/** What a campaign pays in: Pathfinder in gold, silver and copper; Starfinder in credits. */
enum class Currency {
    Gold,
    Credits
}

/**
 * Amounts of money. Every amount in the app is a `Long` of copper pieces: 1 gp is 100, 1 sp is 10, and a credit
 * is worth 1 sp ("1 credit = 1 sp", Starfinder Society Guide), so it is 10.
 */
object Money {
    const val COPPER_PER_GOLD = 100L
    const val COPPER_PER_SILVER = 10L
    const val COPPER_PER_CREDIT = 10L

    /**
     * The most one amount may be, in gold pieces or credits. Sums and products of amounts aren't checked, so every
     * way into the app refuses more than this: typing, a chronicle sheet and a file. A thousand purchases of 999 each
     * at this price still add up. An amount that is already stored is never refused.
     */
    const val LARGEST_AMOUNT = 100_000_000L

    private const val MINUS_SIGN = "\u2212"

    /** Every character Unicode calls white space, line breaks included, as `\s` matches it in Swift's regexes. */
    private const val WHITESPACE = "[\\t\\n\\u000B\\f\\r \\u0085\\u00A0\\u1680" +
        "\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000]"
    private val digitCommaDigit = Regex("[0-9],[0-9]")
    private val decimalNumber = Regex("[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+")
    private val goldPart = Regex("^$WHITESPACE*([0-9]+(?:\\.[0-9]+)?)$WHITESPACE*(gp|sp|cp)$WHITESPACE*")
    private val copperPerUnit = mapOf("gp" to COPPER_PER_GOLD, "sp" to COPPER_PER_SILVER, "cp" to 1L)

    fun copperPerUnitOf(currency: Currency): Long =
        if (currency == Currency.Credits) COPPER_PER_CREDIT else COPPER_PER_GOLD

    /** The amount; null when it is more than one may be. */
    internal fun accepted(copper: Long, currency: Currency): Long? =
        copper.takeIf { it <= LARGEST_AMOUNT * copperPerUnitOf(currency) }

    /**
     * Always in gold pieces or credits, as the chronicles give them: "11.2 gp", "0.05 gp" or "112 credits".
     * The locale defaults to the device's format locale, read at each call, so a change of the setting shows.
     */
    fun format(copper: Long, currency: Currency, locale: Locale = deviceLocale()): String {
        val sign = if (copper < 0) MINUS_SIGN else ""
        val amount = BigDecimal.valueOf(copper).abs()
        return when (currency) {
            Currency.Gold -> sign + decimal(amount, COPPER_PER_GOLD, locale) + " gp"
            Currency.Credits -> sign + decimal(amount, COPPER_PER_CREDIT, locale) + " credits"
        }
    }

    /**
     * An amount as an edit field holds it: `format`'s text in Latin digits and without thousands separators, so that
     * `parse` reads it back in every locale. `format` writes Arabic-Indic digits for Arabic and Indian grouping
     * ("1,23,456") for India, which `parse` refuses; the Swift's field keeps `format`'s text. Not for a negative
     * amount, which nobody types.
     */
    fun editable(copper: Long, currency: Currency, locale: Locale = deviceLocale()): String {
        val latin = Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "latn").build()
        val number = NumberFormat.getNumberInstance(latin).apply { isGroupingUsed = false }
        val amount = number.format(BigDecimal.valueOf(copper).divide(BigDecimal.valueOf(copperPerUnitOf(currency))))
        return if (currency == Currency.Gold) "$amount gp" else "$amount credits"
    }

    /**
     * Reads what the user typed: "11.2" (gold pieces) or "11 gp 2 sp" in gold, a number of credits otherwise.
     * Numbers follow the locale: its decimal mark ("11,5" in Norwegian is 11.5) and its thousands separator,
     * which counts only before exactly three digits. A comma between digits that is neither is refused rather
     * than guessed at. Null for anything else, including a negative amount, credits in gold and one above
     * `LARGEST_AMOUNT`.
     */
    fun parse(text: String, currency: Currency, locale: Locale = deviceLocale()): Long? {
        val numbers = plainNumbers(text.lowercase(Locale.ROOT), locale)
        if (digitCommaDigit.containsMatchIn(numbers)) return null
        val cleaned = trimSpaces(numbers.replace(",", ""))
        if (cleaned.isEmpty()) return null
        val amount = when (currency) {
            Currency.Gold -> parseGold(cleaned)
            Currency.Credits -> copper(withoutCreditWords(cleaned), COPPER_PER_CREDIT)
        }
        return amount?.let { accepted(it, currency) }
    }

    /** Credits may be typed with their name ("150 cr"); in gold that name makes the text no amount at all. */
    private fun withoutCreditWords(text: String): String =
        trimSpaces(text.replace("credits", "").replace("credit", "").replace("cr", ""))

    /** Like Apple's `Locale.autoupdatingCurrent`: the locale numbers are shown in, as it is now. */
    private fun deviceLocale(): Locale = Locale.getDefault(Locale.Category.FORMAT)

    /**
     * The text with thousands separators dropped and the locale's decimal mark made a point, both only between
     * digits, so the comma between "11 gp, 2 sp" stays a separator. The separators are tried in a fixed order, the
     * locale's own first: with two kinds in one number ("1,000 000") the order decides what is left.
     */
    private fun plainNumbers(text: String, locale: Locale): String {
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val decimal = symbols.decimalSeparator.toString()
        val grouping = linkedSetOf(symbols.groupingSeparator.toString(), ",", " ", "\u00A0", "\u202F") - decimal
        val withoutGrouping = grouping.fold(text) { result, separator -> withoutGrouping(separator, result) }
        return withPointFor(decimal, withoutGrouping)
    }

    /** Drops `separator` where a digit comes before it and exactly three digits after it. */
    private fun withoutGrouping(separator: String, text: String): String =
        Regex("(?<=[0-9])" + Regex.escape(separator) + "(?=[0-9]{3}(?![0-9]))").replace(text, "")

    /** Makes `decimal` a point where it stands between two digits. */
    private fun withPointFor(decimal: String, text: String): String =
        Regex("(?<=[0-9])" + Regex.escape(decimal) + "(?=[0-9])").replace(text, ".")

    private fun decimal(amount: BigDecimal, unit: Long, locale: Locale): String =
        NumberFormat.getNumberInstance(locale).format(amount.divide(BigDecimal.valueOf(unit)))

    private fun parseGold(text: String): Long? {
        if (text.none { it.isLetter() }) return copper(text, COPPER_PER_GOLD)
        var total = 0L
        var rest = text
        while (true) {
            val match = goldPart.find(rest) ?: break
            val value = copper(match.groupValues[1], copperPerUnit.getValue(match.groupValues[2])) ?: return null
            total = sumOrNull(total, value) ?: return null
            rest = rest.substring(match.range.last + 1)
        }
        return if (rest.isEmpty()) total else null
    }

    /**
     * A non-negative decimal number of `unit`s in copper; null when it isn't one, has a fraction of a copper, or
     * is too large for a `Long`. The number is read exactly, whatever its number of digits.
     */
    private fun copper(text: String, unit: Long): Long? {
        if (!decimalNumber.matches(text)) return null
        return try {
            BigDecimal(text).multiply(BigDecimal.valueOf(unit)).longValueExact()
        } catch (tooLargeOrFractional: ArithmeticException) {
            null
        }
    }

    private fun sumOrNull(first: Long, second: Long): Long? = try {
        Math.addExact(first, second)
    } catch (overflow: ArithmeticException) {
        null
    }

    /** Trims what Apple's `CharacterSet.whitespaces` holds: spaces of every kind and tabs, but not line breaks. */
    private fun trimSpaces(text: String): String =
        text.trim { it == '\t' || it.category == CharCategory.SPACE_SEPARATOR }
}

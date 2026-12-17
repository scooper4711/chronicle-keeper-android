package io.github.scooper4711.chroniclekeeper.record.parsing

/**
 * Reading what a page says as text and numbers, the way the Apple app's Swift does and not the way Kotlin's own
 * conversions do.
 */
object PageText {
    /**
     * One white space character as Swift's regular expressions count it: any Unicode space, which includes the
     * non-breaking space a page's `&nbsp;` gives. Java's `\s` knows only ASCII.
     */
    const val SPACE = "[\\s\\p{Z}\\u0085]"

    /**
     * What Swift's `\w` takes, to put between the brackets of a character class: letters, marks, numbers and the
     * underscore and its kin (the connector punctuation).
     */
    const val WORD = "\\p{L}\\p{M}\\p{N}\\p{Pc}"

    private val integerPattern = Regex("[+-]?[0-9]+")
    private val decimalPattern = Regex("[+-]?(?:[0-9]+\\.?[0-9]*|\\.[0-9]+)")

    /**
     * A whole number, written with ASCII digits and an optional sign, or null. Kotlin's `toIntOrNull` also reads
     * other scripts' digits, which Swift's `Int(_:)` does not.
     */
    fun integer(text: String): Int? = if (integerPattern.matches(text)) text.toIntOrNull() else null

    /**
     * A whole number as paizo.com's pages write it, with commas between the thousands ("1,234", Apple #171), or
     * null. As the Swift's `PageNumber.value`, it takes the commas out and reads the rest as `integer` does.
     */
    fun pageNumber(text: String): Int? = integer(text.replace(",", ""))

    /**
     * A decimal number: ASCII digits, an optional sign and an optional decimal point, or null. Kotlin's `toDouble`
     * also reads "NaN", "Infinity", "1f" and "1e3", which a page must never give us as a number: the saved format
     * can't hold NaN.
     */
    fun decimal(text: String): Double? = if (decimalPattern.matches(text)) text.toDoubleOrNull() else null

    /** Takes the spaces and tabs off both ends, as Foundation's `.whitespaces` set does (no line breaks). */
    fun trimmedOfSpaces(text: String): String =
        text.trim { it == '\t' || Character.getType(it) == Character.SPACE_SEPARATOR.toInt() }
}

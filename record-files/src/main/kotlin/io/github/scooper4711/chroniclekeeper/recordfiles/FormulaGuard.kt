package io.github.scooper4711.chroniclekeeper.recordfiles

/**
 * Keeps a spreadsheet from running a text as a formula. Such a text gets an apostrophe in front when `CSVText` writes
 * it, which comes off again on reading.
 */
object FormulaGuard {
    private const val STARTS = "=+-@\t\r"

    fun guarded(text: String): String = if (isRisky(text)) "'$text" else text

    fun unguarded(cell: String): String = if (cell.startsWith("'") && isRisky(cell)) cell.drop(1) else cell

    /** Apostrophes before the sign count as part of it, so a text that had one of its own gets it back. */
    private fun isRisky(text: String): Boolean = text.firstOrNull { it != '\'' }?.let { it in STARTS } ?: false
}

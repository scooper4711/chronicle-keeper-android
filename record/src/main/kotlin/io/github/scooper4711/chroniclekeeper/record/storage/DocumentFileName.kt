package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText

/**
 * A name that is safe as a file or folder name on Android. Shared by `BoonLibrary` and `ChronicleLibrary`, the two
 * PDF libraries. It gives exactly the names the Apple app's `DocumentFileName` gives, so that a folder laid out by
 * one is found by the other.
 */
object DocumentFileName {
    private const val LONGEST = 120
    private val space = Regex(PageText.SPACE)

    /**
     * The name with "/" and ":" replaced by "-" and the whitespace and dots at both ends removed; "File" when
     * nothing is left, and at most 120 characters (Swift counts characters, this counts code points).
     */
    fun of(name: String): String {
        val cleaned = trimmed(name.replace("/", "-").replace(":", "-"))
        if (cleaned.isEmpty()) return "File"
        val points = cleaned.codePointCount(0, cleaned.length)
        return if (points <= LONGEST) cleaned else cleaned.substring(0, cleaned.offsetByCodePoints(0, LONGEST))
    }

    /** Swift's `trimmingCharacters(in: .whitespacesAndNewlines + ".")`. */
    private fun trimmed(text: String): String {
        return text.trim { char -> char == '.' || space.matches(char.toString()) }
    }
}

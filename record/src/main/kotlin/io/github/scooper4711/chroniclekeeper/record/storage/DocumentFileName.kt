package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.parsing.PageText

/**
 * A name that is safe as a file or folder name on Android. Shared by `BoonLibrary` and `ChronicleLibrary`, the two
 * PDF libraries. It gives exactly the names the Apple app's `DocumentFileName` gives, so that a folder laid out by
 * one is found by the other.
 */
object DocumentFileName {
    internal const val LONGEST = 120
    private val space = Regex(PageText.SPACE)

    /** No file name can hold this character: a path with one in it is refused with an unchecked exception. */
    private const val NUL = "\u0000"

    /**
     * The name with "/" and ":" replaced by "-" and the whitespace and dots at both ends removed; "File" when
     * nothing is left, and at most 120 characters (Swift counts characters, this counts code points). A NUL
     * character becomes "-" too, which the Swift doesn't do: the names come from a web page, and on Android a path
     * with a NUL in it stops the app instead of failing as a file error.
     */
    fun of(name: String): String {
        val cleaned = trimmed(name.replace("/", "-").replace(":", "-").replace(NUL, "-"))
        if (cleaned.isEmpty()) return "File"
        val points = cleaned.codePointCount(0, cleaned.length)
        return if (points <= LONGEST) cleaned else cleaned.substring(0, cleaned.offsetByCodePoints(0, LONGEST))
    }

    /**
     * Whether a name is one this object gives: a plain file name, which names no folder. A name read back from a
     * saved file is asked this before it is used as a path, since a file brought in from elsewhere can say anything.
     */
    fun isSafe(name: String): Boolean = name.isNotEmpty() && of(name) == name

    /** Swift's `trimmingCharacters(in: .whitespacesAndNewlines + ".")`. */
    private fun trimmed(text: String): String {
        return text.trim { char -> char == '.' || space.matches(char.toString()) }
    }
}

package io.github.scooper4711.chroniclekeeper.adventures

import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE

/** Reads the levels an adventure is for from Paizo's description of it. */
object AdventureLevels {
    /**
     * The level range from a description such as "designed for 1st- through 4th-level characters", "designed for
     * levels 1–4 (subtiers 1–2 and 3–4)", "for 5th-6th level characters" or "designed for 5th to 9th level
     * characters (Tiers: 5–6 and 8–9)": Paizo has worded it many ways over the years.
     */
    fun inText(description: String): LevelRange? {
        val text = description.replace("\u2013", "-")
        for (pattern in listOf(ordinalRangePattern, levelsPattern)) {
            val match = pattern.find(text) ?: continue
            return LevelRange(number(match, 1), number(match, 2))
        }
        for (pattern in listOf(ordinalLevelPattern, singleLevelPattern)) {
            val match = pattern.find(text) ?: continue
            val level = number(match, 1)
            return LevelRange(level, level)
        }
        return null
    }

    /** What a capture group read as digits is worth, or 1 where it is too long for a number. */
    private fun number(match: MatchResult, group: Int): Int = PageText.integer(match.groupValues[group]) ?: 1

    /** "1st- through 4th-level", "5th to 9th level", "5th-6th level". */
    private val ordinalRangePattern =
        Regex("(\\d+)(?:st|nd|rd|th)-?(?: through | to )?(\\d+)(?:st|nd|rd|th)[- ]level")

    /** "levels 1-4", "Levels 7-11", "level 1-2". */
    private val levelsPattern = Regex("[Ll]evels? (\\d+)$SPACE*-$SPACE*(\\d+)")

    /** "for 3rd-level characters", "for 12th level characters". */
    private val ordinalLevelPattern = Regex("for (\\d+)(?:st|nd|rd|th)[- ]level")

    /** "designed for level 1". */
    private val singleLevelPattern = Regex("for level (\\d+)")
}

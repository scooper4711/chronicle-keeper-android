package io.github.scooper4711.chroniclekeeper.adventures

import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE
import java.util.Locale

/**
 * The number an adventure goes by, which the Sessions tab, a chronicle sheet, a catalog and the user all write
 * differently.
 */
object AdventureCode {
    /**
     * The code in any text that names an adventure, such as the title line of its chronicle sheet: "Pathfinder
     * Society Scenario #1–00:", "Scenario # 2-13", "Quest #22", "Bounty #19:" or "Pathfinder Society 8-01: Intro
     * to the Year…", which has no "#". The same adventure gets the same code from its session and from its sheet.
     */
    fun inText(text: String): String? {
        val plain = text.replace(dashes, "-").replace(hashAndSpaces, "#")
        seasonPattern.find(plain)?.let { return "${it.groupValues[1]}-${it.groupValues[2]}" }
        questPattern.find(plain)?.let { return "Quest ${it.groupValues[1]}" }
        bountyPattern.find(plain)?.let { return "Bounty ${it.groupValues[1]}" }
        unmarkedSeasonPattern.find(plain)?.let { return "${it.groupValues[1]}-${it.groupValues[2]}" }
        return null
    }

    /**
     * The code in what the user typed as a scenario number: "6-04", "#6-4", "quest 14" or "Bounty #19", and
     * anything `inText` reads. A scenario's number gets its two digits, as paizo.com writes it.
     */
    fun typed(text: String): String? {
        val plain = PageText.trimmedOfSpaces(text).replace(dashes, "-")
        typedSeasonPattern.matchEntire(plain)?.let { season ->
            val number = PageText.integer(season.groupValues[2])
            if (number != null) return "${season.groupValues[1]}-" + twoDigits(number)
        }
        typedSeriesPattern.matchEntire(plain)?.let { return "${capitalized(it.groupValues[1])} ${it.groupValues[2]}" }
        return inText(plain)
    }

    /**
     * A title that carries a code and nothing else, for an adventure known only by its number: "#6-04",
     * "Quest #14", "Bounty #19". `AdventureClassifier` reads it like paizo.com's own titles.
     */
    fun title(code: String): String {
        if (typedSeasonPattern.matches(code)) return "#$code"
        val match = typedSeriesPattern.matchEntire(code) ?: return code
        return "${capitalized(match.groupValues[1])} #${match.groupValues[2]}"
    }

    /**
     * The number that finds the adventure in a catalog ("6-04", "Bounty 14", "Quest (Series 2) #14"), or nothing for
     * an adventure without one. The event a session was played at is no part of it.
     */
    fun forSearch(title: String): String {
        val code = inText(title).orEmpty()
        if (code.isEmpty() || code.startsWith("Quest")) {
            return questPattern.find(AdventureTitle.withoutEvent(title))?.value.orEmpty()
        }
        return code
    }

    private fun twoDigits(number: Int): String = if (number < 10) "0$number" else "$number"

    /** Swift's `capitalized` for one word: the first letter upper case, the rest lower case. */
    private fun capitalized(word: String): String =
        word.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }

    private val dashes = Regex("[\u2013\u2014]")
    private val hashAndSpaces = Regex("#$SPACE+")
    val seasonPattern = Regex("#(\\d+)-(\\d+)")

    /** A season and number with no "#", as season 8's sheets print it: "Pathfinder Society 8-01:". */
    private val unmarkedSeasonPattern = Regex("Society (\\d+)-(\\d+):")

    /**
     * "Quest #3" or "Quest (Series 2) #14", and not a scenario with "Quest" in its name, such as "#3-09: The Quest
     * for Perfection—Part I - [Some Con] PFS #3-09: …", whose later "#3" would otherwise read as the quest's
     * number.
     */
    val questPattern = Regex("Quest(?: \\(Series \\d+\\))? #(\\d+)")
    val bountyPattern = Regex("Bounty #(\\d+)")

    /** "6-04" or "#6-4", alone. */
    private val typedSeasonPattern = Regex("#?$SPACE*(\\d+)$SPACE*-$SPACE*(\\d+)")

    /** "Quest 14" or "bounty #19", alone. */
    private val typedSeriesPattern = Regex("(quest|bounty)$SPACE*#?$SPACE*(\\d+)", RegexOption.IGNORE_CASE)
}

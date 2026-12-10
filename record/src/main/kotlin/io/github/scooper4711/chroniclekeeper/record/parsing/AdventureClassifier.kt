package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText.SPACE
import java.util.Locale

/**
 * Works out what kind of adventure a session was and which levels it is for, from its title and the product
 * description the session links to.
 *
 * Swift's overloads that differ only in their argument label have names of their own here: `kind(adventure)` and
 * `kindOfPublished(title)`, `code(adventure)`, `codeInText(text)` and `codeTyped(text)`, `titleForCode(code)`.
 */
object AdventureClassifier {
    /** A title that numbers a quest outranks the description, which calls some quests scenarios. */
    fun kind(adventure: AdventureReference): AdventureKind {
        if (questPattern.containsMatchIn(adventure.title)) return questKind(adventure.title)
        return kindFromSummary(adventure) ?: kindFromTitle(adventure.title)
    }

    /**
     * The kind of an adventure a catalog names, which has no description to go by: its number says what it is.
     * Only a numbered quest counts as one, so that "The Ranger's Request" and "Quest for the Frozen Flame" don't.
     */
    fun kindOfPublished(title: String): AdventureKind {
        if (questPattern.containsMatchIn(title)) return questKind(title)
        if (bountyPattern.containsMatchIn(title)) return AdventureKind.Bounty
        if (seasonPattern.containsMatchIn(title) || title.startsWith("Intro")) return AdventureKind.Scenario
        return if (longAdventurePattern.containsMatchIn(title)) AdventureKind.Adventure else AdventureKind.Other
    }

    /**
     * The level range from a description such as "designed for 1st- through 4th-level characters", "designed for
     * levels 1–4 (subtiers 1–2 and 3–4)", "for 5th-6th level characters" or "designed for 5th to 9th level
     * characters (Tiers: 5–6 and 8–9)": Paizo has worded it many ways over the years.
     */
    fun levelRange(adventure: AdventureReference): LevelRange? {
        val text = adventure.summary.replace("\u2013", "-")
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

    /** A short code that identifies an adventure across title spellings: "6-04", "Quest 14", "Bounty 19". */
    fun code(adventure: AdventureReference): String? = codeInText(adventure.title)

    /**
     * The code in any text that names an adventure, such as the title line of its chronicle sheet: "Pathfinder
     * Society Scenario #1–00:", "Scenario # 2-13", "Quest #22", "Bounty #19:" or "Pathfinder Society 8-01: Intro
     * to the Year…", which has no "#". The same adventure gets the same code from its session and from its sheet.
     */
    fun codeInText(text: String): String? {
        val plain = text.replace(dashes, "-").replace(hashAndSpaces, "#")
        seasonPattern.find(plain)?.let { return "${it.groupValues[1]}-${it.groupValues[2]}" }
        questPattern.find(plain)?.let { return "Quest ${it.groupValues[1]}" }
        bountyPattern.find(plain)?.let { return "Bounty ${it.groupValues[1]}" }
        unmarkedSeasonPattern.find(plain)?.let { return "${it.groupValues[1]}-${it.groupValues[2]}" }
        return null
    }

    /**
     * The code in what the user typed as a scenario number: "6-04", "#6-4", "quest 14" or "Bounty #19", and
     * anything `codeInText` reads. A scenario's number gets its two digits, as paizo.com writes it.
     */
    fun codeTyped(text: String): String? {
        val plain = PageText.trimmedOfSpaces(text).replace(dashes, "-")
        typedSeasonPattern.matchEntire(plain)?.let { season ->
            val number = PageText.integer(season.groupValues[2])
            if (number != null) return "${season.groupValues[1]}-" + twoDigits(number)
        }
        typedSeriesPattern.matchEntire(plain)?.let { return "${capitalized(it.groupValues[1])} ${it.groupValues[2]}" }
        return codeInText(plain)
    }

    /**
     * A title that carries a code and nothing else, for an adventure known only by its number: "#6-04",
     * "Quest #14", "Bounty #19". `code(adventure)` and `kind(adventure)` read it like paizo.com's own titles.
     */
    fun titleForCode(code: String): String {
        if (typedSeasonPattern.matches(code)) return "#$code"
        val match = typedSeriesPattern.matchEntire(code) ?: return code
        return "${capitalized(match.groupValues[1])} #${match.groupValues[2]}"
    }

    // MARK: - Kind

    private fun kindFromSummary(adventure: AdventureReference): AdventureKind? {
        val match = summaryKindPattern.find(adventure.summary) ?: return null
        return when (match.groupValues[1].lowercase(Locale.ROOT)) {
            "scenario", "special" -> AdventureKind.Scenario
            "quest" -> questKind(adventure.title)
            "bounty" -> AdventureKind.Bounty
            else -> AdventureKind.Adventure
        }
    }

    private fun kindFromTitle(title: String): AdventureKind {
        val lowered = title.lowercase(Locale.ROOT)
        return when {
            "bounty" in lowered -> AdventureKind.Bounty
            "quest" in lowered -> questKind(title)
            seasonPattern.containsMatchIn(title) || lowered.startsWith("intro") -> AdventureKind.Scenario
            "adventure path" in lowered -> AdventureKind.Adventure
            else -> AdventureKind.Other
        }
    }

    /** Series 2 quests are the "(Series 2)" ones, numbered 14 and up. */
    private fun questKind(title: String): AdventureKind {
        if ("Series 2" in title) return AdventureKind.QuestSeries2
        val number = questPattern.find(title)?.let { PageText.integer(it.groupValues[1]) } ?: 0
        return if (number >= 14) AdventureKind.QuestSeries2 else AdventureKind.QuestSeries1
    }

    private fun twoDigits(number: Int): String = if (number < 10) "0$number" else "$number"

    /** What a capture group read as digits is worth, or 1 where it is too long for a number. */
    private fun number(match: MatchResult, group: Int): Int = PageText.integer(match.groupValues[group]) ?: 1

    /** Swift's `capitalized` for one word: the first letter upper case, the rest lower case. */
    private fun capitalized(word: String): String =
        word.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }

    // MARK: - Patterns

    private val dashes = Regex("[\u2013\u2014]")
    private val hashAndSpaces = Regex("#$SPACE+")
    private val summaryKindPattern =
        Regex("^An? (?:Pathfinder|Starfinder)(?: Society)? (Scenario|Special|Quest|Bounty|Adventure)\\b")

    /** "1st- through 4th-level", "5th to 9th level", "5th-6th level". */
    private val ordinalRangePattern =
        Regex("(\\d+)(?:st|nd|rd|th)-?(?: through | to )?(\\d+)(?:st|nd|rd|th)[- ]level")

    /** "levels 1-4", "Levels 7-11", "level 1-2". */
    private val levelsPattern = Regex("[Ll]evels? (\\d+)$SPACE*-$SPACE*(\\d+)")

    /** "for 3rd-level characters", "for 12th level characters". */
    private val ordinalLevelPattern = Regex("for (\\d+)(?:st|nd|rd|th)[- ]level")

    /** "designed for level 1". */
    private val singleLevelPattern = Regex("for level (\\d+)")
    private val seasonPattern = Regex("#(\\d+)-(\\d+)")

    /** A season and number with no "#", as season 8's sheets print it: "Pathfinder Society 8-01:". */
    private val unmarkedSeasonPattern = Regex("Society (\\d+)-(\\d+):")

    /**
     * "Quest #3" or "Quest (Series 2) #14", and not a scenario with "Quest" in its name, such as "#3-09: The Quest
     * for Perfection—Part I - [Some Con] PFS #3-09: …", whose later "#3" would otherwise read as the quest's
     * number.
     */
    internal val questPattern = Regex("Quest(?: \\(Series \\d+\\))? #(\\d+)")
    private val bountyPattern = Regex("Bounty #(\\d+)")

    /** "6-04" or "#6-4", alone. */
    private val typedSeasonPattern = Regex("#?$SPACE*(\\d+)$SPACE*-$SPACE*(\\d+)")

    /** "Quest 14" or "bounty #19", alone. */
    private val typedSeriesPattern = Regex("(quest|bounty)$SPACE*#?$SPACE*(\\d+)", RegexOption.IGNORE_CASE)

    /** How Warhorn starts the name of a standalone adventure, an Adventure Path volume and a first edition module. */
    private val longAdventurePattern = Regex("^(?:Adventure|AP|Mod)\\b")
}

package io.github.scooper4711.chroniclekeeper.adventures

import java.util.Locale

/** Works out what kind of adventure one is, from its title and the words paizo.com's product page describes it with. */
object AdventureKindReader {
    /** A title that numbers a quest outranks the description, which calls some quests scenarios. */
    fun kind(title: String, summary: String): AdventureKind {
        if (AdventureCode.questPattern.containsMatchIn(title)) return questKind(title)
        return kindFromSummary(title, summary) ?: kindFromTitle(title)
    }

    /**
     * The kind of an adventure a catalog names, which has no description to go by: its number says what it is.
     * Only a numbered quest counts as one, so that "The Ranger's Request" and "Quest for the Frozen Flame" don't.
     */
    fun kindOfPublished(title: String): AdventureKind {
        if (AdventureCode.questPattern.containsMatchIn(title)) return questKind(title)
        if (AdventureCode.bountyPattern.containsMatchIn(title)) return AdventureKind.Bounty
        if (title.contains(AdventureCode.seasonPattern) || title.startsWith("Intro")) return AdventureKind.Scenario
        return if (longAdventurePattern.containsMatchIn(title)) AdventureKind.Adventure else AdventureKind.Other
    }

    private fun kindFromSummary(title: String, summary: String): AdventureKind? {
        val match = summaryKindPattern.find(summary) ?: return null
        return when (match.groupValues[1].lowercase(Locale.ROOT)) {
            "scenario", "special" -> AdventureKind.Scenario
            "quest" -> questKind(title)
            "bounty" -> AdventureKind.Bounty
            else -> AdventureKind.Adventure
        }
    }

    private fun kindFromTitle(title: String): AdventureKind {
        val lowered = title.lowercase(Locale.ROOT)
        return when {
            "bounty" in lowered -> AdventureKind.Bounty
            "quest" in lowered -> questKind(title)
            AdventureCode.seasonPattern.containsMatchIn(title) || lowered.startsWith("intro") -> AdventureKind.Scenario
            "adventure path" in lowered -> AdventureKind.Adventure
            else -> AdventureKind.Other
        }
    }

    /** Series 2 quests are the "(Series 2)" ones, numbered 14 and up. */
    private fun questKind(title: String): AdventureKind {
        if ("Series 2" in title) return AdventureKind.QuestSeries2
        val number = AdventureCode.questPattern.find(title)?.let { PageText.integer(it.groupValues[1]) } ?: 0
        return if (number >= 14) AdventureKind.QuestSeries2 else AdventureKind.QuestSeries1
    }

    private val summaryKindPattern =
        Regex("^An? (?:Pathfinder|Starfinder)(?: Society)? (Scenario|Special|Quest|Bounty|Adventure)\\b")

    /** How Warhorn starts the name of a standalone adventure, an Adventure Path volume and a first edition module. */
    private val longAdventurePattern = Regex("^(?:Adventure|AP|Mod)\\b")
}

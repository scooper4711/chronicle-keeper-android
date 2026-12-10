package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText.SPACE
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.rules.reputationLadder

/**
 * Reads what a free reward asks for from its name and description, as the Boons tab words them. The wordings are
 * the ones in the lists of 26 November 2026 (the test fixture `reward-conditions.txt`). Whatever else it meets is
 * `Unknown`: a missed reward is better than a false one.
 *
 * Swift's `\w` and `\d` read every script's letters and digits and Java's read ASCII only, so the patterns spell
 * them out ([WORD] and `\p{Nd}`); a number is read with `PageText.integer`, which takes ASCII digits only, as
 * Swift's `Int(_:)` does.
 */
internal object RewardRequirementParser {
    fun requirement(offer: RewardOffer): RewardRequirement {
        val text = RewardName.plain(offer.summary)
        reputation(text, offer.campaign)?.let { return it }
        sessionsPattern.find(text)?.let { match ->
            PageText.integer(match.groupValues[1])?.let { return RewardRequirement.Sessions(it) }
        }
        playedPattern.find(text)?.let { return played(it.groupValues[1], offer.name) }
        // Another condition, or a Game Reward that states none: only a Chronicle Boon is named after its adventure.
        if (otherConditionPattern.containsMatchIn(text) || offer.kind == RewardOffer.Kind.GameReward) {
            return RewardRequirement.Unknown
        }
        return RewardRequirement.Played(listOf(adventure(offer.name)), needsAll = false)
    }

    /**
     * "6-03", "Quest 2" or "Bounty 19" as `AdventureClassifier.code` writes them, or an empty string. The lists
     * write a scenario's number with and without its "#".
     */
    fun code(text: String): String {
        seasonPattern.find(text)?.let { return "${it.groupValues[1]}-${it.groupValues[2]}" }
        AdventureClassifier.questPattern.find(text)?.let { return "Quest ${it.groupValues[1]}" }
        bountyPattern.find(text)?.let { return "Bounty ${it.groupValues[1]}" }
        return ""
    }

    // MARK: Reputation

    /**
     * "Must be Liked by Envoy's Alliance", "Character must be Revered by any Faction", "Must have at least 5
     * Reputation with the Acquisitives", "Must have 15 or more Reputation with the Dataphiles".
     */
    private fun reputation(text: String, campaign: Campaign): RewardRequirement? {
        statusPattern.find(text)?.let { match ->
            val ladder = CampaignRules(campaign).reputationLadder
            val points = ladder.threshold(match.groupValues[1]) ?: return RewardRequirement.Unknown
            return RewardRequirement.Reputation(points, faction(match.groupValues[2]))
        }
        pointsPattern.find(text)?.let { match ->
            val points = PageText.integer(match.groupValues[1]) ?: return null
            return RewardRequirement.Reputation(points, faction(match.groupValues[2]))
        }
        return null
    }

    private fun faction(name: String): String = if (name.equals("any Faction", ignoreCase = true)) "" else name

    // MARK: Adventures played

    /** What follows "Must have played", up to "to download". */
    private fun played(clause: String, name: String): RewardRequirement {
        anyPartPattern.find(clause)?.let {
            // "at least one volume of Strength of Thousands": any session whose title names the series.
            return RewardRequirement.Played(listOf(RewardAdventure(titles = listOf(it.groupValues[1]))), false)
        }
        // "all three scenarios in the Fleeting Truth series with the same character" can't be checked.
        if (everyPartPattern.containsMatchIn(clause)) return RewardRequirement.Unknown
        // "Ruins of Gauntlight or part 1 of the Abomination Vaults Compilation": the volume can be checked, the
        // compilation can't, so only the volume counts.
        val checkable = clause.replace(compilationPattern, "")
        // Swift's `split` leaves out empty pieces.
        val either = checkable.split(" OR ").filter { it.isNotEmpty() }
        val each = checkable.split(" AND ").filter { it.isNotEmpty() }
        if (either.size != 1 && each.size != 1) return RewardRequirement.Unknown
        val parts = if (each.size > 1) each else either
        // "#4-03: Stalwart Shield ... Must have played Linnorm's Legacy": the name's own number says which one.
        val nameCode = if (parts.size == 1) code(RewardName.plain(name)) else ""
        val adventures = parts.map { part ->
            val own = code(part)
            RewardAdventure(own.ifEmpty { nameCode }, titles(part))
        }
        return RewardRequirement.Played(adventures, needsAll = each.size > 1)
    }

    /**
     * A Chronicle Boon that states no condition is named after its adventure: "PFS (2ed) Scenario #1-03:
     * Escaping the Grave", "Pathfinder Module: The Fall of Plaguestone Boon A".
     */
    private fun adventure(name: String): RewardAdventure {
        val title = RewardName.withoutLetter(name)
        return RewardAdventure(code(title), listOf(title))
    }

    /**
     * The spellings to try: a quoted title alone (`"The Blade's Legacy" from the Kingmaker Companion Guide`), or the
     * text with and without its parentheses ("The Choosing (Stolen Fate #1)").
     */
    private fun titles(part: String): List<String> {
        quotedPattern.find(part)?.let { return listOf(it.groupValues[1]) }
        val whole = PageText.trimmedOfSpaces(part)
        val bare = PageText.trimmedOfSpaces(whole.replace(parenthesisPattern, ""))
        return if (bare.isEmpty() || bare == whole) listOf(whole) else listOf(whole, bare)
    }

    // MARK: Patterns

    /** Swift's `\w`: letters, marks, numbers and the underscore and its kin. */
    private const val WORD = "\\p{L}\\p{M}\\p{N}\\p{Pc}"
    private const val DIGITS = "\\p{Nd}+"
    private const val END = "to (?:obtain|purchase|download)"

    private val statusPattern = Regex("[Mm]ust be ([$WORD]+) by (.+?) $END")
    private val pointsPattern = Regex(
        "[Mm]ust have (?:at least )?($DIGITS)(?: or more)? Reputation with (?:the )?(.+?) $END"
    )
    private val sessionsPattern = Regex("[Mm]ust have played ($DIGITS) sessions")
    private val playedPattern = Regex("[Mm]ust have (?:played|credit for) (.+?) $END")
    private val otherConditionPattern = Regex("[Mm]ust (?:have|be|complete)|May be downloaded")
    private val anyPartPattern = Regex(
        "^at least one (?:level|volume|part|scenario) (?:of|in) (?:the )?(.+?)(?: series| Adventure Path)?$"
    )
    private val everyPartPattern = Regex("^all(?![$WORD])")
    private val compilationPattern = Regex(" or [Pp]art $DIGITS of the .+$")
    private val quotedPattern = Regex("^$SPACE*\"([^\"]+)\"")
    private val parenthesisPattern = Regex("$SPACE*\\([^)]*\\)")

    /** A season and a two-digit scenario, "#6-03" or "1-10", that isn't the tail of a word ("Locus-1"). */
    private val seasonPattern = Regex("(?:^|[^$WORD-])#?(\\p{Nd}{1,2})-(\\p{Nd}{2})(?!\\p{Nd})")
    private val bountyPattern = Regex("Bounty #($DIGITS)")
}

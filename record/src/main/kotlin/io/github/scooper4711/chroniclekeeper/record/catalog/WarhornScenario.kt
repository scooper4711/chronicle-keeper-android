package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import java.util.Locale

/**
 * A scenario as Warhorn's catalog lists it. Warhorn serves every game and lets each event add entries of its own,
 * so only some scenarios are adventures Paizo published for Organized Play.
 */
internal data class WarhornScenario(
    val name: String,
    val minLevel: Int?,
    val maxLevel: Int?,
    val isCustom: Boolean,
    val coverArtUrl: String?,
    /** The code of the scenario's campaign, such as "PFS2", when Warhorn gives one. */
    val campaignCode: String?,
    /** The names of the scenario's tags. */
    val tags: List<String>
) {
    /**
     * The adventure, or null for an entry an event made for itself, another game's scenario, or a stand-in such as
     * "PFS2: Scenario Pending".
     */
    val adventure: PublishedAdventure?
        get() {
            val campaign = campaigns[campaignCode.orEmpty()]
            if (isCustom || isStandIn || campaign == null) return null
            return PublishedAdventure(
                campaign = campaign,
                title = title(name),
                levelRange = levelRange,
                isRepeatable = tags.any { it.lowercase(Locale.ROOT) == "repeatable" },
                coverArt = coverArtUrl?.takeIf { CoverHost.isAllowed(it) }
            )
        }

    private val isStandIn: Boolean
        get() = "Scenario Pending" in name || "Infinite Scenario" in name

    private val levelRange: LevelRange?
        get() {
            val lowest = minLevel ?: maxLevel
            if (lowest == null || lowest <= 0) return null
            return LevelRange(lowest, maxLevel ?: lowest)
        }

    companion object {
        /** The four Organized Play campaigns, by the codes Warhorn gives them. */
        val campaigns: Map<String, Campaign> = mapOf(
            "PFS1" to Campaign.Pathfinder1, "PFS2" to Campaign.Pathfinder2,
            "SFS1" to Campaign.Starfinder1, "SFS2" to Campaign.Starfinder2
        )

        /** "PFS2 ", "SFS1: ", "PF2 ", "SF1 " or "PFS " in front of a name. */
        private val campaignPattern = Regex("^[PS]FS?\\p{Nd}?:? ")
        private val seasonPattern = Regex("^(\\p{Nd}+-[\\p{L}\\p{M}\\p{Nd}_]+)")
        private val numberPattern = Regex("^(Bounty|Intro|Quest|One-Shot) (\\p{Nd}+)")

        /**
         * The title the way the Sessions tab mostly spells it: "PFS2 6-04: Sample Scenario" becomes "#6-04: Sample
         * Scenario", and "PF2 Bounty 10: Sample Roundup" becomes "Bounty #10: Sample Roundup".
         */
        fun title(name: String): String = name
            .replace(campaignPattern, "")
            .replace(seasonPattern) { "#${it.groupValues[1]}" }
            .replace(numberPattern) { "${it.groupValues[1]} #${it.groupValues[2]}" }
    }
}

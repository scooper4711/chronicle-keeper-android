package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.CoverHost
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.WarhornName
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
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
                title = WarhornName.paizoTitle(name),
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
        /** The four Organized Play campaigns, by the codes Warhorn gives them, which are their short names. */
        val campaigns: Map<String, Campaign> =
            listOf(Campaign.Pathfinder1, Campaign.Pathfinder2, Campaign.Starfinder1, Campaign.Starfinder2)
                .associateBy { it.shortName }
    }
}

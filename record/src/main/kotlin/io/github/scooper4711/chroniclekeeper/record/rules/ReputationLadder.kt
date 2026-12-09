package io.github.scooper4711.chroniclekeeper.record.rules

import io.github.scooper4711.chroniclekeeper.record.models.Campaign

/**
 * The statuses a faction's reputation passes through in one campaign, and the reputation each begins at, from the
 * Guide to Organized Play on lorespire.paizo.com.
 */
class ReputationLadder(steps: List<Step>) {
    /** Lowest first, whatever order they are given in. Empty for a campaign whose factions have no statuses. */
    val steps: List<Step> = steps.sortedBy { it.threshold }

    /** A status and the reputation it begins at. */
    data class Step(val name: String, val threshold: Int)

    val isEmpty: Boolean
        get() = steps.isEmpty()

    /** The status that much reputation has reached, or an empty string when the campaign has none. */
    fun status(reputation: Int): String = steps.lastOrNull { it.threshold <= reputation }?.name.orEmpty()

    /** The first status that much reputation hasn't reached, or null at the top of the ladder. */
    fun nextStep(after: Int): Step? = steps.firstOrNull { it.threshold > after }

    /** "12 more to Admired", or an empty string at the top of the ladder and when the campaign has none. */
    fun distanceToNextStatus(from: Int): String {
        val next = nextStep(from) ?: return ""
        return "${next.threshold - from} more to ${next.name}"
    }

    /**
     * The reputation a status begins at, as in "Must be Liked by Envoy's Alliance": 20. Null for a name the ladder
     * doesn't have.
     */
    fun threshold(status: String): Int? = steps.firstOrNull { it.name.equals(status, ignoreCase = true) }?.threshold

    companion object {
        /**
         * A campaign without statuses: first edition Pathfinder Society counts Fame and Prestige instead, and second
         * edition Starfinder Society has no factions.
         */
        val none: ReputationLadder = ReputationLadder(emptyList())

        /**
         * Pathfinder Society (second edition), "Factions and Reputation", table "Reputations": Ignored 0–19, Liked
         * 20–59, Admired 60–119, Revered 120+. "Reputation in PFS does not use negative values."
         */
        val pathfinder2: ReputationLadder = ReputationLadder(
            listOf(Step("Ignored", 0), Step("Liked", 20), Step("Admired", 60), Step("Revered", 120)),
        )

        /**
         * Starfinder Society (first edition), "Reputation Tiers", table "Reputation Tier Thresholds": tier 0 at 0+,
         * 1 at 5+, 2 at 15+, 3 at 25+, 4 at 45+.
         */
        val starfinder1: ReputationLadder = ReputationLadder(
            listOf(
                Step("Tier 0", 0), Step("Tier 1", 5), Step("Tier 2", 15), Step("Tier 3", 25), Step("Tier 4", 45),
            ),
        )
    }
}

/** The statuses a faction's reputation earns in this campaign. */
val CampaignRules.reputationLadder: ReputationLadder
    get() = when (campaign) {
        Campaign.Pathfinder2 -> ReputationLadder.pathfinder2
        Campaign.Starfinder1 -> ReputationLadder.starfinder1
        Campaign.Pathfinder1, Campaign.Starfinder2, is Campaign.Other -> ReputationLadder.none
    }

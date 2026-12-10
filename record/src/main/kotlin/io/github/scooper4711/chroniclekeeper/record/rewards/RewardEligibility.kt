package io.github.scooper4711.chroniclekeeper.record.rewards

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import java.util.Locale

/** A free reward a character may claim on paizo.com and hasn't yet (R3.9). */
data class ClaimableReward(
    /**
     * The reward, or an adventure's lettered boons ("Boon A", "Boon B"), of which the Chronicle Sheet says which
     * one was earned: claiming one rules out the others.
     */
    val offers: List<RewardOffer>,
    /** Why it is free now, in words. */
    val reason: String,
    /** The sessions that earned it; empty for a reward earned another way. */
    val sessionIDs: List<String>,
    /** The faction whose reputation earned it, as the Summary tab names it; empty for a reward earned another way. */
    val faction: String
) {
    val id: String
        get() = offers.firstOrNull()?.id.orEmpty()

    val isChoice: Boolean
        get() = offers.size > 1

    /** The reward's name, or the adventure's with its choices: "... Bandits of Immenwood: Boon A or Boon B". */
    val title: String
        get() {
            val first = offers.firstOrNull()
            if (!isChoice || first == null) return first?.name.orEmpty()
            val letters = offers.joinToString(" or ") { RewardName.letter(it.name) }
            return "${RewardName.withoutLetter(first.name)}: $letters"
        }
}

/**
 * Works out which of the free rewards a character may claim: the ones whose condition the account shows is met,
 * and that the character doesn't have.
 */
class RewardEligibility(catalog: RewardCatalog) {
    /** Rewards that are claimed together or not at all: one reward, or an adventure's lettered boons. */
    private class Group(val offers: List<RewardOffer>) {
        val requirement: RewardRequirement = RewardRequirementParser.requirement(offers[0])
        val campaign: Campaign = offers[0].campaign
        val names: Set<String> = offers.map { RewardName.key(it.name) }.toSet()
    }

    private val groups: List<Group>

    /** Reads every reward's condition once: a catalog is checked against each character in turn. */
    init {
        val grouped = mutableListOf<MutableList<RewardOffer>>()
        val places = mutableMapOf<String, Int>()
        for (offer in catalog.offers) {
            val key = "${offer.campaign.shortName}|${offer.kind.rawValue}|${RewardName.choiceKey(offer.name)}"
            val place = places[key]
            if (place != null) {
                grouped[place].add(offer)
            } else {
                places[key] = grouped.size
                grouped.add(mutableListOf(offer))
            }
        }
        groups = grouped.map { Group(it.toList()) }
    }

    /**
     * The rewards the character may claim, in the lists' order. `owned` are the character's boons as the Boons tab
     * lists them: having one of an adventure's lettered boons rules out the others.
     */
    fun claimable(record: CharacterRecord, owned: List<Boon>): List<ClaimableReward> {
        val ownedNames = owned.map { RewardName.key(it.name) }.toSet()
        val claimant = Claimant(record)
        return groups
            .filter { it.campaign == record.campaign && it.names.none { name -> name in ownedNames } }
            .mapNotNull { group ->
                claimant.earning(group.requirement)?.let { earning ->
                    ClaimableReward(group.offers, earning.reason, earning.sessionIDs, earning.faction)
                }
            }
    }
}

/** How a character met a requirement. */
internal data class Earning(
    val reason: String,
    val sessionIDs: List<String> = emptyList(),
    val faction: String = ""
)

/** A character as the requirements see it, with its adventures' codes and names worked out once. */
internal class Claimant(record: CharacterRecord) {
    private val played: List<PlayedAdventure>
    private val factions: List<NamedValue>

    init {
        // paizo.com hands a reward out only for a session it has (R1.14), and a repeat earns nothing until its
        // report is corrected (R2.12).
        played = record.sessions.filter { it.isReported && it.counts }.map(PlayedAdventure::of)
        factions = record.summary.factions
    }

    /** How the character met the requirement, or null when it didn't or the app can't tell. */
    fun earning(requirement: RewardRequirement): Earning? = when (requirement) {
        is RewardRequirement.Played -> playing(requirement.adventures, requirement.needsAll)
        is RewardRequirement.Reputation -> standing(requirement.points, requirement.faction)
        is RewardRequirement.Sessions -> sessions(requirement.count)
        RewardRequirement.Unknown -> null
    }

    private fun playing(adventures: List<RewardAdventure>, needsAll: Boolean): Earning? {
        val found = adventures.map { adventure -> played.filter(adventure::matches) }
        val isMet = if (needsAll) found.all { it.isNotEmpty() } else found.any { it.isNotEmpty() }
        val sessions = found.flatten()
        val first = sessions.firstOrNull()
        if (!isMet || first == null) return null
        val titles = if (needsAll) found.mapNotNull { it.firstOrNull()?.title } else listOf(first.title)
        return Earning("You played ${titles.joinToString(" and ")}", sessions.map { it.sessionID })
    }

    private fun standing(points: Int, faction: String): Earning? {
        val candidates = if (faction.isEmpty()) factions else factions.filter { isFaction(it.name, faction) }
        // The first of equals, as Swift's `max(by:)` keeps it.
        val best = candidates.maxByOrNull { it.value } ?: return null
        if (best.value < points) return null
        return Earning("You have ${best.value} reputation with ${best.name}; it takes $points", faction = best.name)
    }

    private fun sessions(count: Int): Earning? {
        if (count <= 0 || played.size < count) return null
        return Earning("You have played ${played.size} sessions; it takes $count")
    }

    companion object {
        /**
         * Whether the Summary tab's faction is the one a condition names. The lists shorten some names: "Second
         * Seekers (Ehu)" is the Summary's "Second Seekers (Ehu Hadif)".
         */
        fun isFaction(summaryName: String, required: String): Boolean {
            val wanted = fold(required)
            return wanted.isNotEmpty() && fold(summaryName).startsWith(wanted)
        }

        private fun fold(name: String): String {
            val folded = StringBuilder()
            name.lowercase(Locale.ROOT).codePoints().filter(::isLetterOrNumber).forEach { folded.appendCodePoint(it) }
            return if (folded.startsWith("the")) folded.substring(3) else folded.toString()
        }

        /** Swift's `isLetter` or `isNumber`. */
        private fun isLetterOrNumber(point: Int): Boolean {
            if (Character.isLetter(point)) return true
            val type = Character.getType(point)
            return type == Character.DECIMAL_DIGIT_NUMBER.toInt() || type == Character.LETTER_NUMBER.toInt() ||
                type == Character.OTHER_NUMBER.toInt()
        }
    }
}

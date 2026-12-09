package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import java.util.Locale

/**
 * Finds the character a session belongs to. Played sessions name the character number; sessions the player ran
 * name only the player, so those are matched by character name within the campaign.
 */
internal class CharacterMatcher(summaries: List<CharacterSummary>) {
    private val numbers: Set<String> = summaries.map { it.number }.toSet()
    private val byNameAndCampaign: Map<String, List<String>> =
        summaries.groupBy({ key(it.name, it.campaign) }, { it.number })

    fun characterNumber(session: PlayedSession): String? {
        val number = session.characterNumber
        if (number != null) return if (number in numbers) number else null
        val candidates = byNameAndCampaign[key(session.characterName, session.campaign)] ?: emptyList()
        return if (candidates.size == 1) candidates[0] else null
    }

    private fun key(name: String, campaign: Campaign): String = "${campaign.shortName}|${name.lowercase(Locale.ROOT)}"
}

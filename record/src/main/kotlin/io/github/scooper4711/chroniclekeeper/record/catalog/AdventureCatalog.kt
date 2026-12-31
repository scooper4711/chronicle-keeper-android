package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureTitleOrder.withoutCampaign
import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import java.util.Locale

/** The adventures the player's sessions name, to which a search adds the published ones. */
class AdventureCatalog private constructor(val entries: List<AdventureEntry>) {
    /** `covers` are the ones saved with the account, by entry ID. */
    constructor(sessions: List<PlayedSession>, covers: Map<String, String> = emptyMap()) :
        this(merged(published = emptyList(), own = sessions.map { it.entryWithCover(covers) }))

    constructor(roster: CharacterRoster, covers: Map<String, String> = emptyMap()) :
        this(roster.characters.flatMap { record -> record.sessions.map { it.session } }, covers)

    /** Entries whose title or code contains the text, in the given campaign or all of them. */
    fun search(text: String, campaign: Campaign? = null): List<AdventureEntry> {
        val needle = PageText.trimmedOfSpaces(text).lowercase(Locale.ROOT)
        return entries.filter { entry ->
            (campaign == null || entry.campaign == campaign) &&
                (needle.isEmpty() || entry.title.lowercase(Locale.ROOT).contains(needle) ||
                    entry.code.lowercase(Locale.ROOT).contains(needle))
        }
    }

    companion object {
        /**
         * One entry per adventure, in the list's order. A published adventure stands for the sessions that played
         * it, as its title is spelled the same for everyone.
         */
        fun merged(published: List<AdventureEntry>, own: List<AdventureEntry>): List<AdventureEntry> {
            val kept = mutableListOf<AdventureEntry>()
            for (entry in published + own) {
                if (kept.none { entry.isSameAdventure(it) }) kept.add(entry)
            }
            return kept.sortedWith(::compareEntries)
        }

        private fun PlayedSession.entryWithCover(covers: Map<String, String>): AdventureEntry {
            val entry = adventureEntry
            return entry.withCoverArt(covers[entry.id])
        }

        /**
         * By campaign, in the sidebar's order, then by the title shown without a campaign's code, numbers in order
         * ("#6-04" before "#6-10").
         */
        private fun compareEntries(first: AdventureEntry, second: AdventureEntry): Int {
            if (first.campaign.sortOrder != second.campaign.sortOrder) {
                return first.campaign.sortOrder.compareTo(second.campaign.sortOrder)
            }
            return StandardOrder.compare(withoutCampaign(first.shownTitle), withoutCampaign(second.shownTitle))
        }
    }
}

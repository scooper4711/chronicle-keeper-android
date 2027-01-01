package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.AdventureKindReader
import io.github.scooper4711.chroniclekeeper.adventures.AdventureTitle
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureLevels

/**
 * An adventure a character might play. Made from a session's adventure (`AdventureEntry(reference, campaign)`) or
 * from a catalog's (`AdventureEntry.published`), which are the Swift's two initializers.
 */
@ConsistentCopyVisibility
data class AdventureEntry internal constructor(
    val campaign: Campaign,
    /** Paizo's product ID as a session links to it, or empty for an adventure known only from a catalog. */
    val productID: String,
    /** "6-04", "Quest 15", "Bounty 19", or empty when the title has no number. */
    val code: String,
    val title: String,
    val kind: AdventureKind,
    val levelRange: LevelRange?,
    val isRepeatable: Boolean,
    /** Where the cover is, for an adventure a catalog knows or whose cover was looked up; an address as text. */
    val coverArt: String?,
    /** The title's `AdventureTitle.nameKey`, worked out once: comparing entries is most of what a search does. */
    internal val nameKey: String
) {
    /** The title as the app shows it, by which a list is in order; worked out once, as sorting asks for it often. */
    val shownTitle: String = AdventureTitle.shown(title)

    /** The adventure's campaign with its code, or with its name when it has none. */
    val id: String
        get() = "${campaign.shortName}|${code.ifEmpty { nameKey }}"

    /** This entry with the cover found for it; the Swift sets the property. */
    fun withCoverArt(cover: String?): AdventureEntry = copy(coverArt = cover)

    /** Whether a session was this adventure. */
    fun matches(session: PlayedSession): Boolean = isSameAdventure(session.adventureEntry)

    /**
     * The same code in the same campaign, or the same name when either has no code: a catalog numbers some
     * adventures that the Sessions tab only names, such as "Intro: Year of Sample Wonder". A product alone doesn't
     * decide, as one can hold several adventures, each with its Chronicle: a starter box's Upper and Lower Dungeon.
     */
    fun isSameAdventure(other: AdventureEntry): Boolean {
        if (campaign != other.campaign) return false
        if (code.isNotEmpty() && other.code.isNotEmpty()) return code == other.code
        return AdventureTitle.isSameKey(nameKey, other.nameKey)
    }

    companion object {
        /** An adventure as a session names it. */
        operator fun invoke(reference: AdventureReference, campaign: Campaign): AdventureEntry {
            val kind = AdventureClassifier.kind(reference)
            return AdventureEntry(
                campaign = campaign,
                productID = reference.productID,
                code = AdventureClassifier.code(reference).orEmpty(),
                title = reference.title,
                kind = kind,
                levelRange = AdventureLevels.range(reference, campaign),
                isRepeatable = kind.isRepeatable,
                coverArt = null,
                nameKey = AdventureTitle.nameKey(reference.title)
            )
        }

        /** An adventure as a catalog names it. */
        fun published(adventure: PublishedAdventure): AdventureEntry {
            val reference = AdventureReference(productID = "", title = adventure.title, summary = "")
            val kind = AdventureKindReader.kindOfPublished(adventure.title)
            return AdventureEntry(
                campaign = adventure.campaign,
                productID = "",
                code = AdventureClassifier.code(reference).orEmpty(),
                title = adventure.title,
                kind = kind,
                levelRange = adventure.levelRange,
                isRepeatable = adventure.isRepeatable || kind.isRepeatable,
                coverArt = adventure.coverArt,
                nameKey = AdventureTitle.nameKey(adventure.title)
            )
        }
    }
}

/** The adventure the session played, as "Who can play…?" lists it. */
val PlayedSession.adventureEntry: AdventureEntry
    get() = AdventureEntry(adventure, campaign)

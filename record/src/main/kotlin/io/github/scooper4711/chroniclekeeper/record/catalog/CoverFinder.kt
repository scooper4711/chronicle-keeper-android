package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.adventures.AdventureTitle
import io.github.scooper4711.chroniclekeeper.adventures.CoverTable
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive

/**
 * Finds the cover of an adventure a session played: in the table the app ships with for an adventure that has no
 * number, and in the catalog "Who can play…?" searches for one that has.
 *
 * The Swift's table defaults to the one in its bundle; here it defaults to an empty one, and the app passes its own.
 */
class CoverFinder(
    private val search: AdventureSearching,
    private val table: CoverTable = CoverTable.empty
) {
    /**
     * The cover, or null when neither the table nor the catalog lists the adventure with one. Only a numbered
     * adventure is asked for, by its number.
     */
    suspend fun cover(adventure: AdventureEntry): String? {
        val number = searchText(adventure)
        if (number.isEmpty()) return table.cover(adventure.title, adventure.campaign.shortName)
        val found = search.adventures(matching = number, campaigns = listOf(adventure.campaign))
        return found.adventures.firstOrNull { adventure.isSameAdventure(it) }?.coverArt
    }

    /**
     * The published adventure with this number, as the catalog names it, with its levels and cover; null when the
     * catalog doesn't list it. For a chronicle sheet whose session paizo.com doesn't list yet (R1.14).
     */
    suspend fun adventure(code: String, campaign: Campaign): AdventureEntry? {
        val title = AdventureCode.title(code)
        val wanted = AdventureEntry(AdventureReference(productID = "", title = title, summary = ""), campaign)
        val number = searchText(wanted)
        if (number.isEmpty()) return null
        return search.adventures(matching = number, campaigns = listOf(campaign)).adventures
            .firstOrNull { wanted.isSameAdventure(it) }
    }

    /**
     * The covers of these adventures by ID, looked up one after another until the task is canceled or the catalog
     * can't be reached. A cover is decoration: the ones not found wait for another time, and nobody is told.
     * Swift catches every error here, and so does this, but for the cancellation of the pass itself.
     */
    suspend fun covers(adventures: List<AdventureEntry>): Map<String, String> {
        val found = mutableMapOf<String, String>()
        for (adventure in adventures) {
            if (!currentCoroutineContext().isActive) break
            try {
                cover(adventure)?.let { found[adventure.id] = it }
            } catch (_: Exception) {
                // Only the pass's own cancellation goes through: a search that timed out is a failure like another.
                currentCoroutineContext().ensureActive()
                // Any failure ends the pass with what it has, as the Swift's `catch` does: the pass runs in a job
                // of the store's, where a failure nobody caught would end every other job with it.
                break
            }
        }
        return found
    }

    companion object {
        private val seasonCodePattern = Regex("\\p{Nd}+-\\p{Nd}+")

        /**
         * The number that finds the adventure in the catalog ("6-04", "Bounty 14", "Quest (Series 2) #14"), or
         * nothing for an adventure without one. The event a session was played at is no part of it.
         */
        internal fun searchText(adventure: AdventureEntry): String {
            if (seasonCodePattern.matches(adventure.code) || adventure.code.startsWith("Bounty")) {
                return adventure.code
            }
            val quest = AdventureCode.questPattern.find(AdventureTitle.withoutEvent(adventure.title))
            return quest?.value.orEmpty()
        }
    }
}

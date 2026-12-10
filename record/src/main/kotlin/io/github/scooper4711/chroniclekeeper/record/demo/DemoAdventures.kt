package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearchResults
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearching
import io.github.scooper4711.chroniclekeeper.record.catalog.PublishedAdventure
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.parsing.PageText

/** The demo's stand-in for Warhorn's catalog: a few made-up published adventures, searched without the network. */
class DemoAdventureSearch : AdventureSearching {
    override suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults {
        val needle = PageText.trimmedOfSpaces(matching)
        // An empty text finds nothing, as Foundation's localized search finds nothing in an empty text.
        val matches = published.filter { adventure ->
            adventure.campaign in campaigns && needle.isNotEmpty() &&
                adventure.title.contains(needle, ignoreCase = true)
        }
        return AdventureSearchResults(adventures = matches.map { AdventureEntry.published(it) }, isComplete = true)
    }

    companion object {
        /** Some the demo's characters have played, under the titles their sessions use, and some nobody has. */
        val published: List<PublishedAdventure> = listOf(
            PublishedAdventure(Campaign.Pathfinder2, "#6-02: The Lantern Fair", LevelRange(1, 4)),
            PublishedAdventure(Campaign.Pathfinder2, "#6-09: Tides of the Glass Sea", LevelRange(3, 6)),
            PublishedAdventure(Campaign.Pathfinder2, "#6-14: The Clockmaker's Debt", LevelRange(1, 4)),
            PublishedAdventure(Campaign.Pathfinder2, "#6-17: Embers over Brightwater", LevelRange(5, 8)),
            PublishedAdventure(
                Campaign.Pathfinder2, "Bounty #22: The Ferryman's Wager", LevelRange(1, 1), isRepeatable = true
            ),
            PublishedAdventure(Campaign.Starfinder2, "#1-03: Static on the Drift", LevelRange(1, 4)),
            PublishedAdventure(Campaign.Starfinder2, "#1-09: A Signal from Nowhere", LevelRange(3, 6))
        )
    }
}

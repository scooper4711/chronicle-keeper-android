package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearchResults
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class DemoAdventureSearchTest {
    @Test
    fun theDemoSearchesItsOwnAdventuresOffline() = runTest {
        val search = DemoAdventureSearch()
        val clockmaker = search.adventures("clockmaker", listOf(Campaign.Pathfinder2, Campaign.Starfinder2))
        val starfinder = search.adventures("1-0", listOf(Campaign.Starfinder2))
        assertEquals(listOf("#6-14: The Clockmaker's Debt"), clockmaker.adventures.map { it.title })
        assertTrue(clockmaker.isComplete)
        assertEquals(listOf("1-03", "1-09"), starfinder.adventures.map { it.code })
        assertEquals(AdventureSearchResults.none, search.adventures(" ", listOf(Campaign.Pathfinder2)))
    }

    @Test
    fun theDemosCharactersHavePlayedSomeOfThemButNotAll() {
        val played = DemoAccount.snapshot().sessions
        val entries = DemoAdventureSearch.published.map { AdventureEntry.published(it) }
        assertTrue(entries.any { entry -> played.any(entry::matches) })
        assertTrue(entries.any { entry -> played.none(entry::matches) })
        assertTrue(entries.any { it.isRepeatable })
    }
}

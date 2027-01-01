package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import java.util.Collections

/** A catalog that answers every search with the same adventures, and records what it was asked. */
class StubSearch(
    adventures: List<PublishedAdventure> = emptyList(),
    private val failure: Throwable? = null,
    private val onAsk: () -> Unit = {}
) : AdventureSearching {
    private val adventures = adventures.map { AdventureEntry.published(it) }
    private val asked = Collections.synchronizedList(mutableListOf<String>())

    val questions: List<String>
        get() = synchronized(asked) { asked.toList() }

    override suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults {
        asked.add(matching)
        onAsk()
        failure?.let { throw it }
        return AdventureSearchResults(adventures, isComplete = true)
    }
}

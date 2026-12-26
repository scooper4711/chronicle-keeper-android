package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureRow
import io.github.scooper4711.chroniclekeeper.adventures.CoverTable
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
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

/** Made-up covers and tables, in the forms the Swift's `Covers` has. */
object Covers {
    const val CARNIVAL = "https://example.com/carnival.jpg"

    fun published(title: String, cover: String? = null): PublishedAdventure =
        PublishedAdventure(Campaign.Pathfinder2, title, coverArt = cover)

    val enough = url("enough")
    val upperLevel = url("upper-level")
    val burntOfferings = url("burnt-offerings")
    val skinsawMurders = url("skinsaw-murders")

    fun url(name: String): String = "https://cdn.paizo.com/image/$name.jpg"

    internal fun row(name: String, campaign: String = "PFS2", cover: String): AdventureRow =
        AdventureRow(campaign, name, cover = cover)

    private fun firstEdition(name: String, cover: String): AdventureRow = row(name, campaign = "PFS1", cover = cover)

    /** A few of the shipped table's kind of adventures, under the names Warhorn gives them. */
    internal val table: CoverTable
        get() = CoverTable(
            listOf(
                row("PFS2 7-01: Intro: Year of Sample\u2019s Spark\u2014Sample Enough", cover = enough),
                row(
                    "PF2 Adventure: Trouble Under Sample Town, Part 1: Upper Level (from PF2 Sample Starter Box)",
                    cover = upperLevel
                ),
                firstEdition("PF1 AP 001: Rise of the Sample Lords, Part 1: Sample Offerings", burntOfferings),
                firstEdition("PF1 AP 002: Rise of the Sample Lords, Part 2: The Sample Murders", skinsawMurders),
                // The same name under a campaign the app doesn't follow, which the table leaves out.
                row("Adventure: Trouble Under Sample Town", campaign = "OTHER1", cover = url("another-campaign"))
            )
        )

    fun played(title: String, campaign: Campaign = Campaign.Pathfinder2): AdventureEntry =
        AdventureEntry(AdventureReference(productID = "", title = title, summary = ""), campaign)

    /** The catalog has the factory session's adventure with a cover, and another without one. */
    val catalog: List<PublishedAdventure>
        get() = listOf(published("#6-05: Another"), published("#6-04: Sample Scenario 4", cover = CARNIVAL))
}

package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.adventures.CoverTable
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpStatusError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class CoverFinderTest {
    private val kingInThorns =
        "#2-00: The Sample King - [Sample Con 2024] PFS(2ed) #2-00: The Sample King"
    private val enoughAtSampleCon =
        "Intro: Sample Enough - [Sample Con Online 2025] PFS(2ed) Intro: Sample Enough"

    private fun entry(title: String, summary: String = "") = SessionFactory.session(title, summary).adventureEntry

    @Test
    fun asksOnlyForAnAdventuresNumber() {
        val cases = listOf(
            "#6-04: Sample Scenario 4" to "6-04",
            kingInThorns to "2-00",
            "Pathfinder Bounty #14: The Sample Truce" to "Bounty 14",
            "Pathfinder Quest (Series 2) #14: The Sample Challenge" to "Quest (Series 2) #14",
            "Quest #1: The Sample Secret" to "Quest #1",
            "Quest #1: The Sample Secret - [Con #7] PFS(2ed) Quest #1: The Sample Secret" to "Quest #1",
            "Intro: Year of Sample Influence" to "",
            "Intro #2: Sample Purpose" to "",
            "Starfinder Free RPG Day: Battle for Sample Port" to "",
            enoughAtSampleCon to "",
            "Quest for the Sample Flame - [Con #7] PFS(2ed) Quest for the Sample Flame" to "",
            "Pathfinder Society Scenario" to ""
        )
        for ((title, text) in cases) {
            assertEquals(text, AdventureCode.forSearch(entry(title).title), title)
        }
    }

    /** For a chronicle sheet added ahead of its report, which knows only its adventure's number (R1.14). */
    @Test
    fun findsThePublishedAdventureWithANumber() = runTest {
        val search = StubSearch(Covers.catalog)
        val finder = CoverFinder(search, Covers.table)
        val found = finder.adventure("6-04", Campaign.Pathfinder2)
        assertEquals("#6-04: Sample Scenario 4", found?.title)
        assertEquals(Covers.CARNIVAL, found?.coverArt)
        assertNull(finder.adventure("9-99", Campaign.Pathfinder2))
        assertNull(finder.adventure("Special", Campaign.Pathfinder2))
        assertEquals(listOf("6-04", "9-99"), search.questions)
    }

    @Test
    fun anAdventureWithoutANumberGetsItsCoverFromTheTableAndAsksNobody() = runTest {
        val search = StubSearch(Covers.catalog)
        val finder = CoverFinder(search, Covers.table)
        assertEquals(Covers.enough, finder.cover(entry(enoughAtSampleCon)))
        assertEquals(emptyList(), search.questions)
    }

    @Test
    fun aNumberedAdventureIsAskedForEvenWhenTheTableHasItsName() = runTest {
        val search = StubSearch(Covers.catalog)
        val table = CoverTable(listOf(Covers.row("PFS2 6-04: Sample Scenario 4", cover = Covers.enough)))
        val finder = CoverFinder(search, table)
        assertEquals(Covers.CARNIVAL, finder.cover(SessionFactory.session().adventureEntry))
        assertEquals(listOf("6-04"), search.questions)
    }

    @Test
    fun findsTheCoverOfTheSameAdventure() = runTest {
        val search = StubSearch(Covers.catalog)
        val cover = CoverFinder(search).cover(SessionFactory.session().adventureEntry)
        assertEquals(Covers.CARNIVAL, cover)
        assertEquals(listOf("6-04"), search.questions)
    }

    @Test
    fun findsNothingForAnAdventureTheCatalogLacksOrHasNoCoverFor() = runTest {
        val finder = CoverFinder(StubSearch(Covers.catalog))
        assertNull(finder.cover(SessionFactory.session(title = "#9-99: Unlisted").adventureEntry))
        assertNull(finder.cover(SessionFactory.session(title = "#6-05: Another").adventureEntry))
    }

    @Test
    fun asksNothingForATitleWithNoName() = runTest {
        val search = StubSearch(Covers.catalog)
        val nameless = entry("Pathfinder Society Scenario")
        assertNull(CoverFinder(search).cover(nameless))
        assertEquals(emptyList(), search.questions)
    }

    @Test
    fun aSessionsCatalogEntryCarriesItsSavedCover() {
        val session = SessionFactory.session()
        val catalog = AdventureCatalog(listOf(session), mapOf(session.adventureEntry.id to Covers.CARNIVAL))
        assertEquals(listOf<String?>(Covers.CARNIVAL), catalog.entries.map { it.coverArt })
        assertEquals(listOf<String?>(null), AdventureCatalog(listOf(session)).entries.map { it.coverArt })
    }

    // The tests below are this port's own: the Swift covers `covers(of:)` only through its store.

    @Test
    fun coversAreFoundOneAfterAnotherByEntryID() = runTest {
        val finder = CoverFinder(StubSearch(Covers.catalog))
        val numbered = SessionFactory.session().adventureEntry
        val unlisted = SessionFactory.session(title = "#9-99: Unlisted").adventureEntry
        val found = finder.covers(listOf(numbered, unlisted))
        assertEquals(mapOf(numbered.id to Covers.CARNIVAL), found)
    }

    @Test
    fun coversStopAtAFailureNobodyExpectedToo() = runTest {
        val adventures = listOf(SessionFactory.session().adventureEntry, entry("#6-05: Another"))
        val search = StubSearch(failure = IllegalStateException("a failure of another kind"))
        assertEquals(emptyMap(), CoverFinder(search).covers(adventures))
        assertEquals(1, search.questions.size)
    }

    @Test
    fun coversStopWhenTheCatalogCantBeReached() = runTest {
        val failures = listOf(
            ConnectionError(ConnectionError.Code.NotConnectedToInternet), ParsingError("Searching", "a reason"),
            HttpStatusError("Searching", 500)
        )
        val adventures = listOf(SessionFactory.session().adventureEntry, entry("#6-05: Another"))
        for (failure in failures) {
            val search = StubSearch(failure = failure)
            assertEquals(emptyMap(), CoverFinder(search).covers(adventures), failure.toString())
            assertEquals(1, search.questions.size, failure.toString())
        }
    }

    @Test
    fun coversStopWhenTheTaskIsCanceledAndKeepWhatWasFound() = runTest {
        lateinit var job: Job
        val search = StubSearch(Covers.catalog, onAsk = { job.cancel() })
        val adventures = listOf(
            SessionFactory.session().adventureEntry, entry("#6-05: Another"), entry("#6-06: Third")
        )
        var found: Map<String, String> = emptyMap()
        job = launch { found = CoverFinder(search).covers(adventures) }
        job.join()
        assertEquals(listOf("6-04"), search.questions)
        assertEquals(mapOf(adventures[0].id to Covers.CARNIVAL), found)
    }
}

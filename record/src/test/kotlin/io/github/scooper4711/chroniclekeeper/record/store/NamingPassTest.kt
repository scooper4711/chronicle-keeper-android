package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearchResults
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearching
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** The races of the lookup of unreported sheets' names, which the Swift's suites leave to `@MainActor`. */
class NamingPassTest : UnreportedStoreTesting() {
    private fun title(store: CharacterStore): String? = store.settings(hero).wealth.sheetReadings[key]?.title

    @Test
    fun signingOutDuringTheNamingPassKeepsNoNameAndLeavesTheNextPassFree() = storeTest { scope ->
        val account = AccountBox(listOf(SessionFactory.session()))
        val store = scope.store(account)
        val held = HeldSearch()
        // The cover pass waits for the same search, so the finder is given in a job of its own, as the Swift does.
        val waiting = scope.launch { store.useCoverFinder(CoverFinder(held)) }
        testScheduler.runCurrent()
        add(UnreportedFactory.reading(), store)
        testScheduler.runCurrent()
        store.signOut()
        held.release()
        waiting.join()
        testScheduler.advanceUntilIdle()
        assertNull(title(store))
        assertNull(store.namingPass)

        // The refresh after signing in again starts a pass, with the finder the store has (now answering).
        store.refresh()
        store.waitForNames()
        assertNotNull(title(store))
        assertNull(store.namingPass)
    }

    @Test
    fun aSheetDeletedDuringTheNamingPassGetsNoName() = storeTest { scope ->
        val store = scope.store(AccountBox(listOf(SessionFactory.session())))
        val held = HeldSearch()
        val waiting = scope.launch { store.useCoverFinder(CoverFinder(held)) }
        testScheduler.runCurrent()
        add(UnreportedFactory.reading(), store)
        testScheduler.runCurrent()
        assertNotNull(store.namingPass)
        store.deleteUnreportedSheet(sheet(store), hero)
        held.release()
        waiting.join()
        store.waitForNames()
        assertTrue(store.settings(hero).wealth.sheetReadings.isEmpty())
        assertNull(store.namingPass)
    }

    /** A timeout inside the search is a failure of the lookup, not a cancellation of the pass: the pass ends. */
    @Test
    fun aLookupThatTimesOutIsSkippedAndTheNextPassCanStart() = storeTest { scope ->
        val asked = mutableListOf<String>()
        val timingOut = object : AdventureSearching {
            override suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults {
                asked += matching
                return withTimeout(1) { awaitCancellation() }
            }
        }
        val store = scope.store(AccountBox(listOf(SessionFactory.session())))
        store.useCoverFinder(CoverFinder(timingOut))
        add(UnreportedFactory.reading(), store)
        store.waitForNames()
        // The cover pass asks for the listed session's adventure ("6-04") too.
        assertEquals(1, asked.count { it == "6-05" })
        assertNull(store.namingPass)
        assertNull(title(store))

        store.keep(UnreportedFactory.reading(code = "6-06"), sheet(store), hero)
        store.waitForNames()
        assertTrue("6-06" in asked, "$asked")
        assertNull(store.namingPass)
    }
}

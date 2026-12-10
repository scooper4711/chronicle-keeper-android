package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.Covers
import io.github.scooper4711.chroniclekeeper.record.catalog.StubSearch
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope

/**
 * Covers looked up after a refresh and saved with the account. The Swift suite's test of a saved account without
 * covers is `storage/StoredCoverTest`.
 */
class StoredCoverTest {
    private val session = SessionFactory.session()

    /** A snapshot with the factory's session and one of an adventure the catalog doesn't have. */
    private fun snapshot(): AccountSnapshot {
        val base = SnapshotFactory.snapshot()
        val unlisted = SessionFactory.session(title = "#9-99: Unlisted", sessionNumber = 2)
        return base.copy(sessions = base.sessions + unlisted)
    }

    private fun CoroutineScope.coverStore(
        repository: InMemoryCharacterRepository = InMemoryCharacterRepository()
    ): CharacterStore {
        val fresh = snapshot()
        return store(repository) { fresh }
    }

    @Test
    fun aRefreshLooksCoversUpAndSavesThemWithTheAccount() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val store = scope.coverStore(repository)
        val search = StubSearch(Covers.catalog)
        store.useCoverFinder(CoverFinder(search))
        assertTrue(search.questions.isEmpty())
        store.refresh()
        store.waitForCovers()
        assertEquals(Covers.CARNIVAL, store.cover(session))
        assertEquals(setOf("6-04", "9-99"), search.questions.toSet())
        assertEquals(store.covers.value, repository.loadSnapshot()?.covers)
        assertEquals(1, store.covers.value.size)
    }

    @Test
    fun aLaterRefreshKeepsTheCoversAndAsksOnlyForTheMissingOnes() = storeTest { scope ->
        val store = scope.coverStore()
        val search = StubSearch(Covers.catalog)
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        store.waitForCovers()
        store.refresh()
        store.waitForCovers()
        assertEquals(Covers.CARNIVAL, store.cover(session))
        assertEquals(listOf("6-04", "9-99", "9-99"), search.questions.sorted())
    }

    @Test
    fun coversAreLookedUpForTheAccountAlreadySaved() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveSnapshot(snapshot())
        val store = scope.coverStore(repository)
        store.load()
        assertNull(store.cover(session))
        store.useCoverFinder(CoverFinder(StubSearch(Covers.catalog)))
        assertEquals(Covers.CARNIVAL, store.cover(session))
        assertEquals(1, repository.loadSnapshot()?.covers?.size)
    }

    @Test
    fun anUnreachableCatalogLeavesTheAccountAsItIsWithoutAMessage() = storeTest { scope ->
        val store = scope.coverStore()
        val search = StubSearch(failure = IOException("offline"))
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        store.waitForCovers()
        assertTrue(store.covers.value.isEmpty())
        assertNull(store.errorMessage.value)
        assertEquals(1, store.roster.value.characters.size)
        assertEquals(1, search.questions.size)
    }

    @Test
    fun aRefreshDoesNotWaitForTheCovers() = storeTest { scope ->
        val store = scope.coverStore()
        val search = HeldSearch()
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        assertEquals(1, store.roster.value.characters.size)
        assertTrue(store.covers.value.isEmpty())
        search.release()
        store.waitForCovers()
        assertEquals(Covers.CARNIVAL, store.cover(session))
    }

    @Test
    fun signingOutStopsThePassAndKeepsNothing() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val store = scope.coverStore(repository)
        val search = HeldSearch()
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        testScheduler.runCurrent()
        val pass = assertNotNull(store.coverPass)
        store.signOut()
        search.release()
        pass.join()
        assertTrue(store.covers.value.isEmpty())
        assertNull(repository.loadSnapshot())
    }

    @Test
    fun coversFoundWhileTheAccountIsLoadedAgainAreKept() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val store = scope.coverStore(repository)
        val search = HeldSearch()
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        store.load()
        search.release()
        store.waitForCovers()
        assertEquals(Covers.CARNIVAL, store.cover(session))
        assertEquals(store.covers.value, repository.loadSnapshot()?.covers)
    }

    @Test
    fun aLongHistoryIsLookedUpAFewAtATime() = storeTest { scope ->
        val base = SnapshotFactory.snapshot()
        val sessions = (1..CharacterStore.COVERS_PER_PASS + 5).map {
            SessionFactory.session(title = "#9-$it: Unlisted", sessionNumber = it)
        }
        val long = base.copy(sessions = sessions)
        val store = scope.store { long }
        val search = StubSearch(Covers.catalog)
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        store.waitForCovers()
        assertEquals(CharacterStore.COVERS_PER_PASS, search.questions.size)
    }

    @Test
    fun withoutAFinderOrAfterSigningOutThereAreNoCovers() = storeTest { scope ->
        val plain = scope.coverStore()
        plain.refresh()
        plain.waitForCovers()
        assertTrue(plain.covers.value.isEmpty())
        val store = scope.coverStore()
        store.useCoverFinder(CoverFinder(StubSearch(Covers.catalog)))
        store.refresh()
        store.waitForCovers()
        store.signOut()
        assertTrue(store.covers.value.isEmpty())
        assertNull(store.cover(session))
    }
}

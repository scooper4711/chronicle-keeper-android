package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.networking.RefreshProgress
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.launch

/**
 * The races the store's guards are for, which the Swift's suites leave to `@MainActor`: a second refresh, a refresh
 * or card download that is canceled, and signing out while the card is trimmed.
 */
class StoreRaceTest {
    @Test
    fun aSecondRefreshWhileOneRunsReadsNothing() = storeTest { scope ->
        val gate = Gate()
        var reads = 0
        val store = scope.store {
            reads += 1
            gate.pass()
            SnapshotFactory.snapshot()
        }
        val first = scope.launch { store.refresh() }
        testScheduler.runCurrent()
        assertTrue(store.isRefreshing.value)
        store.refresh()
        assertEquals(1, reads)
        assertTrue(store.isRefreshing.value)
        gate.open()
        first.join()
        assertEquals(1, reads)
        assertFalse(store.isRefreshing.value)
        assertEquals(1, store.roster.value.characters.size)
    }

    @Test
    fun aCanceledRefreshShowsNoErrorMessage() = storeTest { scope ->
        val gate = Gate()
        val store = scope.store {
            gate.pass()
            SnapshotFactory.snapshot()
        }
        val refresh = scope.launch { store.refresh() }
        testScheduler.runCurrent()
        refresh.cancel()
        refresh.join()
        assertNull(store.errorMessage.value)
        assertFalse(store.isRefreshing.value)
        assertNull(store.lastRefresh.value)
    }

    @Test
    fun aCanceledCardDownloadShowsNoErrorMessage() = storeTest { scope ->
        val gate = Gate()
        val repository = InMemoryCharacterRepository()
        val fetched = SnapshotFactory.snapshot().copy(card = OrganizedPlayCardLink("Sample", "https://example.com/c"))
        val store = scope.store(repository) { fetched }
        store.useCardSource(object : OrganizedPlayCardSource {
            override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? {
                gate.pass()
                return "%PDF".toByteArray()
            }
        }) { it }
        val refresh = scope.launch { store.refresh() }
        testScheduler.runCurrent()
        refresh.cancel()
        refresh.join()
        assertNull(store.errorMessage.value)
        assertNull(store.cardPDF.value)
        assertFalse(store.isRefreshing.value)
    }

    @Test
    fun signingOutWhileTheCardIsTrimmedKeepsNoCard() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val fetched = SnapshotFactory.snapshot().copy(card = OrganizedPlayCardLink("Sample", "https://example.com/c"))
        var store: CharacterStore? = null
        store = scope.store(repository) { fetched }
        val signingOut = checkNotNull(store)
        signingOut.useCardSource(object : OrganizedPlayCardSource {
            override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? = "%PDF".toByteArray()
        }) { pdf ->
            // The trim runs away from the store's thread, so the sign-out is sent back to the store's own.
            scope.launch { signingOut.signOut() }
            pdf
        }
        signingOut.refresh()
        assertNull(signingOut.cardPDF.value)
        assertNull(repository.loadCard())
        assertNull(repository.loadSnapshot())
    }

    @Test
    fun aRefreshStartsTheProgressOver() = storeTest { scope ->
        val store = scope.store()
        val progress = RefreshProgress()
        progress.expect(3)
        progress.received()
        store.mutableRefreshProgress.value = progress
        store.refresh()
        assertEquals(0, progress.expected)
        assertEquals(0, progress.answered)
    }

    @Test
    fun aFailedSaveOfSettingsShowsItsMessageAndAnAttemptSaysNull() = storeTest { scope ->
        val failing = object : CharacterRepository by InMemoryCharacterRepository() {
            override fun saveSettings(settings: Map<String, CharacterSettings>) {
                throw RepositoryError("Saving your settings", "full")
            }
        }
        val store = scope.store(failing)
        store.update("123456-2001") { it.copy(notes = "lost") }
        assertEquals("Saving your settings failed: full", store.errorMessage.value)
        assertNull(store.attempt { throw IllegalStateException("Sample failure") })
        store.reportFailure(IllegalStateException("Sample report"))
        assertEquals("Sample report", store.errorMessage.value)
    }
}

package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardSource
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearchResults
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureSearching
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.networking.BoonSource
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir

/**
 * A source that gives up waiting throws a cancellation of its own (`TimeoutCancellationException`) while the store's
 * job is still running. It is a failure like another: the job ends, frees its place, and the next one can start.
 * Only a job the store itself canceled ends quietly. Not in the Swift, where a timeout is a `URLError`.
 */
class TimeoutInASourceTest {
    @TempDir
    lateinit var folder: File

    private suspend fun timeOut(): Nothing = withTimeout(1) { awaitCancellation() }

    private val boons = listOf(
        Boon(
            BoonFields(
                characterName = "Sample Hero",
                name = "Sample Lantern",
                downloadURL = "https://example.com/b?character=c1&reward=r1"
            )
        )
    )

    @Test
    fun aRefreshWhoseReadTimesOutSaysSoAndTheNextOneReads() = storeTest { scope ->
        var reads = 0
        val store = scope.store {
            reads += 1
            if (reads == 1) timeOut()
            SnapshotFactory.snapshot()
        }
        store.refresh()
        assertFalse(store.isRefreshing.value)
        assertEquals("paizo.com didn't answer. Check your connection, or try again later.", store.errorMessage.value)
        assertNull(store.lastRefresh.value)

        store.refresh()
        assertEquals(2, reads)
        assertNull(store.errorMessage.value)
        assertNotNull(store.lastRefresh.value)
    }

    @Test
    fun aCardDownloadThatTimesOutSaysSoAndTheRefreshEnds() = storeTest { scope ->
        val fetched = SnapshotFactory.snapshot().copy(card = OrganizedPlayCardLink("Sample", "https://example.com/c"))
        val store = scope.store { fetched }
        store.useCardSource(object : OrganizedPlayCardSource {
            override suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray? = timeOut()
        }) { it }
        store.refresh()
        assertFalse(store.isRefreshing.value)
        assertNotNull(store.errorMessage.value)
        assertNull(store.cardPDF.value)
        assertNotNull(store.lastRefresh.value)
    }

    @Test
    fun aBoonDownloadThatTimesOutEndsTheRunAndTheNextOneStarts() = storeTest { scope ->
        var requests = 0
        val source = object : BoonSource {
            override suspend fun pdf(boon: Boon): ByteArray? {
                requests += 1
                if (requests == 1) timeOut()
                return STORED_PDF
            }
        }
        val snapshot = SnapshotFactory.snapshot(boons)
        val store = scope.store { snapshot }
        store.useBoonDownloads(BoonDownloads(BoonLibrary(folder), source))
        store.refresh()
        store.waitForBoons()
        assertNull(store.boonFetch)
        assertNull(store.boonDownload.value)
        assertNotNull(store.errorMessage.value)
        assertEquals(emptyMap(), store.boonFiles.value)

        store.refresh()
        store.waitForBoons()
        assertEquals(2, requests)
        assertNull(store.boonFetch)
        assertEquals(listOf("c1/r1"), store.boonFiles.value.keys.toList())
    }

    @Test
    fun aCoverLookupThatTimesOutEndsThePassAndTheNextOneStarts() = storeTest { scope ->
        var searches = 0
        val search = object : AdventureSearching {
            override suspend fun adventures(matching: String, campaigns: List<Campaign>): AdventureSearchResults {
                searches += 1
                timeOut()
            }
        }
        val store = scope.store()
        store.useCoverFinder(CoverFinder(search))
        store.refresh()
        store.waitForCovers()
        assertNull(store.coverPass)
        assertEquals(1, searches)
        // A cover is decoration: nobody is told.
        assertNull(store.errorMessage.value)

        store.refresh()
        store.waitForCovers()
        assertEquals(2, searches)
        assertNull(store.coverPass)
    }

    @Test
    fun aRewardReadingThatTimesOutEndsQuietlyAndTheNextOneStarts() = storeTest { scope ->
        var readings = 0
        val store = scope.store()
        store.useRewardSource(object : RewardCatalogSource {
            override suspend fun rewardCatalog(): RewardCatalog {
                readings += 1
                timeOut()
            }
        })
        store.refresh()
        store.waitForRewards()
        assertNull(store.rewardFetch)
        assertNull(store.errorMessage.value)

        store.refresh()
        store.waitForRewards()
        assertEquals(2, readings)
        assertNull(store.rewardFetch)
    }

    /** The account read is the second one's, though the first one's refresh was still waiting for paizo.com. */
    @Test
    fun aRefreshAfterSigningOutDoesntWaitForTheOneStillReading() = storeTest { scope ->
        val held = Gate()
        val accounts = mutableListOf<suspend () -> AccountSnapshot>(
            { held.pass(); SnapshotFactory.snapshot() },
            { SnapshotFactory.snapshot(boons) }
        )
        val store = scope.store { accounts.removeAt(0)() }
        val first = scope.launch { store.refresh() }
        testScheduler.runCurrent()
        store.signOut()
        assertFalse(store.isRefreshing.value)

        store.refresh()
        assertEquals(1, store.roster.value.boons("123456-2001").size)
        assertFalse(store.isRefreshing.value)

        // The first account's answer arrives now: it is dropped, and it doesn't end a refresh that isn't its own.
        val third = Gate()
        accounts += { third.pass(); SnapshotFactory.snapshot(boons) }
        val later = scope.launch { store.refresh() }
        testScheduler.runCurrent()
        held.open()
        first.join()
        assertEquals(true, store.isRefreshing.value)
        assertEquals(1, store.roster.value.boons("123456-2001").size)
        third.open()
        later.join()
        assertFalse(store.isRefreshing.value)
        assertNull(store.errorMessage.value)
    }
}

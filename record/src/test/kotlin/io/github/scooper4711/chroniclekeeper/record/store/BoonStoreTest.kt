package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** Boon PDFs: the ones in the library are found, the rest download after the refresh (R1.7). */
class BoonStoreTest {
    @TempDir
    lateinit var base: File

    private var folders = 0

    private fun temporaryBoonFolder(): File = File(base, "boons-${folders++}")

    private fun boon(name: String, reward: String): Boon = Boon(
        BoonFields(
            characterName = "Sample Hero",
            name = name,
            downloadURL = "https://example.com/b?character=c1&reward=$reward"
        )
    )

    private fun CoroutineScope.store(boons: List<Boon>): CharacterStore {
        val snapshot = SnapshotFactory.snapshot(boons)
        return CharacterStore(InMemoryCharacterRepository(), this, { snapshot })
    }

    @Test
    fun aRefreshDownloadsEachMissingBoonOnce() = storeTest { scope ->
        val store = scope.store(listOf(boon("Sample Lantern", "r1"), boon("Secret", "r2locked")))
        val source = CountingBoonSource()
        store.useBoonDownloads(BoonDownloads(BoonLibrary(temporaryBoonFolder()), source))
        store.refresh()
        store.waitForBoons()
        assertEquals(listOf("c1/r1"), store.boonFiles.value.keys.sorted())
        assertEquals(setOf("c1/r2locked"), store.unavailableBoons.value)
        assertEquals(2, store.roster.value.boons("123456-2001").size)
        store.refresh()
        store.waitForBoons()
        assertEquals(1, source.requests.count { it == "c1/r1" })
    }

    /**
     * A new user may have hundreds of boons: the refresh ends with the account read, and they download after it,
     * with their own count for the status bar.
     */
    @Test
    fun boonsDownloadAfterTheRefreshEndsWithTheirOwnCount() = storeTest { scope ->
        val boons = listOf(boon("Sample Lantern", "r1"), boon("Map", "r2"), boon("Lantern", "r3"))
        val store = scope.store(boons)
        val source = GatedBoonSource()
        store.mutableBoonDownloads.value = BoonDownloads(BoonLibrary(temporaryBoonFolder()), source)
        store.refresh()
        assertFalse(store.isRefreshing.value)
        assertTrue(store.isDownloadingBoons.value)
        assertEquals(BoonDownloadCount(done = 0, total = 3), store.boonDownload.value)
        assertTrue(store.boonFiles.value.isEmpty())
        source.open()
        store.waitForBoons()
        assertEquals(3, store.boonFiles.value.size)
        assertTrue(store.boonDownload.value == null && !store.isDownloadingBoons.value)
    }

    @Test
    fun aRefreshDuringTheDownloadsStartsNoSecondRun() = storeTest { scope ->
        val store = scope.store(listOf(boon("Sample Lantern", "r1"), boon("Map", "r2")))
        val source = GatedBoonSource()
        store.mutableBoonDownloads.value = BoonDownloads(BoonLibrary(temporaryBoonFolder()), source)
        store.refresh()
        store.refresh()
        source.open()
        store.waitForBoons()
        assertEquals(2, source.requests)
    }

    /** The run under way works from the boons it started with: one a refresh brings meanwhile waits for it to end. */
    @Test
    fun aBoonARefreshBringsDuringTheDownloadsFollowsThem() = storeTest { scope ->
        val first = listOf(boon("Sample Lantern", "r1"))
        val later = first + boon("Map", "r2")
        var reads = 0
        val store = CharacterStore(InMemoryCharacterRepository(), scope, {
            reads += 1
            SnapshotFactory.snapshot(if (reads == 1) first else later)
        })
        val source = GatedBoonSource()
        store.mutableBoonDownloads.value = BoonDownloads(BoonLibrary(temporaryBoonFolder()), source)
        store.refresh()
        store.refresh()
        assertTrue(store.boonsToRecheck)
        source.open()
        while (store.isDownloadingBoons.value) store.waitForBoons()
        assertEquals(listOf("c1/r1", "c1/r2"), store.boonFiles.value.keys.sorted())
        assertEquals(2, source.requests)
    }

    @Test
    fun signingOutStopsTheDownloadsAndKeepsNothingMore() = storeTest { scope ->
        val store = scope.store(listOf(boon("Sample Lantern", "r1"), boon("Map", "r2")))
        val source = GatedBoonSource()
        store.mutableBoonDownloads.value = BoonDownloads(BoonLibrary(temporaryBoonFolder()), source)
        store.refresh()
        val downloads = assertNotNull(store.boonFetch)
        store.signOut()
        assertTrue(store.boonDownload.value == null && !store.isDownloadingBoons.value)
        source.open()
        downloads.join()
        assertTrue(store.boonFiles.value.isEmpty() && store.errorMessage.value == null)
    }

    @Test
    fun aPDFAlreadyInTheLibraryIsNotDownloaded() = storeTest { scope ->
        val lantern = boon("Sample Lantern", "r1")
        val library = BoonLibrary(temporaryBoonFolder())
        library.save(STORED_PDF, assertNotNull(library.fileURLs(listOf(lantern))[lantern.id]))
        val store = scope.store(listOf(lantern))
        val source = CountingBoonSource()
        store.refresh()
        store.useBoonDownloads(BoonDownloads(library, source))
        assertTrue(source.requests.isEmpty())
        assertNotNull(store.boonFiles.value[lantern.id])
    }

    @Test
    fun signingOutForgetsTheBoonFiles() = storeTest { scope ->
        val store = scope.store(listOf(boon("Sample Lantern", "r1")))
        store.useBoonDownloads(BoonDownloads(BoonLibrary(temporaryBoonFolder()), CountingBoonSource()))
        store.refresh()
        store.signOut()
        assertTrue(store.boonFiles.value.isEmpty() && store.roster.value.characters.isEmpty())
    }

    /** A failed download says why, stops the run, and leaves the rest to the next refresh. */
    @Test
    fun aFailedDownloadSaysWhyAndStopsTheRun() = storeTest { scope ->
        val store = scope.store(listOf(boon("Sample Lantern", "r1"), boon("Map", "r2")))
        val folder = temporaryBoonFolder()
        // A file where the character's folder goes, so saving the first PDF fails.
        folder.mkdirs()
        File(folder, "Sample Hero").writeText("not a folder")
        val source = CountingBoonSource()
        store.mutableBoonDownloads.value = BoonDownloads(BoonLibrary(folder), source)
        store.refresh()
        store.waitForBoons()
        assertEquals(1, source.requests.size)
        assertTrue(store.errorMessage.value.orEmpty().startsWith("Saving the boon"))
        assertNull(store.boonDownload.value)
    }
}

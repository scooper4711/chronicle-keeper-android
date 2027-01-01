package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.Covers
import io.github.scooper4711.chroniclekeeper.record.catalog.StubSearch
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalogSource
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedSheet
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.BoonLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.jupiter.api.io.TempDir

/**
 * A view model's scope runs a new job at once, up to its first wait (`Dispatchers.Main.immediate`), and so does the
 * dispatcher of these tests. A job of the store's whose work never waits has then run to its end before `launch`
 * returns it: it must not be left in its property as if it were still running, or no later job would start.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EagerDispatcherTest {
    @TempDir
    lateinit var base: File

    private fun eagerTest(body: suspend (CharacterStore) -> Unit) = storeTest(UnconfinedTestDispatcher()) { scope ->
        val boon = Boon(
            BoonFields(
                characterName = "Sample Hero",
                name = "Sample Lantern",
                downloadURL = "https://example.com/b?character=c1&reward=r1"
            )
        )
        val snapshot = SnapshotFactory.snapshot(listOf(boon))
        body(scope.store { snapshot })
    }

    @Test
    fun aBoonRunThatNeverWaitsIsOverWhenItEnds() = eagerTest { store ->
        val source = CountingBoonSource()
        store.useBoonDownloads(BoonDownloads(BoonLibrary(File(base, "boons")), source))
        store.refresh()

        assertEquals(setOf("c1/r1"), store.boonFiles.value.keys)
        assertFalse(store.isDownloadingBoons.value)
        assertNull(store.boonFetch)
        assertNull(store.boonDownload.value)
    }

    @Test
    fun aCoverPassThatNeverWaitsLeavesTheNextOneFree() = eagerTest { store ->
        store.useCoverFinder(CoverFinder(StubSearch(Covers.catalog)))
        store.refresh()

        assertEquals(Covers.CARNIVAL, store.cover(SessionFactory.session()))
        assertNull(store.coverPass)
    }

    @Test
    fun aRewardReadingThatNeverWaitsLeavesTheNextOneFree() = eagerTest { store ->
        val fresh = RewardCatalog(emptyList(), SessionFactory.defaultDate)
        store.useRewardSource(object : RewardCatalogSource {
            override suspend fun rewardCatalog(): RewardCatalog = fresh
        })
        store.refresh()

        assertNull(store.rewardFetch)
        assertEquals(fresh, store.rewardCatalog)
    }

    @Test
    fun aNamingPassThatNeverWaitsLeavesTheNextOneFree() = eagerTest { store ->
        store.refresh()
        store.useCoverFinder(CoverFinder(StubSearch(listOf(Covers.published("#6-05: Sample Scenario 5")))))
        val sheet = UnreportedSheet.session("a", SheetReading(), UnreportedFactory.summary())
        store.keep(UnreportedFactory.reading(), sheet, UnreportedFactory.HERO)

        assertNull(store.namingPass)
        val reading = store.settings(UnreportedFactory.HERO).wealth.sheetReadings[UnreportedSheet.key("a")]
        assertEquals("#6-05: Sample Scenario 5", reading?.title)
    }
}

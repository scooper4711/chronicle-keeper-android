package io.github.scooper4711.chroniclekeeper

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.scooper4711.chroniclekeeper.importwriter.RecordImporter
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFixture
import io.github.scooper4711.chroniclekeeper.recordimport.ItemFinder
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** An import on Android's own disk, which has to take the syncing of a folder (see `import-writer`). */
@RunWith(AndroidJUnit4::class)
class ImportOnADeviceTest {
    private val appFiles = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
    private val folder = File(appFiles, "import-${UUID.randomUUID()}")

    @After
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun anImportIsWrittenAndUndone() {
        val repository = FileCharacterRepository(folder)
        val account = AccountSnapshot(ImportFixture.summaries, ImportFixture.sessions, fetchedAt = ImportFixture.now)
        repository.saveSnapshot(account)
        repository.saveSettings(ImportFixture.settings)
        val store = CharacterStore(repository, CoroutineScope(Dispatchers.Unconfined), { account })
        store.load()
        val importer = RecordImporter(store, File(folder, "Imports"))
        val items = ItemFinder(ItemPriceList(ImportFixture.items))
        val file = ImportFixture.file("Character,Item,Bought After\n2001,Longsword,#6-02")

        val note = importer.write(importer.plan(listOf(file), items, ImportFixture.now), items)
        assertEquals(listOf(note), importer.imports())
        assertNull(importer.interrupted())
        assertEquals(1, repository.loadSettings().getValue(ImportFixture.VALERIA).wealth.purchases.size)

        importer.takeBackLatest()
        assertEquals(ImportFixture.settings, repository.loadSettings())
    }
}

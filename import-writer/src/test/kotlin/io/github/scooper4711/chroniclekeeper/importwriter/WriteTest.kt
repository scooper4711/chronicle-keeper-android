package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFixture
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** Writing an import with the real store and files. */
class WriteTest {
    @TempDir
    lateinit var base: File

    @Test
    fun anImportWritesWhatThePreviewShows() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        val plan = desk.plan(ImportDesk.sessions, ImportDesk.purchases)
        val before = desk.store.allSettings.value
        val expected = before + plan.preview.changes.associate {
            it.character to it.appliedTo(before[it.character] ?: CharacterSettings())
        }
        val note = desk.importer.write(plan, ImportDesk.items)
        assertEquals(expected, desk.saved)
        assertEquals(expected, desk.store.allSettings.value)
        assertEquals(listOf(3, 2, ImportFixture.now), listOf(note.purchases, note.sessions, note.date))
        assertEquals(listOf(note), desk.restarted().importer.imports())
        assertNull(desk.importer.interrupted())
    }

    /** Each step is on the disk before the next one, or a power cut could leave half an import and no note of it. */
    @Test
    fun theNoteIsOnTheDiskBeforeTheRecordChanges() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.write(ImportDesk.sessions)
        val app = desk.folder.name
        val copies = listOf("write wealth.json", "write settings.json", "sync before")
        val note = listOf("write importing.json", "sync 000001", "sync Imports", "sync $app")
        val record = listOf("save wealth.json", "save settings.json", "sync $app")
        val mark = listOf("move importing.json to finished.json", "sync 000001")
        assertEquals(copies + note + record + mark, desk.steps.taken)
    }

    @Test
    fun aPreviewThatIsOutOfDateWritesNothing() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        val plan = desk.plan(ImportDesk.sessions)
        desk.editWealth { it.copy(earned = it.earned + ("1234#1" to 900L)) }
        val before = desk.texts
        assertFailsWith<ImportFailure.PreviewChanged> { desk.importer.write(plan, ImportDesk.items) }
        assertEquals(before to emptyList(), desk.texts to desk.notes)
    }

    @Test
    fun theSameFileAgainHasNothingToWrite() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.write(ImportDesk.purchases)
        assertFailsWith<ImportFailure.NothingToWrite> { desk.write(ImportDesk.purchases) }
        assertEquals(1, desk.importer.imports().size)
    }

    /** The first import of somebody who never kept anything: there are no files yet. */
    @Test
    fun aFailedFirstSaveLeavesNoFiles() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        for (name in listOf("wealth.json", "settings.json")) File(desk.folder, name).delete()
        desk.store.load()
        desk.steps.failing = { it == "save settings.json" }
        assertFailsWith<ImportFailure.NotSaved> { desk.write(ImportDesk.sessions) }
        assertEquals(listOf(null, null), desk.texts)
        assertTrue(desk.store.allSettings.value.isEmpty() && desk.notes.isEmpty())
    }

    /** Without a place for the copies and the note, nothing is written. */
    @Test
    fun withoutANoteNothingIsWritten() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        File(desk.folder, "Imports").writeText("")
        assertFailsWith<ImportFailure.NotSaved> { desk.write(ImportDesk.sessions) }
        desk.checkOwnRecord()
    }

    @Test
    fun aRecordThatCannotBeReadIsLeftAlone() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        val plan = desk.plan(ImportDesk.sessions)
        desk.write(ImportDesk.purchases)
        File(desk.folder, "wealth.json").writeText("not a ledger")
        // Until it is loaded, the app shows what the file no longer has.
        assertFailsWith<ImportFailure.RecordUnsaved> { desk.importer.write(plan, ImportDesk.items) }
        desk.store.load()
        val before = desk.texts
        assertFailsWith<ImportFailure.RecordUnreadable> { desk.importer.write(plan, ImportDesk.items) }
        assertFailsWith<ImportFailure.RecordUnreadable> { desk.importer.takeBackLatest() }
        assertNull(desk.importer.interrupted())
        assertEquals(before, desk.texts)
    }

    /** Going back to the files after a failure would lose what the app shows and couldn't save. */
    @Test
    fun changesThatAreNotSavedComeFirst() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.steps.failing = { it == "save wealth.json" }
        desk.edit { it.copy(notes = "Typed while the disk was full") }
        desk.steps.failing = { false }
        assertFailsWith<ImportFailure.RecordUnsaved> { desk.write(ImportDesk.sessions) }
        assertEquals("Typed while the disk was full", desk.store.settings(ImportFixture.VALERIA).notes)
    }

    @Test
    fun theLastFiveAreKept() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        for (price in 1..7) desk.write(ImportDesk.trinket(price))
        assertEquals(5, desk.importer.imports().size)
        repeat(5) { desk.importer.takeBackLatest() }
        assertFailsWith<ImportFailure.NothingToTakeBack> { desk.importer.takeBackLatest() }
        val names = desk.wealth.purchases.values.map { it.name }.sorted()
        assertEquals(listOf("Grandmother's Locket", "Trinket 1", "Trinket 2"), names)
    }

    /** The demo keeps its record in memory. */
    @Test
    fun aStoreWithoutFilesWorksToo() = storeTest { scope ->
        val repository = InMemoryCharacterRepository(ImportDesk.ownSettings)
        repository.saveSnapshot(ImportDesk.account())
        val store = CharacterStore(repository, scope, { ImportDesk.account() })
        store.load()
        val importer = RecordImporter(store, File(base, "demo"))
        val plan = importer.plan(listOf(ImportDesk.sessions), ImportDesk.items, ImportFixture.now)
        importer.write(plan, ImportDesk.items)
        assertEquals(1, importer.imports().size)
        assertNull(importer.interrupted())
        importer.takeBackLatest()
        assertEquals(ImportDesk.ownSettings, store.allSettings.value)
    }
}

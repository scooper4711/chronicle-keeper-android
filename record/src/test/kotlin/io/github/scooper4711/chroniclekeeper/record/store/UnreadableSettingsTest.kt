package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** A file of the user's data that can't be read must never be saved over (code review). */
class UnreadableSettingsTest {
    @TempDir
    lateinit var base: File

    private val number = "123456-2001"
    private val broken = """{"format": 1, "content": {"123456-2001": {"earned": "not a dictionary"}}}"""
    private val newer = """{"format": 99, "content": {}}"""

    private fun storeWithUnreadableLedger(
        scope: CoroutineScope,
        ledger: String = broken
    ): Pair<CharacterStore, FileCharacterRepository> {
        val repository = FileCharacterRepository(File(base, "repository"))
        repository.saveSettings(mapOf(number to CharacterSettings(notes = "keep me")))
        File(repository.directory, "wealth.json").writeText(ledger)
        val store = scope.store(repository)
        store.load()
        return Pair(store, repository)
    }

    @Test
    fun anUnreadableLedgerStopsSavingAndSays() = storeTest { scope ->
        val (store, _) = storeWithUnreadableLedger(scope)
        assertFalse(store.canSaveSettings.value)
        assertTrue(store.errorMessage.value.orEmpty().contains("aren't saved"))
    }

    /**
     * The Swift also checks that the edit isn't reported for syncing, which Android leaves out (A1.6); here the
     * message the edit leaves is checked instead.
     */
    @Test
    fun anEditLeavesBothFilesAsTheyWere() = storeTest { scope ->
        val (store, repository) = storeWithUnreadableLedger(scope)
        val settingsFile = File(repository.directory, "settings.json")
        val before = settingsFile.readBytes()
        store.update(number) { it.copy(notes = "overwritten") }
        assertContentEquals(before, settingsFile.readBytes())
        assertEquals(broken, File(repository.directory, "wealth.json").readText())
        assertTrue(store.errorMessage.value.orEmpty().contains("aren't saved"))
    }

    @Test
    fun aDamagedLedgerIsNotTakenForANewerVersion() = storeTest { scope ->
        val (store, _) = storeWithUnreadableLedger(scope)
        assertFalse(store.settingsAreFromNewerVersion.value)
    }

    @Test
    fun settingsFromANewerVersionSaySoAndAreNotSaved() = storeTest { scope ->
        val (store, repository) = storeWithUnreadableLedger(scope, ledger = newer)
        val settingsFile = File(repository.directory, "settings.json")
        val before = settingsFile.readBytes()
        assertTrue(store.settingsAreFromNewerVersion.value)
        assertFalse(store.canSaveSettings.value)
        store.update(number) { it.copy(notes = "overwritten") }
        store.refresh()
        assertContentEquals(before, settingsFile.readBytes())
        assertEquals(newer, File(repository.directory, "wealth.json").readText())
    }
}

package io.github.scooper4711.chroniclekeeper.record.storage

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * Each saved JSON file as a whole, with its format number, as version 0.1 wrote it. Like the types' files, these are
 * never edited: a later version adds a folder of its own and must still read these.
 */
class WholeSavedFileTest {
    @TempDir
    lateinit var folder: File

    private fun golden(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/saved-format/0.1/files/$name.json")) { "No saved file $name" }
            .use { it.readBytes() }

    @Test
    fun everyWholeFileReadsBackAsItsValueAndWritesBackByteForByte() {
        for (file in WholeFiles.all) {
            @Suppress("UNCHECKED_CAST")
            val whole = file as WholeFile<Any?>
            val bytes = golden(whole.name)
            assertEquals(whole.value, SavedFileFormat.decode(whole.serializer, bytes), whole.name)
            assertEquals(
                String(bytes, Charsets.UTF_8), SavedFileFormat.encode(whole.serializer, whole.value), whole.name
            )
        }
    }

    @Test
    fun everyWholeFileStartsWithItsFormatNumber() {
        for (file in WholeFiles.all) {
            assertTrue(String(golden(file.name)).startsWith("{\n    \"format\": 1,\n    \"content\": "), file.name)
        }
    }

    @Test
    fun aRepositoryReadsTheFilesAndSavesThemBackAsTheyWere() {
        for (name in listOf("account", "rewards", "settings", "wealth")) {
            Files.write(File(folder, "$name.json").toPath(), golden(name))
        }
        val repository = FileCharacterRepository(folder)
        assertEquals(WholeFiles.account, repository.loadSnapshot())
        assertEquals(WholeFiles.rewards, repository.loadRewardCatalog())
        assertEquals(WholeFiles.settingsWithLedgers, repository.loadSettings())
        repository.saveSnapshot(WholeFiles.account)
        repository.saveRewardCatalog(WholeFiles.rewards)
        repository.saveSettings(repository.loadSettings())
        for (name in listOf("account", "rewards", "settings", "wealth")) {
            assertEquals(String(golden(name)), File(folder, "$name.json").readText(), name)
        }
    }

    @Test
    fun theSettingsFileHoldsNoLedger() {
        assertTrue(WholeFiles.settings.values.all { it.wealth.isEmpty })
        assertFalse(String(golden("settings")).contains("sheetReadings"))
    }
}

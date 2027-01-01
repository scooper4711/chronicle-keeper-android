package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * What version 0.8 changes in the saved format: a ledger with the Chronicle numbers the player typed. "0.8" is the
 * next release; the folder is open until tag v0.8.0 and frozen from then. Only the files whose form changed are in
 * `saved-format/0.8/`. Once frozen, every later version must read them.
 *
 * `0.3/files/wealth.json` speaks for 0.4 to 0.7 too: 0.7.0's own code (tag v0.7.0) wrote that file byte for byte.
 */
class SavedFormat08Test {
    @TempDir
    lateinit var folder: File

    private val numbers = mapOf("1234#2" to 12, "1234#1" to 5)

    private fun golden(path: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/saved-format/$path.json")) { "No saved file $path" }
            .use { it.readBytes() }

    private fun text(path: String): String = String(golden(path), Charsets.UTF_8)

    private fun repositoryWith(wealth: String): FileCharacterRepository {
        Files.write(File(folder, "settings.json").toPath(), golden("0.1/files/settings"))
        Files.write(File(folder, "wealth.json").toPath(), golden(wealth))
        return FileCharacterRepository(folder)
    }

    private fun FileCharacterRepository.saveNumbers(numbers: Map<String, Int>) {
        val loaded = loadSettings()
        val first = loaded.getValue(WholeFiles.FIRST)
        val changed = first.copy(wealth = first.wealth.copy(chronicleNumbers = numbers))
        saveSettings(loaded + (WholeFiles.FIRST to changed))
    }

    private fun savedWealth(): String = File(folder, "wealth.json").readText()

    @Test
    fun aLedgerWithNumbersReadsBackAndWritesBackByteForByte() {
        val content = text("0.8/CharacterWealth")
        val read = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), content)
        assertEquals(numbers, read.chronicleNumbers)
        assertEquals(content, SavedFormat.json.encodeToString(CharacterWealth.serializer(), read) + "\n")
    }

    /** What 0.7.0 saved is read whole, without a number, and saved as it was. */
    @Test
    fun aRepositoryReads0_7sFilesAndSavesThemBackAsTheyWere() {
        val repository = repositoryWith("0.3/files/wealth")
        val loaded = repository.loadSettings()
        assertTrue(loaded.values.all { it.wealth.chronicleNumbers.isEmpty() })
        repository.saveSettings(loaded)
        assertEquals(text("0.3/files/wealth"), savedWealth())
        assertEquals(text("0.1/files/settings"), File(folder, "settings.json").readText())
    }

    /** The first number typed adds its map and changes nothing else in the file. */
    @Test
    fun typingNumbersWritesThisVersionsFile() {
        repositoryWith("0.3/files/wealth").saveNumbers(numbers)
        assertEquals(text("0.8/files/wealth"), savedWealth())
        assertEquals(numbers, FileCharacterRepository(folder).loadSettings().getValue(WholeFiles.FIRST)
            .wealth.chronicleNumbers)
    }

    /** With every number emptied again, the file is 0.7's byte for byte, so that version can read it again. */
    @Test
    fun emptyingTheNumbersWritesTheFileAsItWasBefore() {
        repositoryWith("0.8/files/wealth").saveNumbers(emptyMap())
        assertEquals(text("0.3/files/wealth"), savedWealth())
    }
}

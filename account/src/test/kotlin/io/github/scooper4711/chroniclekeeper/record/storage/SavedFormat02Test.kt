package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

/**
 * What version 0.2 changed in the saved format, as 0.2.0 wrote it: a ledger with income earned (#91). Only the files
 * whose form changed are in `saved-format/0.2/`; the rest are 0.1's. Like those, they are never edited, and every
 * later version must read them.
 */
class SavedFormat02Test {
    @TempDir
    lateinit var folder: File

    private val wealth = WholeFiles.wealth.copy(earnedIncome = mapOf("1234#2" to 250L, "1234#1" to 125L))

    private fun golden(path: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/saved-format/$path.json")) { "No saved file $path" }
            .use { it.readBytes() }

    @Test
    fun aLedgerWithIncomeReadsBackAsItsValueAndWritesBackByteForByte() {
        val content = String(golden("0.2/CharacterWealth"), Charsets.UTF_8)
        assertEquals(wealth, SavedFormat.json.decodeFromString(CharacterWealth.serializer(), content))
        assertEquals(content, SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth) + "\n")
    }

    @Test
    fun theWholeWealthFileWithIncomeReadsBackAndWritesBackByteForByte() {
        val bytes = golden("0.2/files/wealth")
        val ledgers = mapOf(WholeFiles.FIRST to wealth)
        assertEquals(ledgers, SavedFileFormat.decode(WholeFiles.wealthSerializer, bytes))
        assertEquals(String(bytes, Charsets.UTF_8), SavedFileFormat.encode(WholeFiles.wealthSerializer, ledgers))
    }

    /** 0.2.0 changed only the ledger, so its settings file is 0.1's. */
    @Test
    fun aRepositoryReads0_2sFilesAndSavesThemBackAsTheyWere() {
        Files.write(File(folder, "settings.json").toPath(), golden("0.1/files/settings"))
        Files.write(File(folder, "wealth.json").toPath(), golden("0.2/files/wealth"))
        val repository = FileCharacterRepository(folder)
        val loaded = repository.loadSettings()
        assertEquals(wealth, loaded.getValue(WholeFiles.FIRST).wealth)
        repository.saveSettings(loaded)
        assertEquals(String(golden("0.2/files/wealth")), File(folder, "wealth.json").readText())
        assertEquals(String(golden("0.1/files/settings")), File(folder, "settings.json").readText())
    }
}

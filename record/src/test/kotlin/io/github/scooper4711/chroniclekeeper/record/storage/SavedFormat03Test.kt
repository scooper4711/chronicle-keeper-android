package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.creditTiming
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

/**
 * What version 0.3 changes in the saved format: a ledger with pregen marks (R2.13, #113) and credit timings (R2.13,
 * #119), beside 0.2's income. "0.3" is the next release; the folder is open until tag v0.3.0 and frozen from then;
 * anything stored that lands before the release goes into it. Only the files whose form changed are in
 * `saved-format/0.3/`; the rest are 0.1's. Once frozen, every later version must read them.
 */
class SavedFormat03Test {
    @TempDir
    lateinit var folder: File

    private val wealth = WholeFiles.wealth.copy(
        earnedIncome = mapOf("1234#2" to 250L, "1234#1" to 125L),
        pregenLevels = mapOf("1234#2" to 3),
        creditTimings = mapOf("1234#2" to "atOnce", "1234#1" to "held")
    )

    private fun golden(path: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/saved-format/$path.json")) { "No saved file $path" }
            .use { it.readBytes() }

    @Test
    fun aLedgerWithPregensAndTimingsReadsBackAsItsValueAndWritesBackByteForByte() {
        val content = String(golden("0.3/CharacterWealth"), Charsets.UTF_8)
        val read = SavedFormat.json.decodeFromString(CharacterWealth.serializer(), content)
        assertEquals(wealth, read)
        assertEquals(CreditTiming.AtOnce, read.creditTiming("1234#2"))
        assertEquals(CreditTiming.Held, read.creditTiming("1234#1"))
        assertEquals(content, SavedFormat.json.encodeToString(CharacterWealth.serializer(), wealth) + "\n")
    }

    @Test
    fun theWholeWealthFileWithPregensAndTimingsReadsBackAndWritesBackByteForByte() {
        val bytes = golden("0.3/files/wealth")
        val ledgers = mapOf(WholeFiles.FIRST to wealth)
        assertEquals(ledgers, SavedFileFormat.decode(WholeFiles.wealthSerializer, bytes))
        assertEquals(String(bytes, Charsets.UTF_8), SavedFileFormat.encode(WholeFiles.wealthSerializer, ledgers))
    }

    /** 0.3 changes only the ledger, so its settings file is 0.1's. */
    @Test
    fun aRepositoryReads0_3sFilesAndSavesThemBackAsTheyWere() {
        Files.write(File(folder, "settings.json").toPath(), golden("0.1/files/settings"))
        Files.write(File(folder, "wealth.json").toPath(), golden("0.3/files/wealth"))
        val repository = FileCharacterRepository(folder)
        val loaded = repository.loadSettings()
        assertEquals(wealth, loaded.getValue(WholeFiles.FIRST).wealth)
        repository.saveSettings(loaded)
        assertEquals(String(golden("0.3/files/wealth")), File(folder, "wealth.json").readText())
        assertEquals(String(golden("0.1/files/settings")), File(folder, "settings.json").readText())
    }

    /**
     * The Swift's test of the same name writes the version being built from a value and compares it with that
     * version's folder: here the repository writes 0.3's ledger and 0.1's settings from today's values.
     */
    @Test
    fun theCurrentVersionsFolderIsWhatTodaysCodeWrites() {
        val settings = WholeFiles.settingsWithLedgers.mapValues { (number, value) ->
            if (number == WholeFiles.FIRST) value.copy(wealth = wealth) else value
        }
        FileCharacterRepository(folder).saveSettings(settings)
        assertEquals(String(golden("0.3/files/wealth")), File(folder, "wealth.json").readText())
        assertEquals(String(golden("0.1/files/settings")), File(folder, "settings.json").readText())
    }
}

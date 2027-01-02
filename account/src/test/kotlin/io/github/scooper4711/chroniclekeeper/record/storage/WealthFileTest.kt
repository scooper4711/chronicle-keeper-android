package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthFactory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * The Swift's `WealthFileTests` of `WealthStorageTests`: the ledger is a file of its own. A file an older build
 * wrote lacks keys, so its tests hold a literal in Android's shape without them (the keys' defaults make them read
 * as empty): the older Apple file's own shape can't be read here.
 */
class WealthFileTest {
    @TempDir
    lateinit var base: File

    private val number = WealthFactory.NUMBER
    private val folder get() = File(base, "wealth")
    private val repository get() = FileCharacterRepository(folder)

    private fun text(name: String): String = File(folder, name).readText()

    private fun write(text: String, name: String) {
        folder.mkdirs()
        File(folder, name).writeText(text)
    }

    private fun settings(
        notes: String = "",
        purchases: List<String> = emptyList(),
        earned: Map<String, Long> = emptyMap()
    ) =
        CharacterSettings(
            notes = notes,
            wealth = purchases.fold(CharacterWealth(earned = earned)) { wealth, id ->
                wealth.add(WealthFactory.purchase(id, price = 100))
            }
        )

    @Test
    fun theLedgerIsSavedApartFromTheSettings() {
        repository.saveSettings(mapOf(number to settings(notes = "n", purchases = listOf("sample-rope"))))
        assertTrue("sample-rope" !in text("settings.json"))
        assertTrue("sample-rope" in text("wealth.json"))
        val loaded = assertNotNull(repository.loadSettings()[number])
        assertTrue(loaded.notes == "n" && loaded.wealth.purchases["sample-rope"] != null)
    }

    /** Only what comes in is limited (`Money.LARGEST_AMOUNT`): a record is read as it was saved. */
    @Test
    fun aStoredAmountAboveTheLargestIsReadUnchanged() {
        val large = Money.LARGEST_AMOUNT * Money.COPPER_PER_GOLD + 1
        val rope = WealthFactory.purchase("sample-rope", price = large)
        val wealth = CharacterWealth(earned = mapOf("1234#1" to large)).add(rope)
        repository.saveSettings(mapOf(number to CharacterSettings(wealth = wealth)))
        val loaded = assertNotNull(repository.loadSettings()[number]).wealth
        assertEquals(large, loaded.purchases["sample-rope"]?.unitPrice)
        assertEquals(mapOf("1234#1" to large), loaded.earned)
    }

    @Test
    fun settingsAnOlderVersionRewroteKeepTheLedger() {
        repository.saveSettings(mapOf(number to settings(notes = "n", purchases = listOf("sample-rope"))))
        // What an older build writes: only the fields it knows.
        write(
            """{"format": 1, "content": {"$number": {"defaultTrack": "slow", "startingLevel": 1, "overrides": {},""" +
                """ "notes": "old"}}}""",
            "settings.json"
        )
        val loaded = assertNotNull(repository.loadSettings()[number])
        assertTrue(loaded.notes == "old" && loaded.defaultTrack == Track.Slow)
        assertTrue(loaded.wealth.purchases["sample-rope"] != null)
    }

    @Test
    fun settingsFromBeforeTheLedgerStillLoad() {
        write("""{"format": 1, "content": {"$number": {"defaultTrack": "normal", "notes": "1.0"}}}""", "settings.json")
        val loaded = assertNotNull(repository.loadSettings()[number])
        assertTrue(loaded.notes == "1.0" && loaded.wealth.isEmpty)
    }

    @Test
    fun aLedgerWithoutOtherSettingsLoads() {
        repository.saveSettings(mapOf(number to settings(earned = mapOf("a" to 5L))))
        write("""{"format": 1, "content": {}}""", "settings.json")
        assertEquals(mapOf("a" to 5L), repository.loadSettings()[number]?.wealth?.earned)
    }

    @Test
    fun emptyLedgersArentWritten() {
        repository.saveSettings(mapOf(number to settings(notes = "n")))
        assertEquals("{\n    \"format\": 1,\n    \"content\": {}\n}\n", text("wealth.json"))
    }

    @Test
    fun aBrokenLedgerFileIsReported() {
        repository.saveSettings(emptyMap())
        write("nonsense", "wealth.json")
        assertFailsWith<RepositoryError> { repository.loadSettings() }
    }
}

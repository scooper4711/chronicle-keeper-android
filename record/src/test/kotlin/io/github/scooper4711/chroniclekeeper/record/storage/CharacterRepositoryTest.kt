package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** The repository's own behavior: its files, what it refuses to write over, and the errors it reports. */
class CharacterRepositoryTest {
    @TempDir
    lateinit var base: File

    private val folder get() = File(base, "app")
    private val repository get() = FileCharacterRepository(folder)
    private val pdf = "%PDF-1.4 a card".toByteArray()

    private fun write(name: String, text: String) {
        folder.mkdirs()
        File(folder, name).writeText(text)
    }

    private fun contents(): Map<String, String> =
        folder.listFiles().orEmpty().associate { it.name to it.readText() }

    private fun file(format: Int, content: String) = """{"format": $format, "content": $content}"""

    @Test
    fun aFolderWithNothingSavedHasNothing() {
        assertNull(repository.loadSnapshot())
        assertEquals(emptyMap(), repository.loadSettings())
        assertNull(repository.loadRewardCatalog())
        assertNull(repository.loadCard())
        assertFalse(folder.exists())
        assertEquals(folder, repository.folder)
    }

    @Test
    fun whatIsSavedIsLoadedAgain() {
        repository.saveSnapshot(WholeFiles.account)
        repository.saveSettings(WholeFiles.settingsWithLedgers)
        repository.saveRewardCatalog(WholeFiles.rewards)
        repository.saveCard(pdf)
        assertEquals(WholeFiles.account, repository.loadSnapshot())
        assertEquals(WholeFiles.settingsWithLedgers, repository.loadSettings())
        assertEquals(WholeFiles.rewards, repository.loadRewardCatalog())
        assertContentEquals(pdf, repository.loadCard())
        assertEquals(
            setOf("account.json", "settings.json", "wealth.json", "rewards.json", "card.pdf"), contents().keys
        )
    }

    @Test
    fun signingOutForgetsTheAccountAndTheCardAndKeepsTheRest() {
        repository.saveSnapshot(WholeFiles.account)
        repository.saveSettings(WholeFiles.settingsWithLedgers)
        repository.saveRewardCatalog(WholeFiles.rewards)
        repository.saveCard(pdf)
        repository.deleteSnapshot()
        assertNull(repository.loadSnapshot())
        assertNull(repository.loadCard())
        assertEquals(WholeFiles.rewards, repository.loadRewardCatalog())
        assertEquals(WholeFiles.settingsWithLedgers, repository.loadSettings())
        repository.deleteSnapshot()
    }

    @Test
    fun aStuckFileDoesNotKeepTheCardBehind() {
        repository.saveCard(pdf)
        // A folder with something in it can't be removed as a file can, and stands for a file that is stuck.
        File(folder, "account.json").mkdirs()
        File(folder, "account.json/stuck").writeText("x")
        val error = assertFailsWith<RepositoryError> { repository.deleteSnapshot() }
        assertEquals("Forgetting the account", error.operation)
        assertEquals("a file can't be removed (DirectoryNotEmptyException)", error.failure)
        assertNull(repository.loadCard())
    }

    @Test
    fun aSaveLeavesNoTemporaryFileBehind() {
        repository.saveSettings(WholeFiles.settingsWithLedgers)
        repository.saveSettings(WholeFiles.settingsWithLedgers)
        repository.saveCard(pdf)
        assertEquals(setOf("settings.json", "wealth.json", "card.pdf"), contents().keys)
    }

    @Test
    fun aSaveReplacesTheFileWhole() {
        repository.saveSettings(WholeFiles.settingsWithLedgers)
        repository.saveSettings(mapOf(WholeFiles.SECOND to CharacterSettings(notes = "changed")))
        assertEquals(setOf(WholeFiles.SECOND), repository.loadSettings().keys)
        assertEquals("changed", repository.loadSettings().getValue(WholeFiles.SECOND).notes)
        val wealth = SavedFileFormat.decode(WholeFiles.wealthSerializer, File(folder, "wealth.json").readBytes())
        assertEquals(emptyMap(), wealth)
    }

    @Test
    fun theUsersDataThatThisBuildCantReadIsNeverWrittenOver() {
        val newer = file(2, "{}")
        val unreadable = mapOf(
            "settings.json newer" to ("settings.json" to newer),
            "settings.json damaged" to ("settings.json" to "{\"format\": 1, \"conten"),
            "settings.json of another shape" to ("settings.json" to file(1, "[]")),
            "wealth.json newer" to ("wealth.json" to newer),
            "wealth.json damaged" to ("wealth.json" to "nonsense"),
            "wealth.json of another shape" to ("wealth.json" to """{"123456-2001": {}}""")
        )
        for ((situation, entry) in unreadable) {
            folder.deleteRecursively()
            repository.saveSettings(WholeFiles.settingsWithLedgers)
            write(entry.first, entry.second)
            val before = contents()
            val error = assertFailsWith<RepositoryError>(situation) {
                repository.saveSettings(mapOf(WholeFiles.SECOND to CharacterSettings(notes = "would replace")))
            }
            assertEquals(entry.second == newer, error.isFromNewerVersion, situation)
            assertEquals(before, contents(), situation)
        }
    }

    @Test
    fun aRefusedSaveSaysWhichFileStaysAsItIs() {
        write("wealth.json", file(2, "{}"))
        val error = assertFailsWith<RepositoryError> { repository.saveSettings(emptyMap()) }
        assertEquals("Saving your gold and purchases", error.operation)
        assertEquals("it was saved by a newer version of the app; wealth.json stays as it is", error.failure)
        assertEquals("Saving your gold and purchases failed: ${error.failure}", error.message)
        assertEquals(setOf("wealth.json"), contents().keys)
    }

    @Test
    fun aSettingsFileThatCantBeReadIsReportedWhenLoadingToo() {
        write("settings.json", file(2, "{}"))
        val newer = assertFailsWith<RepositoryError> { repository.loadSettings() }
        assertEquals("Loading your settings", newer.operation)
        assertTrue(newer.isFromNewerVersion)
        write("settings.json", "{\"format\": 1, \"conten")
        val damaged = assertFailsWith<RepositoryError> { repository.loadSettings() }
        assertFalse(damaged.isFromNewerVersion)
        assertEquals("it can't be read (SerializationException)", damaged.failure)
    }

    @Test
    fun theSitesCopiesAreReplacedWhateverTheOldOnesHold() {
        write("account.json", "nonsense")
        write("rewards.json", file(2, "{}"))
        repository.saveSnapshot(WholeFiles.account)
        repository.saveRewardCatalog(WholeFiles.rewards)
        assertEquals(WholeFiles.account, repository.loadSnapshot())
        assertEquals(WholeFiles.rewards, repository.loadRewardCatalog())
    }

    @Test
    fun aFailureNamesTheOperationAndNeverAPath() {
        write("account.json", "nonsense")
        File(folder, "card.pdf").mkdirs()
        val failures = listOf(
            assertFailsWith<RepositoryError> { repository.loadSnapshot() },
            assertFailsWith<RepositoryError> { repository.loadCard() },
            assertFailsWith<RepositoryError> { repository.saveCard(pdf) }
        )
        assertEquals(
            listOf("Loading the saved account", "Loading your ID card", "Saving your ID card"),
            failures.map { it.operation }
        )
        for (error in failures) {
            assertFalse(error.message.orEmpty().contains(base.path), error.message)
            assertTrue(error.message.orEmpty().startsWith("${error.operation} failed: "), error.message)
        }
    }

    @Test
    fun aFolderThatCantBeMadeIsReportedAsAFailedSave() {
        File(base, "app").writeText("a file where the folder should be")
        val error = assertFailsWith<RepositoryError> { repository.saveRewardCatalog(WholeFiles.rewards) }
        assertEquals("Saving the reward lists", error.operation)
        assertTrue(error.failure.startsWith("the file can't be written ("), error.failure)
    }

    @Test
    fun theInMemoryRepositoryKeepsEverythingAndForgetsTheSiteDataOnSignOut() {
        val memory = InMemoryCharacterRepository(WholeFiles.settingsWithLedgers)
        assertNull(memory.folder)
        assertEquals(WholeFiles.settingsWithLedgers, memory.loadSettings())
        memory.saveSnapshot(WholeFiles.account)
        memory.saveRewardCatalog(WholeFiles.rewards)
        memory.saveCard(pdf)
        assertEquals(WholeFiles.account, memory.loadSnapshot())
        assertContentEquals(pdf, memory.loadCard())
        memory.deleteSnapshot()
        assertNull(memory.loadSnapshot())
        assertNull(memory.loadCard())
        assertEquals(WholeFiles.rewards, memory.loadRewardCatalog())
        memory.saveSettings(emptyMap())
        assertEquals(emptyMap(), memory.loadSettings())
    }

    @Test
    fun theInMemoryCardIsACopy() {
        val memory = InMemoryCharacterRepository()
        val card = pdf.copyOf()
        memory.saveCard(card)
        card[0] = 0
        assertContentEquals(pdf, memory.loadCard())
        checkNotNull(memory.loadCard())[0] = 0
        assertContentEquals(pdf, memory.loadCard())
    }
}

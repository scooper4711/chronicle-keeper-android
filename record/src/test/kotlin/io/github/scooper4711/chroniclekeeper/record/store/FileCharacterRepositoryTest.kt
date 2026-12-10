package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.RepositoryError
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * The repository tests of the Swift's `CharacterStoreTests` file. They are here because that file is the store's;
 * the repository's own tests are `CharacterRepositoryTest`.
 */
class FileCharacterRepositoryTest {
    @TempDir
    lateinit var base: File

    private fun repository(): FileCharacterRepository = FileCharacterRepository(File(base, "repository"))

    private val snapshot = AccountSnapshot(
        characters = listOf(
            CharacterSummary("123456-2001", Campaign.Starfinder2, "Sample Hero", emptyList(), emptyList())
        ),
        sessions = listOf(SessionFactory.session()),
        fetchedAt = SessionFactory.defaultDate
    )

    @Test
    fun startsEmpty() {
        val repository = repository()
        assertNull(repository.loadSnapshot())
        assertTrue(repository.loadSettings().isEmpty())
    }

    @Test
    fun roundTripsTheSnapshot() {
        val repository = repository()
        repository.saveSnapshot(snapshot)
        val loaded = assertNotNull(repository.loadSnapshot())
        assertEquals(snapshot.characters, loaded.characters)
        assertEquals(snapshot.sessions, loaded.sessions)
        assertEquals(snapshot.fetchedAt, loaded.fetchedAt)
    }

    @Test
    fun roundTripsTheSettings() {
        val repository = repository()
        val settings = CharacterSettings(
            defaultTrack = Track.Slow,
            overrides = mapOf("1234#1" to SessionOverride(track = Track.Slow, xp = 2.0)),
            characterSheetLink = "https://example.com/sheet"
        )
        repository.saveSettings(mapOf("123456-2001" to settings))
        assertEquals(mapOf("123456-2001" to settings), repository.loadSettings())
    }

    @Test
    fun deletingTheSnapshotKeepsTheSettings() {
        val repository = repository()
        repository.saveSnapshot(snapshot)
        repository.saveSettings(mapOf("x" to CharacterSettings(notes = "n")))
        repository.deleteSnapshot()
        repository.deleteSnapshot()
        assertNull(repository.loadSnapshot())
        assertEquals("n", repository.loadSettings()["x"]?.notes)
    }

    @Test
    fun aCorruptFileSaysWhichOperationFailed() {
        val folder = File(base, "corrupt")
        folder.mkdirs()
        File(folder, "account.json").writeText("not json")
        val error = assertFailsWith<RepositoryError> { FileCharacterRepository(folder).loadSnapshot() }
        assertEquals("Loading the saved account", error.operation)
    }
}

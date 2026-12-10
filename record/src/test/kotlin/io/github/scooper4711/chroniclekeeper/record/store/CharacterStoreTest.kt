package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.networking.FailureMessage
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayError
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/** The store: refreshing, settings, signing out and chronicle PDFs. */
class CharacterStoreTest {
    @TempDir
    lateinit var base: File

    private val number = "123456-2001"
    private val session = SessionFactory.session()
    private val sheet = "%PDF-1.4".toByteArray()

    private fun chronicleFolder(name: String = "chronicles"): File = File(base, name)

    @Test
    fun refreshBuildsTheRosterAndSavesTheSnapshot() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val fresh = SnapshotFactory.snapshot()
        val store = scope.store(repository) { fresh }
        store.refresh()
        assertEquals(1, store.roster.value.characters.size)
        assertEquals(fresh.fetchedAt, store.lastRefresh.value)
        assertEquals(1, repository.loadSnapshot()?.characters?.size)
    }

    @Test
    fun loadShowsTheSavedSnapshotWithoutFetching() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveSnapshot(SnapshotFactory.snapshot())
        val store = scope.store(repository) { throw OrganizedPlayError.NoCredentials() }
        store.load()
        assertEquals(1, store.roster.value.characters.size)
        assertNull(store.errorMessage.value)
    }

    @Test
    fun aFailedRefreshKeepsTheSavedData() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        repository.saveSnapshot(SnapshotFactory.snapshot())
        val store = scope.store(repository) { throw OrganizedPlayError.NoCredentials() }
        store.load()
        store.refresh()
        assertEquals(1, store.roster.value.characters.size)
        assertEquals(FailureMessage.text(OrganizedPlayError.NoCredentials()), store.errorMessage.value)
        assertFalse(store.isRefreshing.value)
    }

    @Test
    fun userSettingsSurviveARefresh() = storeTest { scope ->
        val store = scope.store()
        store.refresh()
        store.update(number) { it.copy(defaultTrack = Track.Slow, notes = "Level 5 by Sample Con 2026") }
        store.refresh()
        assertEquals(Track.Slow, store.settings(number).defaultTrack)
        assertEquals("Level 5 by Sample Con 2026", store.roster.value.characters[0].settings.notes)
    }

    @Test
    fun settingsAreSavedAndLoadedAgain() = storeTest { scope ->
        val repository = InMemoryCharacterRepository()
        val first = scope.store(repository)
        first.update(number) { it.copy(startingLevel = 3) }
        val second = scope.store(repository)
        second.load()
        assertEquals(3, second.settings(number).startingLevel)
    }

    @Test
    fun signOutForgetsSiteDataButKeepsSettings() = storeTest { scope ->
        val store = scope.store()
        store.refresh()
        store.update(number) { it.copy(notes = "keep me") }
        store.signOut()
        assertTrue(store.roster.value.characters.isEmpty())
        assertNull(store.lastRefresh.value)
        assertEquals("keep me", store.settings(number).notes)
    }

    @Test
    fun unknownCharactersGetDefaultSettings() = storeTest { scope ->
        assertEquals(CharacterSettings(), scope.store().settings("nobody"))
    }

    @Test
    fun attachingAChronicleSavesItAndFindsItAgain() = storeTest { scope ->
        val original = scope.store()
        original.refresh()
        val folder = chronicleFolder()
        original.useChronicleLibrary(ChronicleLibrary(folder))
        original.attachChronicle(sheet, session, number)
        assertNull(original.errorMessage.value)
        assertNotNull(original.chronicleFiles.value[session.id])

        // A fresh store, pointed at the same library, finds the file that's already there.
        val again = scope.store()
        again.refresh()
        again.useChronicleLibrary(ChronicleLibrary(folder))
        assertNotNull(again.chronicleFiles.value[session.id])
    }

    @Test
    fun aRenamedCharacterKeepsTheSheetsAttachedUnderItsOldName() = storeTest { scope ->
        val library = ChronicleLibrary(chronicleFolder())
        val oldName = "Sample Old Name"
        library.save(sheet, File(library.folder, "$oldName/1234#1#$oldName.pdf"))
        val store = scope.store()
        store.refresh()
        store.useChronicleLibrary(library)
        val file = assertNotNull(store.chronicleFiles.value[session.id])
        assertEquals(library.file(number, session), file)
        assertContentEquals(sheet, file.readBytes())
    }

    /**
     * The Swift's sheet filed by name stays where it is because it is an iCloud placeholder, which can't be moved.
     * Android has no placeholders (A1.6): here the folder it would move to can't be written to while the store
     * looks, which leaves it where it is in the same way.
     */
    @Test
    fun attachingInPlaceOfASheetFiledByNameRemovesIt() = storeTest { scope ->
        val library = ChronicleLibrary(chronicleFolder())
        val named = File(library.folder, "Old Name/1234#1#Old Name.pdf")
        library.save(sheet, named)
        val characterFolder = File(library.folder, number)
        assertTrue(characterFolder.mkdirs() && characterFolder.setWritable(false))
        val store = scope.store()
        store.refresh()
        store.useChronicleLibrary(library)
        assertEquals(named, store.chronicleFiles.value[session.id])
        assertTrue(characterFolder.setWritable(true))
        store.attachChronicle(sheet, session, number)
        assertEquals(library.file(number, session), store.chronicleFiles.value[session.id])
        assertFalse(named.exists())
    }

    @Test
    fun anEarlierFailureDoesntStopASheetBeingAttachedOrRemoved() = storeTest { scope ->
        val store = scope.store { throw IOException("offline") }
        store.refresh()
        assertNotNull(store.errorMessage.value)
        store.useChronicleLibrary(ChronicleLibrary(chronicleFolder()))
        store.attachChronicle(sheet, session, number)
        assertNotNull(store.chronicleFiles.value[session.id])
        store.removeChronicle(session, number)
        assertNull(store.chronicleFiles.value[session.id])
    }

    @Test
    fun removingAChronicleForgetsIt() = storeTest { scope ->
        val store = scope.store()
        store.refresh()
        store.useChronicleLibrary(ChronicleLibrary(chronicleFolder()))
        store.attachChronicle(sheet, session, number)
        store.removeChronicle(session, number)
        assertNull(store.chronicleFiles.value[session.id])
    }

    @Test
    fun removingAChronicleForgetsWhatWasReadFromItAndKeepsTheGold() = storeTest { scope ->
        val store = scope.store()
        store.refresh()
        store.useChronicleLibrary(ChronicleLibrary(chronicleFolder()))
        store.attachChronicle(sheet, session, number)
        val key = session.keyWithinCharacter
        store.update(number) {
            val reading = UnreportedFactory.reading()
            it.copy(wealth = it.wealth.copy(sheetReadings = mapOf(key to reading), earned = mapOf(key to 1_400L)))
        }
        store.removeChronicle(session, number)
        assertNull(store.sheetReading(session, number))
        assertEquals(1_400L, store.settings(number).wealth.earned[key])
        store.removeChronicle(session, number)
        assertNull(store.errorMessage.value)
    }

    @Test
    fun signingOutForgetsTheChronicleFiles() = storeTest { scope ->
        val store = scope.store()
        store.refresh()
        store.useChronicleLibrary(ChronicleLibrary(chronicleFolder()))
        store.attachChronicle(sheet, session, number)
        store.signOut()
        assertTrue(store.chronicleFiles.value.isEmpty())
    }
}

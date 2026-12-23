package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.FRIEND
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.HERO
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/**
 * A session reported for the wrong character, which paizo.com then moves to the right one (#55): what the user
 * kept for it follows it. Sample Hero and Sample Friend stand for the Swift factory's two characters.
 */
class MovedSessionTest {
    @TempDir
    lateinit var base: File

    private val sessionKey = "777#2"
    private val pdf = "%PDF-1.4 a chronicle".toByteArray()

    /** The session as paizo.com first lists it, for the hero, and after the correction, for the friend. */
    private val herosSession: PlayedSession =
        SessionFactory.session(title = "#6-05: Sample Scenario 5", sessionNumber = 2, eventCode = "777")
    private val friendsSession: PlayedSession =
        UnreportedFactory.friendsSession("#6-05: Sample Scenario 5", eventCode = "777")

    private fun library(): ChronicleLibrary = ChronicleLibrary(File(base, "chronicles"))

    /**
     * The hero's session with a sheet, gold and a correction, and a purchase of the friend's linked to the sheet.
     * The Swift keeps the sheet's reading with `keep`, which comes with the store's part two: for a reported session
     * with no earlier reading it files the reading and its gold, which `update` does here.
     */
    private suspend fun CoroutineScope.storeWithHerosSession(
        library: ChronicleLibrary,
        hasSheet: Boolean = true,
        repository: CharacterRepository = InMemoryCharacterRepository()
    ): Pair<CharacterStore, AccountBox> {
        val account = AccountBox(listOf(SessionFactory.session(), herosSession))
        val store = store(repository) { account.value }
        store.refresh()
        store.useChronicleLibrary(library)
        if (hasSheet) {
            store.attachChronicle(pdf, herosSession, HERO)
            keep(UnreportedFactory.reading(code = "6-05"), store)
        }
        val heroRecord = record(HERO, store)
        store.update(HERO) { settings ->
            val wealth = settings.wealth.copy(
                earned = settings.wealth.earned + (sessionKey to 900L),
                pregenLevels = settings.wealth.pregenLevels + (sessionKey to 3)
            )
            settings.copy(wealth = wealth).withOverride(SessionOverride(track = Track.Slow), herosSession)
        }
        store.update(FRIEND) { settings ->
            val wand = Purchase(id = "wand", name = "Wand", unitPrice = 300)
                .linked(AccessLink(herosSession, heroRecord))
            settings.copy(wealth = settings.wealth.add(wand))
        }
        return Pair(store, account)
    }

    private fun keep(reading: SheetReading, store: CharacterStore) {
        store.update(HERO) { settings ->
            val wealth = settings.wealth
            settings.copy(
                wealth = wealth.copy(
                    sheetReadings = wealth.sheetReadings + (sessionKey to reading),
                    earned = wealth.earned + (sessionKey to assertNotNull(reading.funds))
                )
            )
        }
    }

    private suspend fun moveToFriend(account: AccountBox, store: CharacterStore) {
        account.replace(listOf(SessionFactory.session(), friendsSession))
        store.refresh()
    }

    @Test
    fun theSheetGoldAndCorrectionFollowTheSession() = storeTest { scope ->
        val (store, account) = scope.storeWithHerosSession(library())
        moveToFriend(account, store)
        val heroSettings = store.settings(HERO)
        assertNull(heroSettings.wealth.sheetReadings[sessionKey])
        assertNull(heroSettings.wealth.earned[sessionKey])
        assertTrue(heroSettings.overrides.keys.all { !it.startsWith(sessionKey) })
        val friendRecord = record(FRIEND, store)
        assertEquals("6-05", friendRecord.settings.wealth.sheetReadings[sessionKey]?.code)
        assertEquals(900L, friendRecord.settings.wealth.earned[sessionKey])
        assertEquals(Track.Slow, friendRecord.settings.overrideFor(friendsSession)?.track)
        val link = AccessLink(friendsSession, friendRecord)
        assertEquals(link, friendRecord.settings.wealth.purchases["wand"]?.accessLink)
    }

    /** What a stopped app leaves on disk: the move is one save, so the data is in one of the two characters (#100). */
    @Test
    fun aStopDuringTheMoveLosesNothing() = storeTest { scope ->
        val disk = InMemoryCharacterRepository()
        val stopping = StoppingRepository(disk)
        val (store, account) = scope.storeWithHerosSession(library(), repository = stopping)
        stopping.stopAfter(saves = 1)
        moveToFriend(account, store)
        val saved = disk.loadSettings()
        assertNull(saved[HERO]?.wealth?.earned?.get(sessionKey))
        assertEquals(900L, saved[FRIEND]?.wealth?.earned?.get(sessionKey))
        assertEquals("6-05", saved[FRIEND]?.wealth?.sheetReadings?.get(sessionKey)?.code)
        assertEquals(Track.Slow, saved[FRIEND]?.overrideFor(friendsSession)?.track)
        val link = AccessLink(friendsSession, record(FRIEND, store))
        assertEquals(link, saved[FRIEND]?.wealth?.purchases?.get("wand")?.accessLink)
    }

    /**
     * The move is one save: none leaves the gold under both characters or under neither, and the purchase linked to
     * the sheet points at it where it is (chronicle-keeper#215).
     */
    @Test
    fun noSaveHoldsHalfTheMove() = storeTest { scope ->
        val recording = SaveRecordingRepository()
        val (store, account) = scope.storeWithHerosSession(library(), repository = recording)
        val oldLink = AccessLink(herosSession, record(HERO, store))
        recording.forget()
        moveToFriend(account, store)
        val saves = recording.savedSettings
        assertTrue(saves.isNotEmpty())
        for (saved in saves) {
            val atHero = saved[HERO]?.wealth?.earned?.get(sessionKey) != null
            val atFriend = saved[FRIEND]?.wealth?.earned?.get(sessionKey) != null
            assertNotEquals(atHero, atFriend, "the gold is under both or neither")
            val markAtFriend = saved[FRIEND]?.wealth?.pregenLevels?.get(sessionKey) != null
            assertEquals(atFriend, markAtFriend, "the pregen mark is left behind")
            val wand = saved[FRIEND]?.wealth?.purchases?.get("wand")?.accessLink
            assertEquals(atHero, wand == oldLink, "the link points at a sheet that isn't there")
        }
        assertEquals(900L, saves.last()[FRIEND]?.wealth?.earned?.get(sessionKey))
    }

    /** An update that changes nothing isn't saved, not even for a character without settings yet. */
    @Test
    fun anUpdateThatChangesNothingIsntSaved() = storeTest { scope ->
        val recording = SaveRecordingRepository()
        val store = scope.store(recording) { AccountBox(listOf(SessionFactory.session())).value }
        store.refresh()
        recording.forget()
        store.update("123456-9999") { it }
        store.update(HERO) { it.copy(wealth = it.wealth.copy(earned = it.wealth.earned + ("777#9" to 100L))) }
        assertEquals(1, recording.savedSettings.size)
        assertNull(recording.savedSettings.last()["123456-9999"])
    }

    @Test
    fun thePDFMovesToTheNewCharactersFolder() = storeTest { scope ->
        val library = library()
        val (store, account) = scope.storeWithHerosSession(library)
        moveToFriend(account, store)
        val moved = File(library.folder, "123456-2002/777#2.pdf")
        assertEquals(moved, store.chronicleFiles.value[friendsSession.id])
        assertContentEquals(pdf, moved.readBytes())
        assertFalse(library.hasFile(File(library.folder, "123456-2001/777#2.pdf")))
    }

    @Test
    fun goldWithoutASheetFollowsToo() = storeTest { scope ->
        val (store, account) = scope.storeWithHerosSession(library(), hasSheet = false)
        moveToFriend(account, store)
        assertNull(store.settings(HERO).wealth.earned[sessionKey])
        assertEquals(900L, store.settings(FRIEND).wealth.earned[sessionKey])
    }

    @Test
    fun aSessionThatHasASheetThereKeepsIt() = storeTest { scope ->
        val (store, account) = scope.storeWithHerosSession(library())
        val friendsOwn = UnreportedFactory.reading(code = "6-05") { it.copy(xp = 2.0) }
        store.update(FRIEND) {
            it.copy(wealth = it.wealth.copy(sheetReadings = it.wealth.sheetReadings + (sessionKey to friendsOwn)))
        }
        moveToFriend(account, store)
        assertEquals(2.0, store.settings(FRIEND).wealth.sheetReadings[sessionKey]?.xp)
        assertEquals(4.0, store.settings(HERO).wealth.sheetReadings[sessionKey]?.xp)
    }

    /**
     * Another device moved the data to the friend, but this one hasn't read paizo.com since: its roster still lists
     * the session for the hero. Nothing moves back, neither the data nor the PDF. (Android has one device; the
     * test stands for an earlier move this device made, as the order of what it reads is the same.)
     */
    @Test
    fun aDeviceWithAnOlderRosterMovesNothingBack() = storeTest { scope ->
        val library = library()
        val (store, _) = scope.storeWithHerosSession(library)
        val moved = File(library.folder, "123456-2002/777#2.pdf")
        Files.createDirectories(moved.parentFile.toPath())
        Files.move(File(library.folder, "123456-2001/777#2.pdf").toPath(), moved.toPath())
        store.update(HERO) { it.takeSession(sessionKey).settings }
        store.update(FRIEND) {
            val reading = UnreportedFactory.reading(code = "6-05")
            it.copy(wealth = it.wealth.copy(sheetReadings = it.wealth.sheetReadings + (sessionKey to reading)))
        }
        store.locateChronicleFiles()
        assertNull(store.settings(HERO).wealth.sheetReadings[sessionKey])
        assertNotNull(store.settings(FRIEND).wealth.sheetReadings[sessionKey])
        assertTrue(library.hasFile(moved))
        assertNull(store.chronicleFiles.value[herosSession.id])
    }

    @Test
    fun aSessionNobodyListsAnyMoreStaysWhereItWas() = storeTest { scope ->
        val (store, account) = scope.storeWithHerosSession(library())
        account.replace(listOf(SessionFactory.session()))
        store.refresh()
        assertNotNull(store.settings(HERO).wealth.sheetReadings[sessionKey])
        assertNull(store.settings(FRIEND).wealth.sheetReadings[sessionKey])
    }
}


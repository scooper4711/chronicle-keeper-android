package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.FRIEND
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory.HERO
import io.github.scooper4711.chroniclekeeper.record.sheets.NumberedSession
import io.github.scooper4711.chroniclekeeper.record.sheets.filedUnderFullNumber
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.FileCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/**
 * A session number paizo.com writes with commas ("1,234,567") read as 0 in 0.1.2 and earlier (Apple #116), so what
 * the user kept for it is filed under "777#0". Once the number is read in full, it moves to the session's own key,
 * in one clear case only. The saved files are pinned as 0.1.2 wrote them (`NumberedSessionFiles`), not built through
 * today's functions. Sample Hero and Sample Friend stand for the Swift factory's Valeria and Pip.
 */
class NumberedSessionTest {
    @TempDir
    lateinit var base: File

    private val oldKey = "777#0"
    private val newKey = "777#1234567"
    private val pdf = "%PDF-1.4 a chronicle".toByteArray()

    private fun heros(number: Int, title: String = "#6-05: Sample Scenario 5"): PlayedSession =
        SessionFactory.session(title = title, sessionNumber = number, eventCode = "777")

    private val full = heros(1_234_567)
    private val repository by lazy { FileCharacterRepository(File(base, "repository")) }
    private val library by lazy { ChronicleLibrary(File(base, "chronicles")) }
    private val settingsFile get() = File(repository.directory, "settings.json")
    private val wealthFile get() = File(repository.directory, "wealth.json")
    private val oldPDF get() = File(library.folder, "$HERO/$oldKey.pdf")
    private val newPDF get() = File(library.folder, "$HERO/$newKey.pdf")

    /** The user's files as 0.1.2 saved them, a PDF under the old name, and a store that has loaded them. */
    private suspend fun CoroutineScope.storeBefore(
        account: AccountBox,
        wealth: String = NumberedSessionFiles.WEALTH,
        settings: String = NumberedSessionFiles.SETTINGS,
        saving: CharacterRepository = repository
    ): CharacterStore {
        repository.directory.mkdirs()
        settingsFile.writeText(settings)
        wealthFile.writeText(wealth)
        library.save(pdf, oldPDF)
        val store = store(saving) { account.value }
        store.load()
        store.useChronicleLibrary(library)
        return store
    }

    /** paizo.com's list as this version reads it: the long number in full. */
    private fun readInFull(sessions: List<PlayedSession> = listOf(full)) =
        AccountBox(listOf(SessionFactory.session()) + sessions)

    private fun savedFiles(): List<ByteArray> = listOf(settingsFile.readBytes(), wealthFile.readBytes())

    @Test
    fun everythingKeptMovesToTheFullNumber() = storeTest { scope ->
        val store = scope.storeBefore(readInFull())
        store.refresh()
        val settings = store.settings(HERO)
        assertNull(settings.wealth.sheetReadings[oldKey])
        assertNull(settings.wealth.earned[oldKey])
        assertEquals("6-05", settings.wealth.sheetReadings[newKey]?.code)
        assertEquals(900L, settings.wealth.earned[newKey])
        assertEquals(true, settings.wealth.replays[newKey])
        assertEquals(Track.Slow, settings.overrideFor(full)?.track)
        assertTrue(settings.overrides.keys.none { it.startsWith(oldKey) })
        assertEquals(newKey, settings.wealth.purchases["potion"]?.boughtAfter)
        val link = AccessLink(full, record(HERO, store))
        assertEquals(link, store.settings(FRIEND).wealth.purchases["wand"]?.accessLink)
    }

    @Test
    fun theSavedFilesKeepNeitherOldName() = storeTest { scope ->
        val store = scope.storeBefore(readInFull())
        store.refresh()
        for (file in listOf(settingsFile, wealthFile)) {
            val text = file.readText()
            assertFalse("\"$oldKey\"" in text || "$oldKey#" in text || "/$oldKey\"" in text, text)
        }
        val readAgain = FileCharacterRepository(repository.directory).loadSettings()
        assertEquals(900L, readAgain[HERO]?.wealth?.earned?.get(newKey))
    }

    /** The hero's move and the friend's relinked purchase are saved together (`fileUnderFullNumbers`). */
    @Test
    fun theMoveIsSavedInOneCall() = storeTest { scope ->
        val counting = SettingsSaveCounter(repository)
        val store = scope.storeBefore(readInFull(), saving = counting)
        store.refresh()
        assertEquals(1, counting.settingsSaves)
    }

    /** Income (R5.14) is something kept too: with nothing else under the old key, it still moves, in the one save. */
    @Test
    fun incomeAloneMovesToTheFullNumber() = storeTest { scope ->
        val onlyIncome = """{"format": 1, "content": {"$HERO": {"earnedIncome": {"$oldKey": 250}}}}"""
        val counting = SettingsSaveCounter(repository)
        val store = scope.storeBefore(readInFull(), onlyIncome, NumberedSessionFiles.EMPTY, counting)
        store.refresh()
        assertEquals(mapOf(newKey to 250L), store.settings(HERO).wealth.earnedIncome)
        assertEquals(1, counting.settingsSaves)
        assertFalse("\"$oldKey\"" in wealthFile.readText())
    }

    @Test
    fun movingAgainChangesNeitherFile() = storeTest { scope ->
        val store = scope.storeBefore(readInFull())
        store.refresh()
        val moved = savedFiles()
        store.refresh()
        savedFiles().zip(moved).forEach { (now, before) -> assertContentEquals(before, now) }
    }

    @Test
    fun thePDFTakesTheFullNumber() = storeTest { scope ->
        val store = scope.storeBefore(readInFull())
        store.refresh()
        assertEquals(newPDF, store.chronicleFiles.value[full.id])
        assertContentEquals(pdf, newPDF.readBytes())
        assertFalse(library.hasFile(oldPDF))
    }

    /**
     * The Swift's rule for the PDF: the reading is under the full key already. In the Swift another device moved it;
     * here the roster's second long number in the event stands for an older roster, so only the reading names it.
     */
    @Test
    fun aDeviceWithAnOlderRosterFindsThePDFToo() = storeTest { scope ->
        val store = scope.storeBefore(readInFull(listOf(full, heros(1_234_568, "#6-06: Another"))))
        store.update(HERO) { it.filedUnderFullNumber(NumberedSession(oldKey, full)) }
        store.refresh()
        assertEquals(newPDF, store.chronicleFiles.value[full.id])
    }

    /**
     * Android's own rule, a deliberate difference from the Swift: a PDF kept with nothing typed for it (settings that
     * couldn't be saved at Keep) has no reading to follow, and goes by the roster alone. Looking again changes nothing.
     */
    @Test
    fun aPDFWithNothingKeptForItTakesTheFullNumber() = storeTest { scope ->
        val store = scope.storeBefore(readInFull(), NumberedSessionFiles.EMPTY, NumberedSessionFiles.EMPTY)
        store.refresh()
        assertEquals(newPDF, store.chronicleFiles.value[full.id])
        assertFalse(library.hasFile(oldPDF))
        store.locateChronicleFiles()
        assertEquals(newPDF, store.chronicleFiles.value[full.id])
        assertContentEquals(pdf, newPDF.readBytes())
        assertEquals(listOf("$newKey.pdf"), newPDF.parentFile.list()?.toList())
    }

    @Test
    fun aShortNumberInTheSameEventDoesNotCount() = storeTest { scope ->
        val store = scope.storeBefore(readInFull(listOf(full, heros(2, "#6-06: Another"))))
        store.refresh()
        assertEquals(900L, store.settings(HERO).wealth.earned[newKey])
        assertNull(store.settings(HERO).wealth.earned["777#2"])
    }

    @Test
    fun twoLongNumbersInOneEventMoveNothing() = storeTest { scope ->
        val store = scope.storeBefore(readInFull(listOf(full, heros(1_234_568, "#6-06: Another"))))
        val before = savedFiles()
        store.refresh()
        savedFiles().zip(before).forEach { (now, earlier) -> assertContentEquals(earlier, now) }
        assertTrue(library.hasFile(oldPDF))
        assertFalse(library.hasFile(newPDF))
    }

    @Test
    fun aSessionStillListedAtZeroKeepsItsData() = storeTest { scope ->
        val store = scope.storeBefore(readInFull(listOf(heros(0), heros(1_234_567, "#6-06: Another"))))
        store.refresh()
        assertEquals(900L, store.settings(HERO).wealth.earned[oldKey])
        assertNull(store.settings(HERO).wealth.earned[newKey])
        assertTrue(library.hasFile(oldPDF))
    }

    /** The account 0.1.2 saved lists the session at 0: loading it, before the first refresh, moves nothing. */
    @Test
    fun theSavedRosterBeforeTheFirstRefreshMovesNothing() = storeTest { scope ->
        val atZero = listOf(SessionFactory.session(), heros(0))
        repository.directory.mkdirs()
        val saved = AccountSnapshot(UnreportedFactory.characters, atZero, fetchedAt = SessionFactory.defaultDate)
        repository.saveSnapshot(saved)
        val store = scope.storeBefore(readInFull())
        assertContentEquals(NumberedSessionFiles.SETTINGS.toByteArray(), settingsFile.readBytes())
        assertContentEquals(NumberedSessionFiles.WEALTH.toByteArray(), wealthFile.readBytes())
        assertEquals(oldPDF, store.chronicleFiles.value[heros(0).id])
    }

    @Test
    fun aFullNumberThatHasDataOfItsOwnKeepsIt() = storeTest { scope ->
        val ownData = NumberedSessionFiles.WEALTH.replace("\"$oldKey\": 900", "\"$oldKey\": 900, \"$newKey\": 10")
        val store = scope.storeBefore(readInFull(), ownData)
        store.refresh()
        assertEquals(10L, store.settings(HERO).wealth.earned[newKey])
        assertEquals(900L, store.settings(HERO).wealth.earned[oldKey])
        assertTrue(library.hasFile(oldPDF))
    }

    /** The friend has a session in the same event with no number: "777#0" names it too, but the data is the hero's. */
    @Test
    fun anotherCharactersUnnumberedSessionGetsNothing() = storeTest { scope ->
        val friendsSession = UnreportedFactory.friendsSession("#6-07: Friend's", eventCode = "777", sessionNumber = 0)
        val store = scope.storeBefore(readInFull(listOf(full, friendsSession)))
        store.refresh()
        assertNull(store.settings(FRIEND).wealth.earned[oldKey])
        assertEquals(900L, store.settings(HERO).wealth.earned[newKey])
    }

    @Test
    fun noMovedSessionGoesByAKeyAtZero() = storeTest { scope ->
        val friendsSession = UnreportedFactory.friendsSession("#6-07: Friend's", eventCode = "777", sessionNumber = 0)
        val store = scope.storeBefore(readInFull(listOf(full, heros(1_234_568, "#6-06: Another"), friendsSession)))
        store.refresh()
        assertNull(store.settings(FRIEND).wealth.earned[oldKey])
        assertEquals(900L, store.settings(HERO).wealth.earned[oldKey])
    }

    @Test
    fun unreadableSettingsMoveNothing() = storeTest { scope ->
        val broken = """{"format": 1, "content": {"$HERO": {"earned": "not a dictionary"}}}"""
        val store = scope.storeBefore(readInFull(), wealth = broken)
        store.refresh()
        assertContentEquals(NumberedSessionFiles.SETTINGS.toByteArray(), settingsFile.readBytes())
        assertEquals(broken, wealthFile.readText())
        assertTrue(library.hasFile(oldPDF))
        assertFalse(library.hasFile(newPDF))
    }

    @Test
    fun theDemoMovesNothing() = storeTest { scope ->
        val live = scope.storeBefore(readInFull())
        val account = liveAccount(accountStub(), File(base, "temporary"), repository = repository)
        val session = AccountSession(account, scope)
        session.startDemo()
        session.store.value.refresh()
        assertContentEquals(NumberedSessionFiles.SETTINGS.toByteArray(), settingsFile.readBytes())
        assertContentEquals(NumberedSessionFiles.WEALTH.toByteArray(), wealthFile.readBytes())
        assertTrue(library.hasFile(oldPDF))
        assertEquals(900L, live.settings(HERO).wealth.earned[oldKey])
    }
}

/** Counts the saves of the user's settings, which it passes on. */
private class SettingsSaveCounter(private val inner: CharacterRepository) : CharacterRepository by inner {
    var settingsSaves = 0
        private set

    override fun saveSettings(settings: Map<String, CharacterSettings>) {
        settingsSaves += 1
        inner.saveSettings(settings)
    }
}

package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.sheets.PendingSheetMatcher
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import java.io.File
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope

/**
 * Adding a chronicle sheet ahead of its report, and what happens to it when paizo.com lists the session, when the
 * user removes it and when the session turns up for another character (R1.14, R1.15). The Swift suite's test of a
 * PDF only in iCloud is left out (see `port-notes.tsv`).
 */
class UnreportedStoreTest : UnreportedStoreTesting() {
    @Test
    fun aSheetKeptAheadOfItsReportIsASessionWithItsGoldAndItsPDF() = storeTest { scope ->
        val library = library()
        val store = scope.store(AccountBox(listOf(SessionFactory.session())), library)
        val before = Instant.now()
        add(UnreportedFactory.reading { it.copy(playedOn = null, addedAt = null) }, store)
        val record = record(hero, store)
        val reading = assertNotNull(record.settings.wealth.sheetReadings[key])
        assertEquals(1, record.unreportedCount)
        assertEquals(8.0, record.level.xp)
        assertEquals(1_400L, record.settings.wealth.earned[key])
        assertNotNull(reading.addedAt)
        // The day the store's clock read, which a test running over midnight may see change.
        val days = setOf(SheetDay.text(before), SheetDay.text(Instant.now()))
        assertTrue(reading.playedOn in days, "${reading.playedOn}")
        val file = File(library.folder, "Pending/123456-2001/a.pdf")
        assertEquals(file, store.chronicleFiles.value[key])
        assertContentEquals(pdf, file.readBytes())
        assertTrue(store.hasSheet(sheet(store), hero))
    }

    @Test
    fun checkingTheSheetAgainKeepsWhenItWasAddedAndTheDayPlayed() = storeTest { scope ->
        val store = scope.store(AccountBox(listOf(SessionFactory.session())))
        add(UnreportedFactory.reading(), store)
        val first = assertNotNull(store.settings(hero).wealth.sheetReadings[key])
        val again = UnreportedFactory.reading { it.copy(xp = 2.0, playedOn = null, addedAt = null) }
        store.keep(again, sheet(store), hero)
        val second = assertNotNull(store.settings(hero).wealth.sheetReadings[key])
        assertEquals(2.0, second.xp)
        assertEquals(first.addedAt, second.addedAt)
        assertEquals("2026-06-01", second.playedOn)
    }

    /**
     * A sheet with a correction, a purchase bought and sold after it and another character's purchase linked to it,
     * whose session the GM then reports.
     */
    private suspend fun CoroutineScope.storeAfterTheReport(
        library: ChronicleLibrary,
        repository: StoppingRepository = StoppingRepository(InMemoryCharacterRepository()),
        savesAfterTheReport: Int = Int.MAX_VALUE
    ): CharacterStore {
        val account = AccountBox(listOf(SessionFactory.session()))
        val store = store(account, library, repository)
        add(UnreportedFactory.reading(), store)
        val unreported = sheet(store)
        store.update(hero) { settings ->
            val rope = Purchase(id = "rope", name = "Rope", unitPrice = 50, boughtAfter = key).soldAt(key)
            settings.withOverride(SessionOverride(track = Track.Slow), unreported)
                .let { it.copy(wealth = it.wealth.add(rope)) }
        }
        store.update(friend) { settings ->
            val wand = Purchase(id = "wand", name = "Wand", unitPrice = 300)
                .linked(AccessLink(unreported, store.roster.value.characters[0]))
            settings.copy(wealth = settings.wealth.add(wand))
        }
        repository.stopAfter(savesAfterTheReport)
        account.report(listOf(reported))
        store.refresh()
        return store
    }

    /** The row becomes the reported session and keeps its gold, correction and purchases. */
    @Test
    fun aRefreshThatBringsTheSessionFilesEverythingUnderIt() = storeTest { scope ->
        val store = scope.storeAfterTheReport(library())
        val record = record(hero, store)
        val wealth = record.settings.wealth
        assertEquals(0, record.unreportedCount)
        assertEquals(2, record.sessions.size)
        assertEquals(6.0, record.level.xp)
        assertNull(wealth.sheetReadings[key])
        assertEquals(4.0, wealth.sheetReadings["777#2"]?.xp)
        assertNull(wealth.sheetReadings["777#2"]?.playedOn)
        assertEquals(mapOf("777#2" to 1_400L), wealth.earned)
        assertEquals("777#2", wealth.purchases["rope"]?.boughtAfter)
        assertEquals("777#2", wealth.purchases["rope"]?.soldAfter)
        assertEquals(Track.Slow, record.settings.overrideFor(reported)?.track)
        assertNull(record.settings.overrides[key])
        assertTrue(store.sheetWarnings(reported, record).isEmpty())
    }

    @Test
    fun theSheetsPDFAndTheLinksToItFollowItToTheSession() = storeTest { scope ->
        val library = library()
        val store = scope.storeAfterTheReport(library)
        val link = assertNotNull(store.settings(friend).wealth.purchases["wand"]?.accessLink)
        assertEquals("123456-2001/777#2", link.sourceID)
        assertEquals("#6-05: Sample Scenario 5", link.sourceName)
        val place = library.file(hero, reported)
        assertEquals(mapOf(reported.id to place), store.chronicleFiles.value)
        assertContentEquals(pdf, place.readBytes())
        assertFalse(library.hasFile(assertNotNull(library.pendingSheet("123456-2001/a"))))
    }

    /** What a stopped app leaves on disk: the sheet and the links to it go to the session in one save. */
    @Test
    fun aStopWhileTheSheetGoesToItsSessionLosesNoLink() = storeTest { scope ->
        val disk = InMemoryCharacterRepository()
        val store = scope.storeAfterTheReport(library(), StoppingRepository(disk), savesAfterTheReport = 1)
        val saved = disk.loadSettings()
        assertEquals(4.0, saved[hero]?.wealth?.sheetReadings?.get("777#2")?.xp)
        assertEquals("123456-2001/777#2", saved[friend]?.wealth?.purchases?.get("wand")?.accessLink?.sourceID)
        assertEquals(store.settings(friend), saved[friend])
    }

    /** Gold the user typed for the reported session, and a correction made to it, are the session's own. */
    @Test
    fun whatTheReportedSessionAlreadyHasStays() = storeTest { scope ->
        val store = scope.store(AccountBox(listOf(SessionFactory.session())))
        val listed = SessionFactory.session()
        val wrongNumber = addSheetNamed("6-99", store)
        store.update(hero) { settings ->
            settings.copy(wealth = settings.wealth.copy(earned = settings.wealth.earned + ("1234#1" to 2_000L)))
                .withOverride(SessionOverride(xp = 3.0), listed)
                .withOverride(SessionOverride(track = Track.Slow), wrongNumber)
        }
        store.attach(PendingSheetMatcher.Match(sheet = wrongNumber, from = hero, session = listed, to = hero))
        val record = record(hero, store)
        assertEquals(mapOf("1234#1" to 2_000L), record.settings.wealth.earned)
        assertEquals(SessionOverride(xp = 3.0), record.settings.overrideFor(listed))
        assertEquals(
            setOf(SheetMismatch.Kind.Adventure, SheetMismatch.Kind.Funds),
            store.sheetWarnings(listed, record).map { it.kind }.toSet()
        )
    }

    private fun addSheetNamed(code: String, store: CharacterStore): PlayedSession {
        add(UnreportedFactory.reading(code = code), store)
        return sheet(store)
    }

    @Test
    fun aSheetKeptForAnAdventurePaizoAlreadyListsGoesToThatSessionAtOnce() = storeTest { scope ->
        val library = library()
        val store = scope.store(AccountBox(listOf(SessionFactory.session())), library)
        add(UnreportedFactory.reading(code = "6-04"), store)
        val record = record(hero, store)
        val listed = SessionFactory.session()
        assertEquals(0, record.unreportedCount)
        assertEquals(1_400L, record.settings.wealth.sheetReadings["1234#1"]?.funds)
        assertEquals(mapOf(listed.id to library.file(hero, listed)), store.chronicleFiles.value)
    }

    /** A character plays an adventure once for credit: a second sheet of it waits, and says so. */
    @Test
    fun aSheetWhoseSessionHasASheetAlreadyStaysAndWarns() = storeTest { scope ->
        val store = scope.store(AccountBox(listOf(SessionFactory.session())))
        val listed = SessionFactory.session()
        store.keep(UnreportedFactory.reading(code = "6-04"), listed, hero)
        add(UnreportedFactory.reading(code = "6-04"), store)
        val record = record(hero, store)
        assertEquals(1, record.unreportedCount)
        val warning = assertNotNull(store.sheetWarnings(sheet(store), record).firstOrNull())
        assertEquals(SheetMismatch.Kind.Adventure, warning.kind)
        assertTrue(warning.message.contains("paizo.com already lists #6-04: Sample Scenario 4"), warning.message)
    }

    /** Brief item 3: a pending sheet whose saved name has no place in the library is shown without a file. */
    @Test
    fun aPendingSheetWhoseNameHasNoPlaceIsShownWithoutAFileOrAnError() = storeTest { scope ->
        val account = AccountBox(listOf(SessionFactory.session()))
        val store = scope.store(account)
        store.keep(UnreportedFactory.reading(), newSheet(), hero)
        account.report(listOf(reported))
        store.refresh()
        store.update(hero) { settings ->
            val reading = assertNotNull(settings.wealth.sheetReadings["777#2"]).copy(pendingFile = "../elsewhere")
            settings.copy(wealth = settings.wealth.copy(sheetReadings = mapOf("777#2" to reading)))
        }
        store.locateChronicleFiles()
        assertNull(store.chronicleFiles.value[reported.id])
        assertNull(store.errorMessage.value)
        assertEquals(0, record(hero, store).unreportedCount)
    }
}

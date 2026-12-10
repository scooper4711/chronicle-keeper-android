package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.progress.XPSource
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterRepository
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** Keeping what was read from a session's chronicle sheet, and the ledger's gold it fills (R1.11, R1.12, R5.11). */
class SheetStoreTest {
    @TempDir
    lateinit var base: File

    private val number = "123456-2001"
    private val session = SessionFactory.session()
    private val key = session.keyWithinCharacter

    private suspend fun CoroutineScope.readStore(
        repository: CharacterRepository = InMemoryCharacterRepository()
    ): CharacterStore {
        val store = store(repository)
        store.refresh()
        return store
    }

    private fun reading(xp: Double? = 4.0, funds: Long? = 1_120, part: String? = "2001") =
        SheetReading(xp = xp, funds = funds, characterPart = part)

    private fun earned(store: CharacterStore): Long? = store.settings(number).wealth.earned[key]

    private fun typeGold(store: CharacterStore, gold: Long) {
        store.update(number) { it.copy(wealth = it.wealth.copy(earned = it.wealth.earned + (key to gold))) }
    }

    private fun warnings(store: CharacterStore): List<SheetMismatch> =
        store.sheetWarnings(session, store.roster.value.characters[0])

    @Test
    fun keepingAReadingFillsTheEmptyGoldField() = storeTest { scope ->
        val store = scope.readStore()
        store.keep(reading(), session, number)
        assertEquals(4.0, store.sheetReading(session, number)?.xp)
        assertEquals(1_120L, earned(store))
    }

    @Test
    fun goldTheUserTypedIsNeverReplaced() = storeTest { scope ->
        val store = scope.readStore()
        typeGold(store, 2_000)
        store.keep(reading(), session, number)
        assertEquals(2_000L, earned(store))
        val warning = assertNotNull(warnings(store).firstOrNull())
        assertEquals(SheetMismatch.Kind.Funds, warning.kind)
    }

    @Test
    fun aSheetWithoutGoldLeavesTheFieldEmpty() = storeTest { scope ->
        val store = scope.readStore()
        store.keep(reading(funds = null), session, number)
        assertNull(earned(store))
    }

    /** Gold a reading filled in is the sheet's, not typed: the sheet read again and corrected replaces it. */
    @Test
    fun aCorrectedReadingReplacesTheGoldTheEarlierOneFilledIn() = storeTest { scope ->
        val store = scope.readStore()
        store.keep(reading(funds = 1_120), session, number)
        store.keep(reading(funds = 1_420), session, number)
        assertEquals(1_420L, earned(store))
        store.keep(reading(funds = null), session, number)
        assertEquals(1_420L, earned(store))
    }

    @Test
    fun theUserCanTakeTheSheetsAmount() = storeTest { scope ->
        val store = scope.readStore()
        typeGold(store, 2_000)
        store.keep(reading(), session, number)
        store.useSheetAmount(session, number)
        assertEquals(1_120L, earned(store))
        assertTrue(warnings(store).isEmpty())
    }

    @Test
    fun takingTheAmountOfASheetWithoutOneChangesNothing() = storeTest { scope ->
        val store = scope.readStore()
        typeGold(store, 2_000)
        store.useSheetAmount(session, number)
        assertEquals(2_000L, earned(store))
    }

    @Test
    fun aClearedWarningStaysClearedWhenTheSameValueIsKeptAgain() = storeTest { scope ->
        val store = scope.readStore()
        val misread = reading(part = "2002")
        store.keep(misread, session, number)
        val warning = assertNotNull(warnings(store).firstOrNull())
        assertEquals(SheetMismatch.Kind.Character, warning.kind)
        store.clearWarning(warning.id, session, number)
        assertTrue(warnings(store).isEmpty())
        store.keep(misread, session, number)
        assertTrue(warnings(store).isEmpty())
        store.keep(reading(part = "2702"), session, number)
        assertEquals(1, warnings(store).size)
    }

    @Test
    fun theSheetsXPCountsOnceItIsKept() = storeTest { scope ->
        val store = scope.readStore()
        store.keep(reading(xp = 2.0), session, number)
        val progress = store.roster.value.characters[0].sessions[0]
        assertEquals(2.0, progress.xp)
        assertEquals(XPSource.Chronicle, progress.xpSource)
    }

    @Test
    fun removingTheSheetForgetsTheReadingAndKeepsTheGoldAndCorrections() = storeTest { scope ->
        val store = scope.readStore()
        store.useChronicleLibrary(ChronicleLibrary(File(base, "chronicles")))
        store.attachChronicle("%PDF-1.4".toByteArray(), session, number)
        store.keep(reading(), session, number)
        store.update(number) { it.withOverride(SessionOverride(track = Track.Slow), session) }
        store.removeChronicle(session, number)
        val settings = store.settings(number)
        assertNull(settings.wealth.sheetReadings[key])
        assertEquals(1_120L, settings.wealth.earned[key])
        assertEquals(Track.Slow, settings.overrideFor(session)?.track)
    }

    /** The Swift counts the changes it would sync (`onLocalChange`); Android has no sync, so this counts saves. */
    @Test
    fun removingASheetThatWasNeverReadSavesNothing() = storeTest { scope ->
        var saves = 0
        val counting = object : CharacterRepository by InMemoryCharacterRepository() {
            override fun saveSettings(settings: Map<String, CharacterSettings>) {
                saves += 1
            }
        }
        val store = scope.readStore(counting)
        store.useChronicleLibrary(ChronicleLibrary(File(base, "chronicles")))
        store.attachChronicle("%PDF-1.4".toByteArray(), session, number)
        val before = saves
        store.removeChronicle(session, number)
        assertEquals(before, saves)
        assertTrue(store.chronicleFiles.value.isEmpty())
    }

    @Test
    fun clearingAWarningOfASheetWithoutAReadingChangesNothing() = storeTest { scope ->
        val store = scope.readStore()
        store.clearWarning("character:2002", session, number)
        assertNull(store.sheetReading(session, number))
    }
}

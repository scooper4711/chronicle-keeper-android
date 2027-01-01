package io.github.scooper4711.chroniclekeeper.record.demo

import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetMismatch
import io.github.scooper4711.chroniclekeeper.record.storage.ChronicleLibrary
import io.github.scooper4711.chroniclekeeper.record.storage.InMemoryCharacterRepository
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import io.github.scooper4711.chroniclekeeper.record.store.refresh
import io.github.scooper4711.chroniclekeeper.record.store.sheetWarnings
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.record.store.useChronicleLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** The demo's chronicle sheets, as the store shows them once they are in the library. */
class DemoChroniclesTest {
    @TempDir
    lateinit var base: File

    /** The app module draws the page; here a PDF's header and the text stand for it. */
    private val page: (String) -> ByteArray = { text -> "%PDF-1.4 $text".toByteArray() }

    private suspend fun CoroutineScope.demoStore(withSettings: Boolean): CharacterStore {
        val settings = if (withSettings) DemoWealth.settings else emptyMap()
        val store = CharacterStore(InMemoryCharacterRepository(settings), this, { DemoAccount.snapshot() })
        store.load()
        store.refresh()
        return store
    }

    private fun library(): ChronicleLibrary {
        val library = ChronicleLibrary(File(base, "demo-chronicles"))
        DemoChronicles.addSheet(library, page)
        return library
    }

    @Test
    fun theDemosNewestSessionGetsAChronicleSheet() = storeTest { scope ->
        val store = scope.demoStore(withSettings = false)
        store.useChronicleLibrary(library())
        val newest = assertNotNull(store.roster.value.characters.firstOrNull()?.sessions?.firstOrNull())
        val sheet = assertNotNull(store.chronicleFiles.value[newest.id])
        assertEquals(1, store.chronicleFiles.value.size)
        assertTrue(sheet.readBytes().decodeToString().startsWith("%PDF"))
    }

    /** Pip has a sheet for a session paizo.com doesn't list yet (R1.14), of an adventure Valeria has played. */
    @Test
    fun theDemoHasASheetAheadOfItsReport() = storeTest { scope ->
        val store = scope.demoStore(withSettings = true)
        store.useChronicleLibrary(library())
        val pip = character(store, "Pip Underbough")
        val unreported = assertNotNull(pip.sessions.firstOrNull { !it.isReported })
        assertEquals(1, pip.unreportedCount)
        assertEquals("#6-05: Ashes Over Highhelm (1\u20134)", unreported.session.adventure.titleWithLevels)
        assertEquals(1_400L, pip.settings.wealth.earned[DemoChronicles.unreportedKey])
        assertNotNull(store.chronicleFiles.value[unreported.id])
        assertEquals(2, store.chronicleFiles.value.size)
        assertTrue(store.sheetWarnings(unreported.session, pip).isEmpty())
    }

    /** The demo's sheet names Pip's number on Valeria's session, and its gold is in her ledger. */
    @Test
    fun theDemosSheetHasAReadingWithAWarningToClear() = storeTest { scope ->
        val store = scope.demoStore(withSettings = true)
        val valeria = assertNotNull(store.roster.value.characters.firstOrNull())
        val newest = assertNotNull(valeria.sessions.firstOrNull()).session
        assertEquals(DemoChronicles.SESSION_KEY, newest.keyWithinCharacter)
        val warnings = store.sheetWarnings(newest, valeria)
        assertEquals(listOf(SheetMismatch.Kind.Character), warnings.map { it.kind })
        assertTrue(warnings.first().message.contains("Pip Underbough"))
        assertNotNull(DemoChronicles.reading.funds)
        assertEquals(DemoChronicles.reading.funds, valeria.settings.wealth.earned[DemoChronicles.SESSION_KEY])
    }

    private fun character(store: CharacterStore, name: String): CharacterRecord =
        assertNotNull(store.roster.value.characters.firstOrNull { it.name == name }, name)
}

package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.storage.SavedFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope

/** `SheetReading.origin` says that no chronicle sheet stands behind a session an import made (#310 there). */
class ReadingOriginTest : UnreportedStoreTesting() {
    @Test
    fun anyWordIsKept() {
        for (origin in listOf(null, SheetReading.SPREADSHEET, "aLaterWord")) {
            val reading = UnreportedFactory.reading { it.copy(origin = origin) }
            val saved = SavedFormat.json.encodeToString(SheetReading.serializer(), reading)
            assertEquals(origin != null, "origin" in saved, "a ledger without an import stays as it was")
            assertEquals(reading, SavedFormat.json.decodeFromString(SheetReading.serializer(), saved))
        }
    }

    @Test
    fun itMovesToTheReportedSession() = storeTest { scope ->
        val account = AccountBox(listOf(SessionFactory.session()))
        val store = scope.storeWithImport(account)
        account.report(listOf(reported))
        store.refresh()
        val readings = store.settings(hero).wealth.sheetReadings
        assertEquals(setOf(reported.keyWithinCharacter), readings.keys)
        assertEquals(SheetReading.SPREADSHEET, readings.getValue(reported.keyWithinCharacter).origin)
    }

    /** From then on it is the chronicle sheet's, before the report as after it. */
    @Test
    fun aChronicleSheetTakesItsPlace() = storeTest { scope ->
        for (isReported in listOf(false, true)) {
            val account = AccountBox(listOf(SessionFactory.session()))
            val store = scope.storeWithImport(account)
            if (isReported) {
                account.report(listOf(reported))
                store.refresh()
            }
            val session = if (isReported) reported else sheet(store)
            store.attachChronicle(pdf, session, hero)
            store.keep(UnreportedFactory.reading(), session, hero)
            val reading = store.sheetReading(session, hero)
            assertEquals("6-05" to null, reading?.code to reading?.origin)
        }
    }

    /** A session from an import: a reading and no file. */
    private suspend fun CoroutineScope.storeWithImport(account: AccountBox): CharacterStore {
        val store = store(account)
        val reading = UnreportedFactory.reading { it.copy(origin = SheetReading.SPREADSHEET) }
        store.update(hero) { it.copy(wealth = it.wealth.copy(sheetReadings = mapOf(key to reading))) }
        return store
    }
}

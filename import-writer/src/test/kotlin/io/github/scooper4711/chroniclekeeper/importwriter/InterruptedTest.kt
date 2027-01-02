package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFixture
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import org.junit.jupiter.api.io.TempDir

/** What the player did, and the app, while an import that was cut short waited for its answer. */
class InterruptedTest {
    @TempDir
    lateinit var base: File

    /** Between the two files: the ledger has the import, the corrections don't. */
    private fun CoroutineScope.half(): ImportDesk {
        val whole = ImportDesk(this, base)
        return whole.stoppedBefore("save settings.json") { whole.write(ImportDesk.sessions, ImportDesk.purchases) }
    }

    /** Somebody who never imported has no folder for it, and the check makes none. */
    @Test
    fun withoutAnImportTheCheckChangesNothing() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        assertNull(desk.importer.interrupted())
        assertTrue(!File(desk.folder, "Imports").exists())
        assertFailsWith<ImportFailure.NothingToFinish> { desk.importer.finishInterrupted() }
        assertFailsWith<ImportFailure.NothingToTakeBack> { desk.importer.takeBackInterrupted() }
    }

    /** Closing the question decides nothing: it comes again at each start, and nothing else goes before it. */
    @Test
    fun untilItIsSettledNothingElseGoes() = storeTest { scope ->
        val first = ImportDesk(scope, base)
        first.write(ImportDesk.trinket(1))
        val desk = first.stoppedBefore("save settings.json") { first.write(ImportDesk.sessions) }
        for (each in listOf(desk, desk.restarted())) {
            val before = each.texts
            assertNotNull(each.importer.interrupted())
            assertFailsWith<ImportFailure.EarlierInterrupted> { each.write(ImportDesk.purchases) }
            assertFailsWith<ImportFailure.EarlierInterrupted> { each.importer.takeBackLatest() }
            assertEquals(before to 1, each.texts to each.importer.imports().size)
        }
        desk.importer.takeBackInterrupted()
        desk.importer.takeBackLatest()
        desk.checkOwnRecord()
    }

    private fun CoroutineScope.changedMeanwhile(): ImportDesk {
        val desk = half()
        desk.importer.interrupted()
        desk.editWealth {
            val two = it.purchases.getValue(ImportDesk.sword).withQuantity(2)
            it.copy(purchases = it.purchases + (two.id to two), earned = it.earned + ("1234#1" to 999L))
        }
        desk.edit { it.copy(overrides = mapOf("1234#1" to SessionOverride(xp = 3.0))) }
        return desk.restarted()
    }

    @Test
    fun finishingKeepsWhatChangedMeanwhile() = storeTest { scope ->
        val desk = scope.changedMeanwhile()
        desk.importer.finishInterrupted()
        assertEquals(2 to 3, desk.wealth.purchases[ImportDesk.sword]?.quantity to desk.wealth.purchases.size)
        assertEquals(mapOf("1234#1" to 999L, "1234#2" to 500L, ImportDesk.newSession to 2000L), desk.wealth.earned)
        assertEquals(SessionOverride(xp = 3.0), desk.store.settings(ImportFixture.VALERIA).overrides["1234#1"])
    }

    @Test
    fun takingBackKeepsWhatChangedMeanwhile() = storeTest { scope ->
        val desk = scope.changedMeanwhile()
        val taken = desk.importer.takeBackInterrupted()
        assertEquals(listOf("Longsword"), taken.purchases.map { it.name })
        assertEquals(listOf("#6-02: The Lantern Fair"), taken.sessions.map { it.name })
        assertEquals(setOf(ImportDesk.sword, "mine"), desk.wealth.purchases.keys)
        assertEquals(mapOf("1234#1" to 999L, "1234#2" to 500L), desk.wealth.earned)
    }

    /** A refresh files the imported session under its report while the question is open. */
    @Test
    fun finishingBringsNoReportedSessionBack() = storeTest { scope ->
        val desk = scope.half().restarted(reporting = ImportDesk.report)
        desk.importer.finishInterrupted()
        assertTrue(desk.sessions().size == 5 && desk.sessions().all { it.isReported })
        assertEquals(mapOf("1234#1" to 1370L, "1234#2" to 500L, "1234#9" to 2000L), desk.wealth.earned)
        assertEquals(3, desk.wealth.purchases.size)
    }

    /**
     * Android's backup has the record and not the note. After a move to another phone, half an import is there and
     * nothing asks about it. The same file again fills in the rest.
     */
    @Test
    fun withoutItsNoteTheSameFileFillsInTheRest() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        val half = whole.stoppedBefore("save settings.json") { whole.write(ImportDesk.sessions, ImportDesk.purchases) }
        File(half.folder, "Imports").deleteRecursively()
        val desk = half.restarted()
        assertNull(desk.importer.interrupted())
        desk.write(ImportDesk.sessions, ImportDesk.purchases)
        assertEquals(whole.saved, desk.saved)
        assertFailsWith<ImportFailure.NothingToWrite> { desk.write(ImportDesk.sessions, ImportDesk.purchases) }
    }
}

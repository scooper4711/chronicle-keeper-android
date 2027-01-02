package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.store.storeTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

/**
 * The app stops, or the disk fails, at every step of an import and of taking one back. Afterward either the record is
 * as it was and nothing waits, or the next start asks, and then both answers are right.
 */
class EveryStepTest {
    @TempDir
    lateinit var base: File

    private fun ImportDesk.writeBoth() = write(ImportDesk.sessions, ImportDesk.purchases)

    @Test
    fun stoppedWhileWriting() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        val stopped = whole.stoppedAtEachStep { whole.writeBoth() }
        val asked = stopped.filterNot { it.isSettled(whole.saved) }
        // Before the second file, before the sync, before the mark.
        assertEquals(3, asked.size)
        for (desk in asked) desk.checkBothAnswers(whole.saved)
    }

    @Test
    fun stoppedWhileTakingBack() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        whole.writeBoth()
        val imported = whole.saved
        val asked = whole.stoppedAtEachStep { whole.importer.takeBackLatest() }.filterNot { it.isSettled(imported) }
        assertTrue(asked.isNotEmpty() && asked.all { it.importer.interrupted()?.wasTakingBack == true })
        for (desk in asked) desk.checkBothAnswers(imported)
    }

    /** The half that is there must not pass for the record from before. */
    @Test
    fun stoppedAgainWhileAnswering() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        val half = whole.stoppedBefore("save settings.json") { whole.writeBoth() }
        val finishing = half.restarted().let { it.stoppedAtEachStep { it.importer.finishInterrupted() } }
        val takingBack = half.restarted().let { it.stoppedAtEachStep { it.importer.takeBackInterrupted() } }
        val asked = (finishing + takingBack).filterNot { it.isSettled(whole.saved) }
        assertTrue(asked.isNotEmpty())
        for (desk in asked) desk.checkBothAnswers(whole.saved)
    }

    @Test
    fun failedWhileWriting() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        whole.writeBoth()
        for (step in whole.steps.taken.indices) {
            val desk = ImportDesk(scope, base)
            desk.failAt(step) { desk.writeBoth() }
            desk.checkAfterAFailure(whole.saved)
        }
    }

    @Test
    fun failedWhileTakingBack() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        whole.writeBoth()
        val (imported, start) = whole.restarted() to whole.steps.taken.size
        val record = whole.saved
        whole.importer.takeBackLatest()
        for (step in 0 until whole.steps.taken.size - start) {
            val desk = imported.restarted()
            desk.failAt(step) { desk.importer.takeBackLatest() }
            desk.checkAfterAFailure(record)
        }
    }

    @Test
    fun failedWhileAnswering() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        val half = whole.stoppedBefore("save settings.json") { whole.writeBoth() }
        val answers = listOf<(ImportDesk) -> Unit>(
            { it.importer.finishInterrupted() }, { it.importer.takeBackInterrupted() }
        )
        for (answer in answers) {
            val steps = half.restarted().also(answer).steps.taken
            for (step in steps.indices) {
                val once = half.restarted()
                once.failAt(step) { answer(once) }
                once.checkAfterAFailure(whole.saved)
                val forGood = half.restarted()
                forGood.failFrom(step) { answer(forGood) }
                forGood.checkAfterAFailure(whole.saved)
            }
        }
    }

    /** Then the copies stay too, and tell the next start that nothing was written. */
    @Test
    fun aNoteThatCannotBeDeletedKeepsItsCopies() = storeTest { scope ->
        val desk = ImportDesk(scope, base)
        desk.steps.failing = { it == "save wealth.json" || it == "delete importing.json" }
        assertFailsWith<ImportFailure.NotSaved> { desk.writeBoth() }
        val place = listOf("", "/before", "/before/settings.json", "/before/wealth.json", "/importing.json")
        assertEquals(place.map { "Imports/000001$it" }, desk.notes)
        assertTrue(desk.restarted().isSettled(emptyMap()))
    }

    /** From one step on, everything fails: putting the files back does too. */
    @Test
    fun aDiskThatStaysBroken() = storeTest { scope ->
        val whole = ImportDesk(scope, base)
        whole.writeBoth()
        for (step in whole.steps.taken.indices) {
            val desk = ImportDesk(scope, base)
            desk.failFrom(step) { desk.writeBoth() }
            desk.checkAfterAFailure(whole.saved)
        }
    }

    private fun ImportDesk.failAt(step: Int, work: () -> Unit) {
        steps.failing = { steps.taken.size == step + 1 }
        ignoringFailure(work)
        steps.failing = { false }
    }

    private fun ImportDesk.failFrom(step: Int, work: () -> Unit) {
        steps.failing = { steps.taken.size > step }
        ignoringFailure(work)
        steps.failing = { false }
    }

    private fun ImportDesk.ignoringFailure(work: () -> Unit) {
        val before = saved
        try {
            work()
        } catch (error: ImportFailure.NotSaved) {
            assertEquals(before, saved, "$error")
        } catch (_: ImportFailure.PartlySaved) {
            assertTrue(importer.interrupted() != null, "${steps.taken}")
        }
        assertEquals(saved, store.allSettings.value)
    }

    private fun ImportDesk.checkAfterAFailure(imported: Map<String, CharacterSettings>) {
        val next = restarted()
        if (!next.isSettled(imported)) next.checkBothAnswers(imported)
    }

    /** Whether nothing waits. Then the import is there as a whole with its note, or not at all. */
    private fun ImportDesk.isSettled(imported: Map<String, CharacterSettings>): Boolean {
        val before = texts
        if (importer.interrupted() != null) return false
        assertEquals(before, texts)
        if (importer.imports().isEmpty()) {
            checkOwnRecord()
            assertEquals(emptyList(), notes)
        } else {
            assertEquals(imported, saved)
        }
        return true
    }

    private fun ImportDesk.checkBothAnswers(imported: Map<String, CharacterSettings>) {
        val other = restarted()
        val note = importer.finishInterrupted()
        assertEquals(imported, saved)
        assertEquals(imported, store.allSettings.value)
        assertEquals(listOf(note) to null, importer.imports() to importer.interrupted())
        importer.takeBackLatest()
        checkOwnRecord()
        val taken = other.importer.takeBackInterrupted()
        assertEquals(TakenBack(note, emptyList(), emptyList()), taken)
        other.checkOwnRecord()
        assertEquals(emptyList(), other.notes)
    }
}

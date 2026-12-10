package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Notes are saved when the user pauses, not with every keystroke. */
@OptIn(ExperimentalCoroutinesApi::class)
class NotesSaverTest {
    private val saved = mutableListOf<NotesEdit>()
    private val inputs = MutableSharedFlow<NotesInput>(extraBufferCapacity = 16)

    private fun TestScope.start() {
        backgroundScope.launch { NotesSaver(QUIET) { saved += it }.run(inputs) }
        runCurrent()
    }

    private fun TestScope.typed(id: String, text: String) {
        inputs.tryEmit(NotesInput.Edited(NotesEdit(id, text)))
        runCurrent()
    }

    @Test
    fun keystrokesInARowAreOneSave() = runTest {
        start()
        typed("123456-2001", "S")
        advanceTimeBy(QUIET - 1)
        typed("123456-2001", "Sa")
        advanceTimeBy(QUIET - 1)
        typed("123456-2001", "Sam")
        advanceTimeBy(QUIET - 1)
        runCurrent()
        assertEquals(emptyList(), saved)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf(NotesEdit("123456-2001", "Sam")), saved)
        advanceTimeBy(QUIET * 3)
        assertEquals(1, saved.size)
    }

    @Test
    fun anotherCharactersNotesSaveWhatWaitsAtOnce() = runTest {
        start()
        typed("123456-2001", "First")
        runCurrent()
        typed("123456-2002", "Second")
        runCurrent()
        assertEquals(listOf(NotesEdit("123456-2001", "First")), saved)
        advanceTimeBy(QUIET)
        runCurrent()
        assertEquals(listOf(NotesEdit("123456-2001", "First"), NotesEdit("123456-2002", "Second")), saved)
    }

    @Test
    fun aFlushSavesWhatWaitsAtOnceAndOnlyOnce() = runTest {
        start()
        typed("123456-2001", "Waiting")
        runCurrent()
        inputs.tryEmit(NotesInput.Flush)
        runCurrent()
        assertEquals(listOf(NotesEdit("123456-2001", "Waiting")), saved)
        advanceTimeBy(QUIET * 2)
        inputs.tryEmit(NotesInput.Flush)
        runCurrent()
        assertEquals(1, saved.size)
    }

    private companion object {
        const val QUIET = 500L
    }
}

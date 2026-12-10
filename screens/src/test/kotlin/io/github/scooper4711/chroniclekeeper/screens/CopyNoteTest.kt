package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** The note on the ID card: shown for two seconds after a tap, and for two seconds after the last of several. */
@OptIn(ExperimentalCoroutinesApi::class)
class CopyNoteTest {
    @Test
    fun theNoteShowsTheNumberForTwoSeconds() = runTest {
        val note = CopyNote(backgroundScope)
        assertNull(note.copied.value)
        note.show("123456")
        assertEquals("123456", note.copied.value)
        advanceTimeBy(CopyNote.HIDE_AFTER_MILLIS - 1)
        assertEquals("123456", note.copied.value)
        advanceTimeBy(1)
        runCurrent()
        assertNull(note.copied.value)
    }

    @Test
    fun aNewTapStartsTheTwoSecondsAgain() = runTest {
        val note = CopyNote(backgroundScope)
        note.show("123456")
        advanceTimeBy(1_500)
        note.show("123456")
        advanceTimeBy(1_500)
        assertEquals("123456", note.copied.value)
        advanceTimeBy(500)
        runCurrent()
        assertNull(note.copied.value)
    }

    @Test
    fun anotherNumberReplacesTheFirstAndTheFirstsTimerDoesNotHideIt() = runTest {
        val note = CopyNote(backgroundScope, hideAfterMillis = 100)
        note.show("123456")
        advanceTimeBy(60)
        note.show("123457")
        advanceTimeBy(60)
        assertEquals("123457", note.copied.value)
        advanceTimeBy(40)
        runCurrent()
        assertNull(note.copied.value)
    }
}

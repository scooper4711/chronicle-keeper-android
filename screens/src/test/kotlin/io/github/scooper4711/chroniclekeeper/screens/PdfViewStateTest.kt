package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PdfViewStateTest {
    private val unreadable = PdfViewState.Unreadable("This PDF can't be shown.")

    @Test
    fun aMissingFileIsUnreadable() {
        assertEquals(unreadable, PdfViewState.of(PdfOpening.Missing))
    }

    @Test
    fun everyFailureIsUnreadable() {
        for (reason in PdfFailure.entries) {
            assertEquals(unreadable, PdfViewState.of(PdfOpening.Failed(reason)), "$reason")
        }
    }

    @Test
    fun aFileWithNoPagesIsUnreadable() {
        assertEquals(unreadable, PdfViewState.of(PdfOpening.Opened(0)))
    }

    @Test
    fun aFileWithPagesShowsThemAll() {
        assertEquals(PdfViewState.Pages(1), PdfViewState.of(PdfOpening.Opened(1)))
        assertEquals(PdfViewState.Pages(12), PdfViewState.of(PdfOpening.Opened(12)))
    }

    @Test
    fun theUnreadableMessageNamesNoPathAndNoFailure() {
        assertEquals("This PDF can't be shown.", PdfText.UNREADABLE)
    }

    @Test
    fun thePageCountIsKnownOnlyOnceThePagesAre() {
        assertEquals(7, PdfViewState.Pages(7).pageCount(unknown = -1))
        assertEquals(-1, PdfViewState.Loading.pageCount(unknown = -1))
        assertEquals(-1, unreadable.pageCount(unknown = -1))
    }

    @Test
    fun onlyAFileShownAsPagesIsHandedOn() {
        assertTrue(PdfViewState.Pages(1).canHandOn)
        assertFalse(PdfViewState.Loading.canHandOn)
        assertFalse(PdfViewState.Unreadable(PdfText.UNREADABLE).canHandOn)
    }
}

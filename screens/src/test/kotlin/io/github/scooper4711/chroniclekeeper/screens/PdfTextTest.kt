package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class PdfTextTest {
    @Test
    fun aDoneRequestSaysNothing() {
        assertEquals("", PdfText.message(FileActionResult.DONE))
    }

    @Test
    fun aRequestWithNoAppSaysSo() {
        assertEquals("No app on this device opens PDFs.", PdfText.message(FileActionResult.NO_APP))
    }

    @Test
    fun aRefusedFileSaysItCantBeHandedOn() {
        assertEquals("This PDF can't be handed on.", PdfText.message(FileActionResult.REFUSED))
    }

    @Test
    fun sharingIsTitledShare() {
        assertEquals("Share", PdfText.SHARE_TITLE)
    }
}

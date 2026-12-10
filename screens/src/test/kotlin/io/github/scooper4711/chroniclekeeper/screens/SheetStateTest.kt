package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.storage.CharacterSheetFile
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The character sheet's row: what it shows for a link, a file or nothing, and which links the app opens. */
class SheetStateTest {
    private val day = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US).withZone(ZoneOffset.UTC)
    private val added = Instant.parse("2026-12-07T10:00:00Z")

    private fun sheetOf(link: String, file: CharacterSheetFile? = null): SheetState {
        val settings = CharacterSettings(characterSheetLink = link)
        return SheetState.of(settings.characterSheetURL, settings.characterSheetLink, file)
    }

    private fun stored(name: String, kind: CharacterSheetFile.Kind, at: Instant? = added) =
        CharacterSheetFile(File("Character Sheet/$name"), kind, at)

    @Test
    fun noLinkAndNoFileIsAnEmptyRow() {
        assertEquals(SheetState.Empty(""), sheetOf(""))
        assertNull(sheetOf("").headerTitle)
    }

    @Test
    fun aWebLinkShowsItsSiteAndOpens() {
        val sheet = sheetOf(" https://pathbuilder2e.com/sheet/123 ")
        assertEquals(SheetState.Link("https://pathbuilder2e.com/sheet/123", "Pathbuilder", canOpen = true), sheet)
        assertEquals("Open Character Sheet", sheet.headerTitle)
    }

    @Test
    fun aFileLinkShowsItsSiteButIsNotOpened() {
        val sheet = sheetOf("file:///storage/emulated/0/Download/hero.json")
        assertEquals(false, (sheet as SheetState.Link).canOpen)
        assertEquals("hero.json", sheet.site)
        assertNull(sheet.headerTitle)
    }

    @Test
    fun aLinkOfAnotherSchemeStaysInTheField() {
        assertEquals(SheetState.Empty("content://provider/hero"), sheetOf("content://provider/hero"))
        assertEquals(SheetState.Empty("pathbuilder2e.com/sheet"), sheetOf("pathbuilder2e.com/sheet"))
    }

    @Test
    fun onlyHttpAndHttpsLinksAreOpened() {
        for (link in listOf("http://example.com", "HTTPS://example.com/a", " https://example.com")) {
            assertTrue(SheetLinks.canOpen(link), link)
        }
        for (link in listOf("file:///a.pdf", "content://a/b", "javascript:alert(1)", "intent://x", "example.com", "")) {
            assertFalse(SheetLinks.canOpen(link), link)
        }
    }

    @Test
    fun aFileWinsOverALink() {
        val file = stored("Hero.pdf", CharacterSheetFile.Kind.Pdf)
        val sheet = sheetOf("https://example.com/hero", file)
        assertEquals(SheetState.Stored(file), sheet)
        assertEquals("Open Character Sheet", sheet.headerTitle)
    }

    @Test
    fun aFoundryExportIsSharedNotOpened() {
        val sheet = SheetState.Stored(stored("Hero.json", CharacterSheetFile.Kind.FoundryExport))
        assertEquals("Share Character Sheet", sheet.headerTitle)
        assertEquals("application/json", CharacterSheetText.mimeType(CharacterSheetFile.Kind.FoundryExport))
        assertEquals("application/pdf", CharacterSheetText.mimeType(CharacterSheetFile.Kind.Pdf))
    }

    @Test
    fun theCaptionSaysTheKindAndTheDayItWasAdded() {
        val file = stored("Hero.json", CharacterSheetFile.Kind.FoundryExport)
        assertEquals("Foundry export \u00B7 added Dec 7, 2026", CharacterSheetText.caption(file, day))
        assertEquals("PDF", CharacterSheetText.caption(stored("Hero.pdf", CharacterSheetFile.Kind.Pdf, null), day))
    }

    @Test
    fun theReplacementNamesWhatIsRemovedWithoutICloud() {
        val file = stored("Hero.pdf", CharacterSheetFile.Kind.Pdf)
        assertEquals("Hero.pdf (PDF \u00B7 added Dec 7, 2026) will be removed from the app.",
            CharacterSheetText.replacedFile(file, day))
    }

    @Test
    fun theDefaultDayIsTheLocalesOwn() {
        val caption = CharacterSheetText.caption(stored("Hero.pdf", CharacterSheetFile.Kind.Pdf))
        assertTrue(caption.startsWith("PDF \u00B7 added "), caption)
    }

    @Test
    fun theChangesAskInTheSwiftsWords() {
        assertEquals("Remove the Character Sheet?", SheetChange.Remove.title)
        assertEquals("Remove", SheetChange.Remove.button)
        val attach = SheetChange.Attach("Hero.pdf", ByteArray(1))
        assertEquals("Replace the Character Sheet?", attach.title)
        assertEquals("Replace", attach.button)
    }

    @Test
    fun aFailureNamesTheOperationAndWhatWentWrong() {
        assertEquals(
            "Reading the character sheet Hero.pdf failed: the file couldn't be opened",
            PageFailure.SheetUnreadable.error("Hero.pdf").message
        )
        assertEquals(
            "Saving the portrait for 123456-2001 failed: the file isn't an image",
            PageFailure.NotAnImage.error("123456-2001").message
        )
        assertEquals(
            "Reading the portrait failed: the picture couldn't be opened", PageFailure.PictureUnreadable.error().message
        )
        assertEquals(
            "Reading the file Big.pdf failed: it is too large to keep", PageFailure.TooLarge.error("Big.pdf").message
        )
    }
}

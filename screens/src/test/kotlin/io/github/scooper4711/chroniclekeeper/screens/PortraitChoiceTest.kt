package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.screens.PortraitChoice.ChooseFile
import io.github.scooper4711.chroniclekeeper.screens.PortraitChoice.ChoosePhoto
import io.github.scooper4711.chroniclekeeper.screens.PortraitChoice.PasteImage
import io.github.scooper4711.chroniclekeeper.screens.PortraitChoice.Remove
import io.github.scooper4711.chroniclekeeper.screens.PortraitChoice.UseDemiplane
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The portrait's menu, the reputation grid's columns and the top bar's title. */
class PortraitChoiceTest {
    @Test
    fun theMenuAlwaysOffersPhotosAndFiles() {
        val menu = PortraitChoice.menu(hasClipboardImage = false, hasDemiplaneSheet = false, hasPortrait = false)
        assertEquals(listOf(ChoosePhoto, ChooseFile), menu)
    }

    @Test
    fun pasteComesFirstAndOnlyWithAnImageOnTheClipboard() {
        assertEquals(
            listOf(PasteImage, ChoosePhoto, ChooseFile),
            PortraitChoice.menu(hasClipboardImage = true, hasDemiplaneSheet = false, hasPortrait = false)
        )
    }

    @Test
    fun demiplaneComesAfterPasteAndOnlyWithASheetThere() {
        assertEquals(
            listOf(PasteImage, UseDemiplane, ChoosePhoto, ChooseFile, Remove),
            PortraitChoice.menu(hasClipboardImage = true, hasDemiplaneSheet = true, hasPortrait = true)
        )
    }

    @Test
    fun removeComesLastAndOnlyWithAPicture() {
        assertEquals(
            listOf(ChoosePhoto, ChooseFile, Remove),
            PortraitChoice.menu(hasClipboardImage = false, hasDemiplaneSheet = false, hasPortrait = true)
        )
        assertEquals(
            listOf(PasteImage, ChoosePhoto, ChooseFile, Remove),
            PortraitChoice.menu(hasClipboardImage = true, hasDemiplaneSheet = false, hasPortrait = true)
        )
    }

    @Test
    fun threeTilesFitAcrossAPhoneAndTheGridWrapsFromThere() {
        assertEquals(3, ReputationState.columns(312))
        assertEquals(2, ReputationState.columns(311))
        assertEquals(1, ReputationState.columns(96))
        assertEquals(1, ReputationState.columns(0))
        assertEquals(7, ReputationState.columns(800))
    }

    @Test
    fun onlyTheDetailOverTheListShowsTheCharactersNameInTheTopBar() {
        assertTrue(BrowserLayout.Detail.showsCharacterName)
        assertFalse(BrowserLayout.List.showsCharacterName)
        assertFalse(BrowserLayout.SideBySide.showsCharacterName)
    }
}

package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals

/** Where the browser's list and detail go, by the window's width and what the detail shows. */
class BrowserLayoutTest {
    private val character = DetailState.Character("123456-2001")
    private val empty = DetailState.Empty(BrowserText.PICK_A_CHARACTER)

    @Test
    fun aMediumWindowShowsBothColumnsWhateverTheDetail() {
        assertEquals(BrowserLayout.SideBySide, BrowserLayout.of(BrowserLayout.TWO_COLUMNS_WIDTH, character))
        assertEquals(BrowserLayout.SideBySide, BrowserLayout.of(BrowserLayout.TWO_COLUMNS_WIDTH, empty))
        assertEquals(BrowserLayout.SideBySide, BrowserLayout.of(840, empty))
    }

    @Test
    fun aPhoneShowsTheCharacterOverTheList() {
        assertEquals(BrowserLayout.Detail, BrowserLayout.of(BrowserLayout.TWO_COLUMNS_WIDTH - 1, character))
    }

    @Test
    fun aPhoneWithNoCharacterShowsTheList() {
        assertEquals(BrowserLayout.List, BrowserLayout.of(360, empty))
        assertEquals(BrowserLayout.List, BrowserLayout.of(360, DetailState.Empty(BrowserText.NO_CHARACTERS)))
    }

    @Test
    fun theListKeepsItsWidthAtTheUsualFontSizes() {
        assertEquals(300, BrowserLayout.listWidth(600, 1f))
        assertEquals(300, BrowserLayout.listWidth(1280, 1.3f))
    }

    @Test
    fun theListIsWiderAtTheLargestFontSizesButTakesNoMoreThanHalfTheWindow() {
        assertEquals(400, BrowserLayout.listWidth(1280, 1.5f))
        assertEquals(400, BrowserLayout.listWidth(800, 2f))
        assertEquals(350, BrowserLayout.listWidth(700, 2f))
        assertEquals(300, BrowserLayout.listWidth(600, 2f))
    }
}

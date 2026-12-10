package io.github.scooper4711.chroniclekeeper.screens

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What Back does and what the top bar says while a session's page is open. */
class BrowserBackTest {
    @Test
    fun backClosesTheSessionFirstWhereverTheCharacterShows() {
        for (layout in BrowserLayout.entries) {
            assertEquals(BackAction.CloseSession, layout.back(isSessionOpen = true), "$layout")
        }
    }

    @Test
    fun withNoSessionBackLeavesTheCharacterOnAPhoneAndDoesNothingElsewhere() {
        assertEquals(BackAction.ShowList, BrowserLayout.Detail.back(isSessionOpen = false))
        assertEquals(BackAction.None, BrowserLayout.SideBySide.back(isSessionOpen = false))
        assertEquals(BackAction.None, BrowserLayout.List.back(isSessionOpen = false))
    }

    @Test
    fun theTitleIsTheAdventureWhileASessionIsOpenElseTheCharactersNameOnAPhone() {
        assertEquals("Sample Adventure", BrowserLayout.SideBySide.title("Sample Hero", "Sample Adventure"))
        assertEquals("Sample Adventure", BrowserLayout.Detail.title("Sample Hero", "Sample Adventure"))
        assertEquals("Sample Hero", BrowserLayout.Detail.title("Sample Hero", null))
        assertNull(BrowserLayout.SideBySide.title("Sample Hero", null))
        assertNull(BrowserLayout.List.title(null, null))
    }
}

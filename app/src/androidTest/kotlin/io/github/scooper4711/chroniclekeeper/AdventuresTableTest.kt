package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.screens.AdventureSort
import io.github.scooper4711.chroniclekeeper.ui.ADVENTURES_SECTION
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.adventureRowTag
import io.github.scooper4711.chroniclekeeper.ui.adventureTitleTag
import io.github.scooper4711.chroniclekeeper.ui.sectionToggleTag
import io.github.scooper4711.chroniclekeeper.ui.sortTag
import io.github.scooper4711.chroniclekeeper.ui.trackButtonTag
import io.github.scooper4711.chroniclekeeper.ui.trackChoiceTag
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The adventures table on the demo account: a character's sessions as rows, the sort, the track menu and the badges.
 * Each test opens the page by tapping the character in the sidebar. The demo has no session with an estimated date, so
 * the date's explanation is proved by the JVM tests only.
 */
@RunWith(AndroidJUnit4::class)
class AdventuresTableTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val newest = "#6-20: The Severed Stars (7\u201310)"
    private val oldest = "#6-02: The Lantern Fair (1\u20134)"
    private val rows
        get() = requireNotNull(AppLaunch.app.appScreen.browser.characterPage.page.value)
            .adventures.rows(AdventureSort.Date)

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun open(name: String) {
        AppLaunch.launch(demo = true)
        compose.waitForText(name)
        compose.onNodeWithText(name).performClick()
        compose.waitForTag(CHARACTER_HEADING)
        compose.waitForTag(adventureRowTag(0))
    }

    private fun chooseSort(sort: AdventureSort) = compose.onNodeWithTag(sortTag(sort)).performScrollTo().performClick()

    private fun firstTitle() = compose.onNodeWithTag(adventureTitleTag(0)).performScrollTo()

    @Test
    fun aSessionsTitleShowsInItsRow() {
        open("Valeria Stonebrook")
        firstTitle().assertTextContains(newest, substring = true)
        compose.onNodeWithTag(adventureRowTag(0)).performScrollTo().assertTextContains("Scenario", substring = true)
    }

    @Test
    fun switchingTheSortChangesTheFirstRowAndSwitchingBackRestoresIt() {
        open("Valeria Stonebrook")
        chooseSort(AdventureSort.Level)
        firstTitle().assertTextContains(oldest, substring = true)
        chooseSort(AdventureSort.Date)
        firstTitle().assertTextContains(newest, substring = true)
    }

    @Test
    fun choosingATrackFromARowsMenuChangesItsTrackText() {
        open("Valeria Stonebrook")
        val before = rows.first().track.label
        compose.onNodeWithTag(trackButtonTag(0)).performScrollTo().assertTextContains(before)
        try {
            compose.onNodeWithTag(trackButtonTag(0)).performClick()
            compose.onNodeWithTag(trackChoiceTag(0, Track.Slow.displayName)).performClick()
            compose.waitUntil(TIMEOUT_MILLIS) { rows.first().track.label == "Slow \u2022" }
            compose.onNodeWithTag(trackButtonTag(0)).assertTextContains("Slow \u2022")
        } finally {
            compose.onNodeWithTag(trackButtonTag(0)).performClick()
            compose.onNodeWithTag(trackChoiceTag(0, "Work It Out")).performClick()
            compose.waitUntil(TIMEOUT_MILLIS) { rows.first().track.label == before }
        }
        assertEquals(before, rows.first().track.label)
    }

    @Test
    fun anUnreportedSessionHasItsBadgeAndItsCaption() {
        open("Pip Underbough")
        compose.onNodeWithTag(adventureRowTag(0)).performScrollTo()
            .assertTextContains("Unreported", substring = true)
            .assertTextContains("Not reported yet", substring = true)
    }

    @Test
    fun aRepeatHasItsBadge() {
        open("Pip Underbough")
        compose.onNodeWithTag(adventureRowTag(1)).performScrollTo().assertTextContains("Repeat", substring = true)
    }

    @Test
    fun theSectionFoldsAway() {
        open("Valeria Stonebrook")
        compose.onNodeWithTag(sectionToggleTag(ADVENTURES_SECTION)).performScrollTo().performClick()
        compose.onNodeWithTag(adventureRowTag(0)).assertDoesNotExist()
        compose.onNodeWithTag(sectionToggleTag(ADVENTURES_SECTION)).performClick()
        compose.onNodeWithTag(adventureRowTag(0)).performScrollTo()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}

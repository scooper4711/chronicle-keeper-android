package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.FINDER
import io.github.scooper4711.chroniclekeeper.ui.FINDER_DONE
import io.github.scooper4711.chroniclekeeper.ui.FINDER_NO_RESULTS
import io.github.scooper4711.chroniclekeeper.ui.FINDER_TEXT
import io.github.scooper4711.chroniclekeeper.ui.OPEN_FINDER
import io.github.scooper4711.chroniclekeeper.ui.OTHER_ADVENTURES
import io.github.scooper4711.chroniclekeeper.ui.finderCandidateTag
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * "Who can play...?" on the demo account: opened from the toolbar, a search by code, the characters who can play the
 * adventure picked, and the character a choice shows in the browser.
 */
@RunWith(AndroidJUnit4::class)
class AdventureFinderTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val morrow = "123456-2003"
    private val sidebar
        get() = AppLaunch.app.appScreen.browser.sidebar.value

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun openFinder() {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        compose.onNodeWithTag(OPEN_FINDER).performClick()
        compose.waitForTag(FINDER_TEXT)
    }

    private fun search(text: String) = compose.onNodeWithTag(FINDER_TEXT).performTextInput(text)

    @Test
    fun theToolbarOpensTheFinderAndDoneClosesIt() {
        openFinder()
        compose.onNodeWithTag(FINDER).assertIsDisplayed()
        compose.waitForText("#6-09: Tides of the Glass Sea")
        compose.onNodeWithTag(FINDER_DONE).performClick()
        compose.waitForNoTag(FINDER)
    }

    @Test
    fun aDemoAdventureIsFoundByItsCodeAndNothingElseMatches() {
        openFinder()
        search("6-09")
        compose.waitForText("#6-09: Tides of the Glass Sea")
        compose.onNodeWithText("#6-02: The Lantern Fair").assertDoesNotExist()
        compose.onNodeWithTag(FINDER_TEXT).performTextInput("9")
        compose.waitForTag(FINDER_NO_RESULTS)
    }

    @Test
    fun choosingAnAdventureListsWhoCanPlayItAndOtherAdventuresGoesBack() {
        openFinder()
        search("6-05")
        compose.waitForText("#6-05: Ashes Over Highhelm")
        compose.onNodeWithText("#6-05: Ashes Over Highhelm").performClick()
        compose.waitForTag(finderCandidateTag(morrow))
        compose.onNodeWithTag(finderCandidateTag("123456-2001")).assertIsDisplayed()
        compose.onNodeWithTag(OTHER_ADVENTURES).performClick()
        compose.waitForTag(FINDER_TEXT)
    }

    @Test
    fun choosingACandidateSelectsThatCharacterAndClosesTheFinder() {
        openFinder()
        search("6-05")
        compose.waitForText("#6-05: Ashes Over Highhelm")
        compose.onNodeWithText("#6-05: Ashes Over Highhelm").performClick()
        compose.waitForTag(finderCandidateTag(morrow))
        compose.onNodeWithTag(finderCandidateTag(morrow)).performClick()
        compose.waitForNoTag(FINDER)
        compose.waitForTag(CHARACTER_HEADING)
        compose.waitUntil(TIMEOUT_MILLIS) { sidebar.selected == morrow }
        assertEquals(morrow, sidebar.selected)
        compose.onNodeWithTag(CHARACTER_HEADING).assertIsDisplayed()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}

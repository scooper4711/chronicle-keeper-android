package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.BrowserLayout
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.DUPLICATE_BANNER
import io.github.scooper4711.chroniclekeeper.ui.REMOVE_REPLAY
import io.github.scooper4711.chroniclekeeper.ui.SESSION_DETAIL
import io.github.scooper4711.chroniclekeeper.ui.SESSION_HEADER
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import io.github.scooper4711.chroniclekeeper.ui.UNREPORTED_BANNER
import io.github.scooper4711.chroniclekeeper.ui.USE_REPLAY
import io.github.scooper4711.chroniclekeeper.ui.adventureRowTag
import io.github.scooper4711.chroniclekeeper.ui.adventureTitleTag
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A session's own page on the demo account: opened from a title in the adventures table, its header, its banners
 * and Back. Valeria's newest session has a title and a Game Master; Pip's has a repeat and a session paizo.com
 * doesn't list yet.
 */
@RunWith(AndroidJUnit4::class)
class SessionDetailTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val newest = "#6-20: The Severed Stars"

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun openCharacter(name: String) {
        AppLaunch.launch(demo = true)
        compose.waitForText(name)
        compose.onNodeWithText(name).performClick()
        compose.waitForTag(CHARACTER_HEADING)
        compose.waitForTag(adventureRowTag(0))
    }

    private fun openSession(position: Int) {
        compose.onNodeWithTag(adventureTitleTag(position)).performScrollTo().performClick()
        compose.waitForTag(SESSION_DETAIL)
    }

    private fun pressSystemBack(scenario: ActivityScenario<MainActivity>) =
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    /**
     * Some text inside the part tagged `tag`. The part holds several nodes (buttons, a menu), so it isn't one node for
     * TalkBack, and its texts are found among its descendants.
     */
    private fun assertShows(tag: String, text: String) {
        val inside: SemanticsMatcher = hasText(text, substring = true) and hasAnyAncestor(hasTestTag(tag))
        // A text may show twice in a part (the Replay badge and "Replay of ..." under the title): one is enough.
        compose.onAllNodes(inside, useUnmergedTree = true).onFirst().assertExists()
    }

    @Test
    fun aTitleOpensTheSessionWithItsTitleItsCharacterAndTheBarsTitle() {
        openCharacter("Valeria Stonebrook")
        openSession(0)
        assertShows(SESSION_HEADER, newest)
        assertShows(SESSION_HEADER, "To: Valeria Stonebrook")
        // The top bar says the adventure's title without its levels, which the header adds.
        compose.onNodeWithText(newest).assertIsDisplayed()
    }

    @Test
    fun theBarsBackArrowReturnsToTheCharactersPage() {
        openCharacter("Valeria Stonebrook")
        openSession(0)
        compose.onNodeWithContentDescription(AppLaunch.text(R.string.back)).performClick()
        compose.waitForNoTag(SESSION_DETAIL)
        compose.waitForTag(CHARACTER_HEADING)
        compose.onNodeWithTag(adventureRowTag(0)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theSystemBackReturnsToTheCharactersPageAndOnAPhoneAgainToTheList() {
        AppLaunch.launch(demo = true).use { scenario ->
            compose.waitForText("Valeria Stonebrook")
            compose.onNodeWithText("Valeria Stonebrook").performClick()
            compose.waitForTag(adventureRowTag(0))
            openSession(0)
            pressSystemBack(scenario)
            compose.waitForNoTag(SESSION_DETAIL)
            compose.waitForTag(CHARACTER_HEADING)
            val isPhone = AppLaunch.app.resources.configuration.screenWidthDp < BrowserLayout.TWO_COLUMNS_WIDTH
            assumeTrue("Only a phone shows the detail over the list", isPhone)
            pressSystemBack(scenario)
            compose.waitForNoTag(CHARACTER_HEADING)
            compose.onNodeWithTag(SIDEBAR).assertIsDisplayed()
        }
    }

    @Test
    fun aRepeatHasItsBannerAndMarkingAReplayUsedChangesItsBadgeToReplay() {
        openCharacter("Pip Underbough")
        openSession(1)
        compose.onNodeWithTag(DUPLICATE_BANNER).assertIsDisplayed()
        compose.onNodeWithTag(USE_REPLAY).performScrollTo().performClick()
        try {
            compose.waitForTag(REMOVE_REPLAY)
            compose.onNodeWithContentDescription(AppLaunch.text(R.string.back)).performClick()
            compose.waitForTag(adventureRowTag(1))
            compose.onNodeWithTag(adventureRowTag(1)).performScrollTo()
            assertShows(adventureRowTag(1), "Replay")
            openSession(1)
        } finally {
            // Undo the Replay from wherever the test stopped, so a failure above shows as itself.
            if (compose.onAllNodesWithTag(SESSION_DETAIL).fetchSemanticsNodes().isEmpty()) openSession(1)
            compose.waitForTag(REMOVE_REPLAY)
            compose.onNodeWithTag(REMOVE_REPLAY).performScrollTo().performClick()
            compose.waitForTag(USE_REPLAY)
        }
    }

    @Test
    fun anUnreportedSessionHasItsBanner() {
        openCharacter("Pip Underbough")
        openSession(0)
        compose.onNodeWithTag(UNREPORTED_BANNER).assertIsDisplayed()
    }
}

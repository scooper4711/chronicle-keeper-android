package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.screens.BrowserLayout
import io.github.scooper4711.chroniclekeeper.screens.PlayedAsState
import io.github.scooper4711.chroniclekeeper.screens.SessionFactKind
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_NUMBER
import io.github.scooper4711.chroniclekeeper.ui.CHRONICLE_NUMBER_REFUSED
import io.github.scooper4711.chroniclekeeper.ui.CREDIT_TIMING
import io.github.scooper4711.chroniclekeeper.ui.DUPLICATE_BANNER
import io.github.scooper4711.chroniclekeeper.ui.PLAYED_AS
import io.github.scooper4711.chroniclekeeper.ui.REMOVE_REPLAY
import io.github.scooper4711.chroniclekeeper.ui.SESSION_DETAIL
import io.github.scooper4711.chroniclekeeper.ui.SESSION_HEADER
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import io.github.scooper4711.chroniclekeeper.ui.UNREPORTED_BANNER
import io.github.scooper4711.chroniclekeeper.ui.USE_REPLAY
import io.github.scooper4711.chroniclekeeper.ui.adventureRowTag
import io.github.scooper4711.chroniclekeeper.ui.adventureTitleTag
import io.github.scooper4711.chroniclekeeper.ui.creditTimingChoiceTag
import io.github.scooper4711.chroniclekeeper.ui.playedAsChoiceTag
import io.github.scooper4711.chroniclekeeper.ui.sessionFactTag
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

    /**
     * Valeria's newest session but one was played, not GM credit, at 1st level: a pregen's Chronicle applies at once,
     * and the level line says so (R2.13).
     */
    @Test
    fun choosingAPregenFromPlayedAsChangesTheMenuAndTheLevelNote() {
        openCharacter("Valeria Stonebrook")
        openSession(1)
        compose.onNodeWithTag(PLAYED_AS).performScrollTo().assertTextContains("This character")
        try {
            choose("A Level 5 Pregen")
            compose.waitUntil(TIMEOUT_MILLIS) { shows(PLAYED_AS, "A level 5 pregen") }
            assertShows(sessionFactTag(SessionFactKind.Level), "Played as a level 5 pregen")
        } finally {
            choose(PlayedAsState.THIS_CHARACTER)
            compose.waitUntil(TIMEOUT_MILLIS) { shows(PLAYED_AS, "This character") }
        }
    }

    /**
     * Morrow's GM credit for a 3rd- to 6th-level adventure was given at 1st level and applied at once: "Applies"
     * holds it until level 3, and back (R2.13).
     */
    @Test
    fun holdingAGmCreditFromAppliesChangesTheMenuAndTheLevel() {
        openCharacter("Morrow Ashgrove")
        compose.onAllNodesWithText("The Gilded Cage", substring = true).onFirst().performScrollTo().performClick()
        compose.waitForTag(SESSION_DETAIL)
        compose.onNodeWithTag(CREDIT_TIMING).performScrollTo().assertTextContains("Now, at level 1")
        try {
            choose(CREDIT_TIMING, creditTimingChoiceTag(CreditTiming.Held))
            compose.waitUntil(TIMEOUT_MILLIS) { shows(CREDIT_TIMING, "Held until level 3") }
            assertShows(sessionFactTag(SessionFactKind.Level), "Waits for level 3")
        } finally {
            choose(CREDIT_TIMING, creditTimingChoiceTag(CreditTiming.AtOnce))
            compose.waitUntil(TIMEOUT_MILLIS) { shows(CREDIT_TIMING, "Now, at level 1") }
        }
    }

    /**
     * Morrow's own session for a 2nd- to 5th-level adventure was held at 1st level: "When Played" lets it count there,
     * and the page says so in words (R2.13).
     */
    @Test
    fun lettingAHeldSessionCountWhenPlayedIsSaidInWords() {
        openCharacter("Morrow Ashgrove")
        compose.onAllNodesWithText("Salt and Silence", substring = true).onFirst().performScrollTo().performClick()
        compose.waitForTag(SESSION_DETAIL)
        compose.onNodeWithTag(CREDIT_TIMING).performScrollTo().assertTextContains("Held until level 2")
        try {
            choose(CREDIT_TIMING, creditTimingChoiceTag(CreditTiming.WhenPlayed))
            compose.waitUntil(TIMEOUT_MILLIS) { shows(CREDIT_TIMING, "When played") }
            assertShows(sessionFactTag(SessionFactKind.Level), "Counted at level 1, below this adventure's levels")
        } finally {
            choose(CREDIT_TIMING, creditTimingChoiceTag(CreditTiming.Held))
            compose.waitUntil(TIMEOUT_MILLIS) { shows(CREDIT_TIMING, "Held until level 2") }
        }
    }

    /**
     * Valeria's first session: what can't be a number is refused in words, a typed one shows in the table, kept by
     * going back without Done, and the emptied field counts again.
     */
    @Test
    fun aTypedChronicleNumberShowsInTheTableAndEmptyingItCountsAgain() {
        openCharacter("Valeria Stonebrook")
        openSession(FIRST_SESSION)
        assertShows(sessionFactTag(SessionFactKind.ChronicleNumber), "Counted by the app.")
        val field = compose.onNodeWithTag(CHRONICLE_NUMBER)
        field.performScrollTo().performTextReplacement("0")
        field.performImeAction()
        compose.waitForTag(CHRONICLE_NUMBER_REFUSED)
        assertShows(sessionFactTag(SessionFactKind.ChronicleNumber), "Counted by the app.")
        try {
            field.performTextReplacement("47")
            compose.onNodeWithContentDescription(AppLaunch.text(R.string.back)).performClick()
            compose.waitForTag(adventureRowTag(FIRST_SESSION))
            val number = hasText("Chronicle 47", substring = true) or hasContentDescription("Chronicle number 47")
            compose.waitUntil(TIMEOUT_MILLIS) {
                compose.onAllNodes(number, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } finally {
            if (compose.onAllNodesWithTag(SESSION_DETAIL).fetchSemanticsNodes().isEmpty()) openSession(FIRST_SESSION)
            field.performScrollTo().performTextReplacement("")
            field.performImeAction()
            compose.waitUntil(TIMEOUT_MILLIS) {
                compose.onAllNodes(hasText("Counted by the app.", substring = true)).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    private fun choose(choice: String) = choose(PLAYED_AS, playedAsChoiceTag(choice))

    /** Opens the menu and picks a choice once the popup has come in: tapped while it animates, a tap misses (#109). */
    private fun choose(menu: String, choiceTag: String) {
        compose.onNodeWithTag(menu).performScrollTo().performClick()
        val item = compose.onNodeWithTag(choiceTag)
        compose.waitUntil(TIMEOUT_MILLIS) { runCatching { item.assertIsDisplayed() }.isSuccess }
        item.performClick()
    }

    private fun shows(tag: String, text: String): Boolean =
        compose.onAllNodes(hasText(text) and hasTestTag(tag), useUnmergedTree = false).fetchSemanticsNodes()
            .isNotEmpty()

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

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L

        /** The position of Valeria's first session, the last of her seven. */
        const val FIRST_SESSION = 6
    }
}

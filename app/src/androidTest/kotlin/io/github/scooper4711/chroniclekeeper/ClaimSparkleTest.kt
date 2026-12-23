package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.AdventureSort
import io.github.scooper4711.chroniclekeeper.screens.ClaimText
import io.github.scooper4711.chroniclekeeper.screens.SessionFactKind
import io.github.scooper4711.chroniclekeeper.ui.BOONS_CLAIM
import io.github.scooper4711.chroniclekeeper.ui.BOONS_SECTION
import io.github.scooper4711.chroniclekeeper.ui.BOONS_SPARKLE
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.CLAIM_POPUP
import io.github.scooper4711.chroniclekeeper.ui.SESSION_CLAIM
import io.github.scooper4711.chroniclekeeper.ui.SESSION_DETAIL
import io.github.scooper4711.chroniclekeeper.ui.claimButtonTag
import io.github.scooper4711.chroniclekeeper.ui.claimRowTag
import io.github.scooper4711.chroniclekeeper.ui.factionSparkleTag
import io.github.scooper4711.chroniclekeeper.ui.sectionToggleTag
import io.github.scooper4711.chroniclekeeper.ui.sessionFactTag
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The free rewards waiting to be claimed, on the demo account: Valeria earned two boons by playing adventures and a
 * game reward by her reputation with the Horizon Hunters, Captain Oreth Vane has nothing. None of the tests presses
 * "Claim on paizo.com", which would open a browser on paizo.com.
 */
@RunWith(AndroidJUnit4::class)
class ClaimSparkleTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val oreth = "123456-702"
    private val faction = "Horizon Hunters"

    private val page
        get() = requireNotNull(AppLaunch.app.appScreen.browser.characterPage.page.value)

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun open(characterId: String) {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        AppLaunch.app.appScreen.browser.select(characterId)
        compose.waitForTag(CHARACTER_HEADING)
    }

    /** Some text inside the part tagged `tag`, whose texts the merged tree hides. */
    private fun assertShows(tag: String, text: String) {
        compose.onNode(
            hasText(text, substring = true) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun theTileOfTheFactionThatEarnedARewardHasASparkleThatSaysWhichToTalkBack() {
        open(valeria)
        compose.waitForTag(factionSparkleTag(faction))
        val summary = ClaimText.summary(ClaimText.forFaction(page.claimable, faction))
        compose.onNodeWithTag(factionSparkleTag(faction)).performScrollTo().assertIsDisplayed()
        compose.onNode(hasTestTag(factionSparkleTag(faction)) and hasContentDescription(summary)).assertExists()
        compose.onNodeWithTag(factionSparkleTag("Envoy's Alliance")).assertDoesNotExist()
    }

    @Test
    fun aTapOnTheSparkleShowsTheListWithTheWayToPaizoCom() {
        open(valeria)
        compose.waitForTag(factionSparkleTag(faction))
        compose.onNodeWithTag(factionSparkleTag(faction)).performScrollTo().performClick()
        compose.waitForTag(claimButtonTag(CLAIM_POPUP))
        assertShows(claimRowTag(CLAIM_POPUP, 0), "Rugged Mentor (Horizon Hunters)")
        assertShows(CLAIM_POPUP, ClaimText.CLAIM_BUTTON)
        assertShows(CLAIM_POPUP, ClaimText.HOW_TO_CLAIM)
        compose.onNodeWithText("Done").performClick()
        compose.waitForNoTag(claimButtonTag(CLAIM_POPUP))
    }

    @Test
    fun theBoonsSectionListsWhatIsReadyToClaimAndItsSparkleStaysWhileFolded() {
        open(valeria)
        compose.waitForText("Ready to Claim (3)")
        compose.onNodeWithTag(claimButtonTag(BOONS_CLAIM)).performScrollTo().assertIsDisplayed()
        assertShows(claimRowTag(BOONS_CLAIM, 0), "Boon A or Boon B")
        compose.onNodeWithTag(sectionToggleTag(BOONS_SECTION)).performScrollTo().performClick()
        compose.onAllNodesWithText("Ready to Claim (3)").assertCountEquals(0)
        compose.onNodeWithTag(BOONS_SPARKLE).assertIsDisplayed()
    }

    @Test
    fun aCharacterWithNothingToClaimHasNoSparkleAndNoReadyToClaim() {
        open(oreth)
        compose.waitForTag(sectionToggleTag(BOONS_SECTION))
        compose.onNodeWithTag(BOONS_SPARKLE).assertDoesNotExist()
        compose.onAllNodesWithText(ClaimText.READY_TO_CLAIM, substring = true).assertCountEquals(0)
    }

    @Test
    fun aSessionThatEarnedARewardListsItUnderReadyToClaim() {
        open(valeria)
        val earner = page.adventures.rows(AdventureSort.Date).first { it.claimable.isNotEmpty() }
        AppLaunch.app.appScreen.browser.characterPage.openSession(earner.sessionId)
        compose.waitForTag(SESSION_DETAIL)
        compose.onNodeWithTag(sessionFactTag(SessionFactKind.ReadyToClaim)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(claimButtonTag(SESSION_CLAIM)).performScrollTo().assertIsDisplayed()
    }
}

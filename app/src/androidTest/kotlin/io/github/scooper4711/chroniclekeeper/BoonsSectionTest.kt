package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.BoonStatus
import io.github.scooper4711.chroniclekeeper.ui.BOONS_SECTION
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.NO_BOONS
import io.github.scooper4711.chroniclekeeper.ui.boonOpenTag
import io.github.scooper4711.chroniclekeeper.ui.boonPrintTag
import io.github.scooper4711.chroniclekeeper.ui.boonRowTag
import io.github.scooper4711.chroniclekeeper.ui.boonShareTag
import io.github.scooper4711.chroniclekeeper.ui.sectionToggleTag
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The boons section on the demo account: a character's boons with the state of each PDF, and a saved PDF in the
 * viewer. Valeria has two boons whose PDFs the demo saves; Zix-7's one is "not available yet"; Morrow has none. Each
 * test selects the character through the browser's screen, as a tap on the sidebar would.
 */
@RunWith(AndroidJUnit4::class)
class BoonsSectionTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val valeria = "123456-2001"
    private val morrow = "123456-2003"
    private val zix = "123456-701"

    private val boons
        get() = requireNotNull(AppLaunch.app.appScreen.browser.characterPage.page.value).boons

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun open(characterId: String) {
        AppLaunch.launch(demo = true)
        compose.waitForText("Valeria Stonebrook")
        AppLaunch.app.appScreen.browser.select(characterId)
        compose.waitForTag(CHARACTER_HEADING)
    }

    /** Some text inside the boon's row, which holds several buttons and so is not one node. */
    private fun assertRowShows(position: Int, text: String) {
        compose.onNode(
            hasText(text, substring = true) and hasAnyAncestor(hasTestTag(boonRowTag(position))),
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun aCharactersBoonsShowWithTheirNamesAndTheButtonsOfASavedPdf() {
        open(valeria)
        compose.waitForTag(boonOpenTag(0))
        compose.onNodeWithTag(boonRowTag(0)).performScrollTo()
        assertRowShows(0, "Wayfinder")
        assertRowShows(1, "Skillful Mentor")
        for (tag in listOf(boonOpenTag(0), boonShareTag(0), boonPrintTag(0))) {
            compose.onNodeWithTag(tag).assertIsDisplayed()
        }
    }

    @Test
    fun aBoonPaizoComWillNotHandOverSaysItIsNotAvailableYet() {
        open(zix)
        compose.waitForText("Not available yet")
        assertRowShows(0, "Drift Beacon")
        assertRowShows(0, "Used for Holo-Skin Drone")
        compose.onNodeWithTag(boonOpenTag(0)).assertDoesNotExist()
    }

    @Test
    fun aSavedBoonOpensInTheViewerWithItsOwnActions() {
        open(valeria)
        compose.waitForTag(boonOpenTag(0))
        val saved = boons.rows.first().status as BoonStatus.Saved
        compose.onNodeWithTag(boonOpenTag(0)).performScrollTo().performClick()
        compose.waitForText(saved.file.name)
        assertTrue(saved.file.exists())
        // The viewer's own Print shows beside the page's: two buttons of that name, one in each window.
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodesWithText("Print").fetchSemanticsNodes().size > 1 }
    }

    @Test
    fun aCharacterWithoutBoonsSaysSo() {
        open(morrow)
        compose.onNodeWithTag(NO_BOONS).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theSectionFoldsAway() {
        open(valeria)
        compose.waitForTag(boonRowTag(0))
        compose.onNodeWithTag(sectionToggleTag(BOONS_SECTION)).performScrollTo().performClick()
        compose.onNodeWithTag(boonRowTag(0)).assertDoesNotExist()
        compose.onNodeWithTag(sectionToggleTag(BOONS_SECTION)).performClick()
        compose.onNodeWithTag(boonRowTag(0)).performScrollTo()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}

package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.SheetLinks
import io.github.scooper4711.chroniclekeeper.screens.SheetState
import io.github.scooper4711.chroniclekeeper.ui.CANT_OPEN_LINK
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_SHEET_LINK
import io.github.scooper4711.chroniclekeeper.ui.NOTES
import io.github.scooper4711.chroniclekeeper.ui.PORTRAIT_BUTTON
import io.github.scooper4711.chroniclekeeper.ui.REPUTATION_FOLDED_TAG
import io.github.scooper4711.chroniclekeeper.ui.REPUTATION_SECTION
import io.github.scooper4711.chroniclekeeper.ui.SETTINGS_SECTION
import io.github.scooper4711.chroniclekeeper.ui.SHEET_MENU
import io.github.scooper4711.chroniclekeeper.ui.STARTING_LEVEL
import io.github.scooper4711.chroniclekeeper.ui.choiceTag
import io.github.scooper4711.chroniclekeeper.ui.UNREPORTED_TOTALS
import io.github.scooper4711.chroniclekeeper.ui.reputationTileTag
import io.github.scooper4711.chroniclekeeper.ui.sectionToggleTag
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A character's page on the demo account: its header, a reputation tile, the settings section and the character
 * sheet's row. Each test opens the page by tapping the character in the sidebar, as a user does.
 */
@RunWith(AndroidJUnit4::class)
class CharacterPageTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val roster = AppLaunch.demoRoster
    private val valeria = roster.characters.first { it.id == "123456-2001" }
    private val pip = roster.characters.first { it.id == "123456-2002" }
    private val heroLink = "https://example.com/hero"
    private val page
        get() = AppLaunch.app.appScreen.browser.characterPage.page.value

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun open(name: String): ActivityScenario<MainActivity> {
        val window = AppLaunch.launch(demo = true)
        compose.waitForText(name)
        compose.onNodeWithText(name).performClick()
        compose.waitForTag(CHARACTER_HEADING)
        return window
    }

    @Test
    fun theHeaderShowsTheNameAndTheCampaignAndNumber() {
        open(valeria.name)
        compose.onNodeWithTag(CHARACTER_HEADING)
            .assertTextContains(valeria.name, substring = true)
            .assertTextContains("Pathfinder Society (2nd Edition) \u00B7 123456-2001", substring = true)
    }

    @Test
    fun aReputationTileShowsItsNumberItsNameAndItsStatus() {
        open(valeria.name)
        val tile = compose.onNodeWithTag(reputationTileTag("Envoy's Alliance")).performScrollTo()
        tile.assertTextContains("14", substring = true)
        tile.assertTextContains("Envoy's Alliance", substring = true)
        tile.assertTextContains("Ignored", substring = true)
    }

    @Test
    fun theReputationSectionFoldsToOneLineOfFactionCodes() {
        open(valeria.name)
        val toggle = compose.onNodeWithTag(sectionToggleTag(REPUTATION_SECTION)).performScrollTo()
        toggle.performClick()
        compose.onNodeWithTag(reputationTileTag("Envoy's Alliance")).assertDoesNotExist()
        compose.onNodeWithTag(REPUTATION_FOLDED_TAG).performScrollTo()
            .assertTextContains("EA 14 \u00B7 HH 22 \u00B7 Fame 41")
            .assert(hasContentDescription("Envoy's Alliance 14, Horizon Hunters 22, Fame 41"))
        toggle.performClick()
        compose.onNodeWithTag(REPUTATION_FOLDED_TAG).assertDoesNotExist()
        compose.onNodeWithTag(reputationTileTag("Envoy's Alliance")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theSettingsSectionOpensAndCloses() {
        open(valeria.name)
        compose.onNodeWithTag(NOTES).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(sectionToggleTag(SETTINGS_SECTION)).performScrollTo().performClick()
        compose.onNodeWithTag(NOTES).assertDoesNotExist()
        compose.onNodeWithTag(sectionToggleTag(SETTINGS_SECTION)).performClick()
        compose.onNodeWithTag(NOTES).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun choosingStartingLevelThreeChangesTheLevelLine() {
        open(valeria.name)
        val before = requireNotNull(page).levelText
        compose.onNodeWithTag(STARTING_LEVEL).performScrollTo().performClick()
        // Its tag, not "Level 3": the ledger's group titles say "Level 3" too.
        val levelThree = requireNotNull(page).settings.startingLevels.indexOf(3)
        compose.onNodeWithTag(choiceTag(STARTING_LEVEL, levelThree)).performClick()
        compose.waitUntil(TIMEOUT_MILLIS) { page?.settings?.startingLevel == 3 }
        val after = requireNotNull(page).levelText
        assertNotEquals(before, after)
        compose.onNodeWithTag(CHARACTER_HEADING).assertTextContains(after, substring = true)
    }

    /** Proves a link typed without Done is kept when the app goes to the background, where it can be swiped away. */
    @Test
    fun aLinkTypedIsKeptWhenTheAppGoesToTheBackground() {
        val window = open(valeria.name)
        compose.onNodeWithTag(CHARACTER_SHEET_LINK).performScrollTo().performTextInput(heroLink)
        window.moveToState(Lifecycle.State.CREATED)
        compose.waitUntil(TIMEOUT_MILLIS) { storedLink() == heroLink }
    }

    /** Proves an emptied link field doesn't take the stored link away in the background: a new one may be coming. */
    @Test
    fun aLinkEmptiedIsStillStoredAfterTheBackground() {
        val window = open(valeria.name)
        compose.onNodeWithTag(CHARACTER_SHEET_LINK).performScrollTo().performTextInput(heroLink)
        compose.onNodeWithTag(CHARACTER_SHEET_LINK).performImeAction()
        compose.waitUntil(TIMEOUT_MILLIS) { storedLink() == heroLink }
        compose.waitForTag(SHEET_MENU)
        compose.onNodeWithTag(SHEET_MENU).performScrollTo().performClick()
        waitUntilDisplayed(AppLaunch.text(R.string.edit_link))
        compose.onNodeWithText(AppLaunch.text(R.string.edit_link)).performClick()
        compose.waitForTag(CHARACTER_SHEET_LINK)
        compose.onNodeWithTag(CHARACTER_SHEET_LINK).performScrollTo().performTextClearance()
        window.moveToState(Lifecycle.State.CREATED)
        window.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertEquals(heroLink, storedLink())
    }

    @Test
    fun aFileLinkIsRefusedWithAWordOfExplanation() {
        open(valeria.name)
        compose.onNodeWithTag(CHARACTER_SHEET_LINK).performScrollTo()
            .performTextInput("file:///storage/emulated/0/Download/hero.json")
        compose.onNodeWithTag(CHARACTER_SHEET_LINK).performImeAction()
        compose.waitForTag(CANT_OPEN_LINK)
        compose.onNodeWithTag(CANT_OPEN_LINK).performScrollTo().assertTextContains(SheetLinks.CANT_OPEN)
    }

    @Test
    fun aCharacterWithUnreportedSessionsSaysSoUnderTheLevel() {
        open(pip.name)
        compose.onNodeWithTag(UNREPORTED_TOTALS).assertTextContains("Includes 1 session paizo.com doesn't have yet")
        assertEquals(pip.id, page?.id)
    }

    @Test
    fun theMenuOfAPortraitWithoutAPictureOffersPhotosAndFiles() {
        open(valeria.name)
        compose.onNodeWithTag(PORTRAIT_BUTTON).performScrollTo().performClick()
        // The menu is a popup that comes in with an animation: after other tests it wasn't always shown yet (#109).
        waitUntilDisplayed("Choose from Photos\u2026")
        compose.onNodeWithText("Choose from Files\u2026").assertIsDisplayed()
        compose.onNode(hasText("Remove Portrait")).assertDoesNotExist()
    }

    private fun storedLink() = (page?.sheet as? SheetState.Link)?.address

    private fun waitUntilDisplayed(text: String) = compose.waitUntil(TIMEOUT_MILLIS) {
        runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isSuccess
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}

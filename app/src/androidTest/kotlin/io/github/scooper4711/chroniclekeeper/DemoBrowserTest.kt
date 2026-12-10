package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.screens.BrowserLayout
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_HEADING
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app opened on the demo account with the intent extra: the sidebar, a character's detail, and Back. */
@RunWith(AndroidJUnit4::class)
class DemoBrowserTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val roster = AppLaunch.demoRoster
    private val campaign = roster.campaigns.first()
    private val character = roster.characters(campaign).first()

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    @Test
    fun theSidebarShowsEveryCampaignOfTheDemo() {
        AppLaunch.launch(demo = true).use {
            compose.waitForText(character.name)
            for (shown in roster.campaigns) {
                compose.onNodeWithTag(SIDEBAR).performScrollToNode(hasText(shown.displayName))
                compose.onNodeWithText(shown.displayName).assertIsDisplayed()
            }
        }
    }

    @Test
    fun tappingACharacterShowsItsDetail() {
        AppLaunch.launch(demo = true).use {
            openTheCharacter()
            compose.onNodeWithTag(CHARACTER_HEADING).assert(hasText(character.name, substring = true))
        }
    }

    @Test
    fun backReturnsToTheListOnAPhone() {
        val width = AppLaunch.app.resources.configuration.screenWidthDp
        assumeTrue("Only a phone shows the detail over the list", width < BrowserLayout.TWO_COLUMNS_WIDTH)
        AppLaunch.launch(demo = true).use { scenario ->
            openTheCharacter()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.waitForNoTag(CHARACTER_HEADING)
            compose.onNodeWithTag(SIDEBAR).assertIsDisplayed()
        }
    }

    private fun openTheCharacter() {
        compose.waitForText(character.name)
        compose.onNodeWithText(character.name).performClick()
        compose.waitForTag(CHARACTER_HEADING)
    }
}

package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.text
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_MENU
import io.github.scooper4711.chroniclekeeper.ui.CHARACTER_SEARCH
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The character list's search and menu on the demo, whose choices are kept in memory only (R3.10). */
@RunWith(AndroidJUnit4::class)
class CharacterListTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val first = AppLaunch.demoRoster.characters.first()

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    @Test
    fun aSearchThatMatchesNoneOffersToShowEveryone() {
        AppLaunch.launch(demo = true).use {
            compose.waitForText(first.name)
            compose.onNodeWithTag(CHARACTER_SEARCH).performTextInput("nobody")
            compose.waitForText(text(R.string.no_matching_characters))
            compose.onNodeWithText(text(R.string.show_all_characters)).performClick()
            compose.waitForText(first.name)
        }
    }

    @Test
    fun aLevelLimitSaysSomeAreHiddenAndShowAllBringsThemBack() {
        AppLaunch.launch(demo = true).use {
            compose.waitForText(first.name)
            compose.onNodeWithTag(CHARACTER_MENU).performClick()
            compose.onNodeWithText("${text(R.string.to_level)}: ${text(R.string.any_level)}").performClick()
            compose.onNodeWithText("1").performClick()
            val note = text(R.string.some_characters_hidden)
            compose.onNodeWithTag(SIDEBAR).performScrollToNode(hasText(note))
            compose.onNodeWithText(text(R.string.show_all_characters)).performClick()
            compose.onNodeWithTag(SIDEBAR).performScrollToNode(hasText(first.name))
        }
    }
}

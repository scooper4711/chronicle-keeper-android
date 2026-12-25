package io.github.scooper4711.chroniclekeeper

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForNoTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForTag
import io.github.scooper4711.chroniclekeeper.AppLaunch.waitForText
import io.github.scooper4711.chroniclekeeper.levelnotice.DemoLevelNotice
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.ui.CREDIT_TIMING
import io.github.scooper4711.chroniclekeeper.ui.LEVEL_NOTICE
import io.github.scooper4711.chroniclekeeper.ui.LEVEL_NOTICE_DONE
import io.github.scooper4711.chroniclekeeper.ui.SESSION_DETAIL
import io.github.scooper4711.chroniclekeeper.ui.SIDEBAR
import io.github.scooper4711.chroniclekeeper.ui.creditTimingChoiceTag
import io.github.scooper4711.chroniclekeeper.ui.levelNoticeRowTag
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The notice about new levels on the demo account (#152): a row opens its session, and Back returns to the list. */
@RunWith(AndroidJUnit4::class)
class LevelNoticeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val row = levelNoticeRowTag(DemoLevelNotice.session.id)

    @After
    fun leaveTheDemo() = AppLaunch.reset()

    private fun openTheNotice() {
        AppLaunch.launch(demo = false)
        AppLaunch.app.appScreen.startDemoWithLevelNotice()
        compose.waitForTag(LEVEL_NOTICE)
        compose.onNode(hasTestTag(LEVEL_NOTICE) and hasScrollAction()).performScrollToNode(hasTestTag(row))
    }

    @Test
    fun aSessionThePlayerLetsCountLeavesTheListOnBack() {
        openTheNotice()
        compose.onNodeWithTag(row).performClick()
        compose.waitForTag(SESSION_DETAIL)
        compose.onNodeWithTag(CREDIT_TIMING).performScrollTo().performClick()
        compose.onNodeWithTag(creditTimingChoiceTag(CreditTiming.WhenPlayed)).performClick()
        AppLaunch.app.appScreen.browser.characterPage.closeSession()
        compose.waitForText("Nothing Left to Check")
        compose.waitForNoTag(row)
    }

    @Test
    fun doneShowsTheCharacters() {
        openTheNotice()
        compose.onNodeWithTag(LEVEL_NOTICE_DONE).assertIsDisplayed().performClick()
        compose.waitForTag(SIDEBAR)
        compose.waitForNoTag(LEVEL_NOTICE)
    }

    @Test
    fun theRowSaysWhatHappenedToTheSession() {
        openTheNotice()
        compose.onNode(hasTestTag(row) and hasText("Held until level 3")).assertIsDisplayed()
    }
}

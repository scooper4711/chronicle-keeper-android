package io.github.scooper4711.chroniclekeeper

import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort

/** What the app's instrumented tests share: launching the app, its one model, and waiting for the lane's work. */
object AppLaunch {
    /** The store's lane works off the main thread, so a screen's change can take this long to show. */
    private const val TIMEOUT_MILLIS = 10_000L

    val app: ChronicleKeeperApplication
        get() = ApplicationProvider.getApplicationContext()

    /** The demo account's roster, as the sidebar shows it. */
    val demoRoster: CharacterRoster
        get() = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }

    /** Starts the app's window, on the demo account when `demo` says so. */
    fun launch(demo: Boolean): ActivityScenario<MainActivity> = ActivityScenario.launch(
        Intent(app, MainActivity::class.java).putExtra(MainActivity.DEMO, demo)
    )

    /**
     * Puts the app's one model back as a test found it: the model lives as long as the process, which all the
     * tests share. The list's search, sort and filters go back too, so one test's choices can't hide another's
     * characters (the Swift's `-resetCharacterList`).
     */
    fun reset() {
        app.appScreen.browser.select(null)
        app.appScreen.browser.showAllCharacters()
        app.appScreen.browser.sortBy(CharacterSort.Number)
        app.appScreen.leaveDemo()
    }

    fun text(@StringRes id: Int): String = app.getString(id)

    fun ComposeTestRule.waitForText(text: String) =
        waitUntil(TIMEOUT_MILLIS) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    fun ComposeTestRule.waitForTag(tag: String) =
        waitUntil(TIMEOUT_MILLIS) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    fun ComposeTestRule.waitForNoTag(tag: String) =
        waitUntil(TIMEOUT_MILLIS) { onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
}

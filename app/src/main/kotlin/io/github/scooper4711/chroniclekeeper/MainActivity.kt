package io.github.scooper4711.chroniclekeeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.scooper4711.chroniclekeeper.screens.AppScreen
import io.github.scooper4711.chroniclekeeper.ui.ChronicleKeeperScreen
import io.github.scooper4711.chroniclekeeper.ui.ChronicleKeeperTheme
import io.github.scooper4711.chroniclekeeper.ui.ItemDataProvider

/** The app's one window (`ChronicleKeeperApp`'s `WindowGroup`), showing the app's screen for the whole run. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as ChronicleKeeperApplication
        val appScreen = app.appScreen
        // Once per run by itself, however often the activity is made again.
        appScreen.appeared()
        // The Swift's `-demo` launch argument, for tests: only when the activity is first made, not on a rotation, and
        // only in a debug build, as the launcher is exported and any app could start it with the extra.
        val asksForDemo = BuildConfig.DEBUG && intent.getBooleanExtra(DEMO, false)
        if (savedInstanceState == null) {
            val withNotice = intent.getBooleanExtra(LEVEL_NOTICE, false)
            if (asksForDemo) { if (withNotice) appScreen.startDemoWithLevelNotice() else appScreen.startDemo() }
        } else {
            restore(appScreen, savedInstanceState)
        }
        // Back in front: sheets may have come or gone while the app was away (`scenePhase`).
        lifecycle.addObserver(
            LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) appScreen.resumed() }
        )
        setContent {
            ChronicleKeeperTheme { ItemDataProvider { ChronicleKeeperScreen(appScreen) } }
        }
    }

    /** Keeps the selected character's number and whether the demo is shown, for when Android ends the process. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val browser = (application as ChronicleKeeperApplication).appScreen.browser
        // A character's number is no secret; nothing of the account goes into the saved state.
        outState.putString(KEPT_SELECTION, browser.sidebar.value.selected)
        outState.putBoolean(KEPT_DEMO, browser.isDemo.value)
    }

    /**
     * Shows again what was shown. After a rotation the app's screen is as it was, and selecting the same character
     * again changes nothing; after Android ended the process it is new: the demo starts again on the kept character,
     * and an account's browser is told the kept character.
     */
    private fun restore(appScreen: AppScreen, saved: Bundle) {
        val selected = saved.getString(KEPT_SELECTION)
        if (saved.getBoolean(KEPT_DEMO) && !appScreen.browser.isDemo.value) {
            appScreen.restoreDemo(selected)
        } else {
            appScreen.browser.select(selected)
        }
    }

    companion object {
        /** An intent extra (Boolean) that opens the app on the demo account. */
        const val DEMO = "io.github.scooper4711.chroniclekeeper.DEMO"

        /** With `DEMO`, an intent extra (Boolean) that shows the notice about new levels over it (#152). */
        const val LEVEL_NOTICE = "io.github.scooper4711.chroniclekeeper.LEVEL_NOTICE"

        private const val KEPT_SELECTION = "selected"
        private const val KEPT_DEMO = "demo"
    }
}

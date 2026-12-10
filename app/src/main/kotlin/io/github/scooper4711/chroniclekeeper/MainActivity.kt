package io.github.scooper4711.chroniclekeeper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.scooper4711.chroniclekeeper.ui.ChronicleKeeperScreen
import io.github.scooper4711.chroniclekeeper.ui.ChronicleKeeperTheme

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
        if (savedInstanceState == null && asksForDemo) appScreen.startDemo()
        // Back in front: sheets may have come or gone while the app was away (`scenePhase`).
        lifecycle.addObserver(
            LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) appScreen.resumed() }
        )
        setContent {
            ChronicleKeeperTheme { ChronicleKeeperScreen(appScreen, app.portraits) }
        }
    }

    companion object {
        /** An intent extra (Boolean) that opens the app on the demo account. */
        const val DEMO = "io.github.scooper4711.chroniclekeeper.DEMO"
    }
}

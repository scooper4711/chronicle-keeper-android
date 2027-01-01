package io.github.scooper4711.chroniclekeeper

import android.app.Application
import android.util.Log
import io.github.scooper4711.chroniclekeeper.device.card.TemporaryCards
import io.github.scooper4711.chroniclekeeper.device.notice.PreferenceLevelNoticeMark
import io.github.scooper4711.chroniclekeeper.screens.AppScreen
import io.github.scooper4711.chroniclekeeper.screens.PortraitPlaces
import io.github.scooper4711.chroniclekeeper.ui.PreferenceChoiceStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The app's composition root, once per process: the store's lane and the one `AppScreen` for the whole run.
 *
 * Here and not in a `ViewModel`, which dies with its activity: the app shows one model for its whole run, and it
 * must have one credential store for its life, as two on one Keystore alias would replace each other's key.
 */
class ChronicleKeeperApplication : Application() {
    lateinit var appScreen: AppScreen
        private set

    override fun onCreate() {
        super.onCreate()
        // The store's lane: one thing at a time, never the main thread (see the design's "The store's lane").
        val lane = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1) + laneFailures)
        // A card copy a killed run left behind goes first: signing out must leave no card on the device.
        val startedAt = System.currentTimeMillis()
        lane.launch { TemporaryCards.sweep(cacheDir, startedAt) }
        val sessions = SessionFactory(this, lane)
        val portraits = PortraitPlaces(
            SessionPlaces.portraits(filesDir), SessionPlaces.demoPortraits(cacheDir), sessions.demiplanePictures()
        )
        val listChoices = PreferenceChoiceStore(this)
        val mark = PreferenceLevelNoticeMark(this)
        appScreen = AppScreen(lane, sessions::make, portraits, mark, listChoices = listChoices)
    }

    private companion object {
        const val TAG = "ChronicleKeeper"

        /**
         * One failed action ends only itself: the app goes on, and so do the lane's other flows. Only the error's
         * class is logged, never its message or `toString`, which can print the fields of what failed.
         */
        val laneFailures = CoroutineExceptionHandler { _, error ->
            Log.e(TAG, "An action in the store's lane failed: ${error.javaClass.name}")
        }
    }
}

package io.github.scooper4711.chroniclekeeper

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.scooper4711.chroniclekeeper.screens.Folds
import io.github.scooper4711.chroniclekeeper.ui.PreferenceFolds
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The folds in the app's preferences: kept for the next launch, a file each, and a value of another type is open. */
@RunWith(AndroidJUnit4::class)
class PreferenceFoldsTest {
    private val app = AppLaunch.app

    @After
    fun forgetTheFolds() {
        for (file in listOf(PreferenceFolds.SECTIONS, PreferenceFolds.LEDGER)) {
            app.getSharedPreferences(file, 0).edit().clear().commit()
        }
    }

    @Test
    fun aFoldIsReadBackByTheNextStoreOfItsFile() {
        val key = Folds.sectionKey("boons")
        PreferenceFolds(app, PreferenceFolds.SECTIONS).setFolded(key, isFolded = true)
        assertTrue(PreferenceFolds(app, PreferenceFolds.SECTIONS).isFolded(key))
        assertFalse(PreferenceFolds(app, PreferenceFolds.LEDGER).isFolded(key))
    }

    @Test
    fun aValueOfAnotherTypeIsOpen() {
        val key = Folds.sectionKey("reputation")
        app.getSharedPreferences(PreferenceFolds.SECTIONS, 0).edit().putString(key, "true").commit()
        assertFalse(PreferenceFolds(app, PreferenceFolds.SECTIONS).isFolded(key))
    }
}

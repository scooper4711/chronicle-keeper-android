package io.github.scooper4711.chroniclekeeper.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import io.github.scooper4711.chroniclekeeper.screens.Folds

/** Where the page keeps its folds; null draws on the user's preferences. The browser gives the demo its own. */
val LocalFolds = compositionLocalOf<Folds?> { null }

/** The folds kept in `file`, or the demo's when the browser gives them. */
@Composable
fun rememberFolds(file: String): Folds {
    val given = LocalFolds.current
    val android = LocalContext.current
    return remember(android, given, file) { given ?: PreferenceFolds(android, file) }
}

/** Keeps folds in one of the app's own preferences files, under the Swift's keys (R5.13, #98). */
class PreferenceFolds(context: Context, file: String) : Folds {
    private val preferences = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    // A value kept as another type throws in getBoolean; such a fold reads as open.
    override fun isFolded(key: String): Boolean = runCatching { preferences.getBoolean(key, false) }.getOrDefault(false)

    override fun setFolded(key: String, isFolded: Boolean) {
        preferences.edit { putBoolean(key, isFolded) }
    }

    companion object {
        /** The ledger's groups, as released in 0.2.0. */
        const val LEDGER = "ledger-folds"

        /** The page's sections. */
        const val SECTIONS = "sections"
    }
}

package io.github.scooper4711.chroniclekeeper.device.notice

import android.content.Context
import io.github.scooper4711.chroniclekeeper.levelnotice.LevelNoticeMark

/** Remembers in the app's own preferences, on this device only, that the notice about new levels was shown (#152). */
class PreferenceLevelNoticeMark(context: Context) : LevelNoticeMark {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // A value kept as another type throws in getBoolean; the notice then comes once more, and sets it right.
    override val isSet: Boolean
        get() = runCatching { preferences.getBoolean(KEY, false) }.getOrDefault(false)

    override fun set() = preferences.edit().putBoolean(KEY, true).apply()

    companion object {
        const val FILE = "notices"

        /** The Apple app's key. */
        const val KEY = "sawLevelNotice"
    }
}

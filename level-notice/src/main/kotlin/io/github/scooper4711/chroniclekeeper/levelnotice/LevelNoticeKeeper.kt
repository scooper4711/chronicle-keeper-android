package io.github.scooper4711.chroniclekeeper.levelnotice

import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore

/** Where the device remembers that the notice was shown, or that there was nothing to show. */
interface LevelNoticeMark {
    val isSet: Boolean

    fun set()
}

/**
 * Decides whether the notice about new levels is due: once on each device, for a player whose account the app had
 * before it knew those levels.
 *
 * The Swift also asks for its sheet again when the system drops the request, and waits for another sheet to close and
 * for other devices' changes. Here the notice is a page of the app's own, which nothing drops, and nothing syncs.
 */
class LevelNoticeKeeper(
    private val mark: LevelNoticeMark,
    /** Whether this device had no account at launch: then nothing changed for the player. */
    private val isNewInstall: Boolean
) {
    /** Whether this device still has to look: false for good once the mark is set. */
    val isDue: Boolean
        get() = !mark.isSet

    /**
     * The notice to show for this account; null when none is due. Without the player's own settings, their choices are
     * missing from the comparison, so it waits for a launch that can read them. Called in the store's lane.
     */
    fun notice(store: CharacterStore): LevelNotice? {
        if (!isDue || !store.canSaveSettings.value || store.lastRefresh.value == null) return null
        val found = LevelNotice.of(store)
        if (!isNewInstall && !found.isEmpty) return found
        mark.set()
        return null
    }

    /** The notice is on the screen. Not sooner: what was only asked for may never come. */
    fun appeared() = mark.set()
}

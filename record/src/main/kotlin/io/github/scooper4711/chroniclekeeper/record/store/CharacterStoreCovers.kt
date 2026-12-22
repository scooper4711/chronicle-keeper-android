package io.github.scooper4711.chroniclekeeper.record.store

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.CoverFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.adventureEntry
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore.Companion.COVERS_PER_PASS
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

// The covers of the account's adventures, looked up and kept with the account. Not a file of the Swift's, whose
// CharacterStore.swift holds them: each published property is two flows here, so the store is split in three.

/**
 * Starts looking covers up, beginning with the adventures of the account that is already saved, and waits for
 * that pass.
 */
suspend fun CharacterStore.useCoverFinder(finder: CoverFinder) {
    coverFinder = finder
    startCoverPass()
    nameUnreportedSheets()
    waitForCovers()
}

/** Waits for the cover pass under way, if there is one. */
internal suspend fun CharacterStore.waitForCovers() {
    coverPass?.join()
}

/** Where the cover of a session's adventure is, as text, once it has been looked up. */
fun CharacterStore.cover(session: PlayedSession): String? = covers.value[session.adventureEntry.id]

/**
 * Looks up the cover of each adventure in the sessions that has none yet and saves them with the account, so
 * that showing one later asks nobody. A numbered adventure the catalog doesn't have is asked for again next time.
 * One pass runs at a time; adventures that are new while it runs wait for the next refresh.
 */
internal fun CharacterStore.startCoverPass() {
    val finder = coverFinder ?: return
    if (coverPass != null) return
    val adventures = adventuresWithoutCover().take(COVERS_PER_PASS)
    if (adventures.isEmpty()) return
    scope.launchKept({ coverPass = it }) {
        keep(finder.covers(adventures))
    }
}

/**
 * Adds the covers a pass found to the account as it is now, which loading it again during the pass may have
 * replaced, and saves them. A pass that signing out canceled keeps nothing.
 */
internal suspend fun CharacterStore.keep(found: Map<String, String>) {
    if (!currentCoroutineContext().isActive) return
    coverPass = null
    val current = snapshot
    if (found.isEmpty() || current == null) return
    val merged = current.copy(covers = current.covers + found)
    snapshot = merged
    attempt { repository.saveSnapshot(merged) }
}

internal fun CharacterStore.adventuresWithoutCover(): List<AdventureEntry> {
    val known = covers.value.keys.toMutableSet()
    return snapshot?.sessions.orEmpty().map { it.adventureEntry }.filter { known.add(it.id) }
}

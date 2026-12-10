package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.adventureEntry
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate

/**
 * A session whose character had already earned its adventure's Chronicle (R2.12): "Each character can only earn one
 * copy of a Chronicle for any single adventure" (Guide to Organized Play, "Replaying Adventures"), GM credit
 * included, whatever the adventure. paizo.com accepts the second copy anyway. It names the session that counts.
 */
data class DuplicateCredit(
    /** The session that earned the Chronicle first. */
    val earlierSessionID: String,
    /** When that session counts as played. */
    val earlierDate: SessionDate
)

/** A session that earned its adventure's Chronicle first, with the adventure's entry built once. */
private class FirstCopy(val progress: SessionProgress, val entry: AdventureEntry)

/** Finds a character's duplicate credits. */
internal object DuplicateCredits {
    /**
     * The sessions, oldest first, each later copy of an adventure marked with the first one, and as replayed when
     * `replays` says a Replay covers it. A dated session comes ahead of an undated one, which sorts as the oldest
     * only for want of a date.
     */
    fun mark(oldestFirst: List<SessionProgress>, replays: Map<String, Boolean> = emptyMap()): List<SessionProgress> {
        val dated = oldestFirst.indices.filter { oldestFirst[it].date.day != null }
        val undated = oldestFirst.indices.filter { oldestFirst[it].date.day == null }
        val marked = oldestFirst.toMutableList()
        val firsts = mutableListOf<FirstCopy>()
        for (index in dated + undated) {
            val progress = oldestFirst[index]
            val entry = progress.session.adventureEntry
            val earlier = firsts.firstOrNull { entry.isSameAdventure(it.entry) }?.progress
            if (earlier != null) {
                marked[index] = marked[index].copy(
                    duplicate = DuplicateCredit(earlierSessionID = earlier.id, earlierDate = earlier.date),
                    isReplayed = replays[progress.session.keyWithinCharacter] == true
                )
            } else {
                firsts.add(FirstCopy(progress, entry))
            }
        }
        return marked
    }
}

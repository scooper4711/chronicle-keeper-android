package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureTitle
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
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
        val firsts = mutableListOf<SessionProgress>()
        for (index in dated + undated) {
            val progress = oldestFirst[index]
            val earlier = firsts.firstOrNull { isSameAdventure(progress.session, it.session) }
            if (earlier != null) {
                marked[index] = marked[index].copy(
                    duplicate = DuplicateCredit(earlierSessionID = earlier.id, earlierDate = earlier.date),
                    isReplayed = replays[progress.session.keyWithinCharacter] == true
                )
            } else {
                firsts.add(progress)
            }
        }
        return marked
    }

    /**
     * The same code or name, as "Who can play…?" matches them. This is what the Swift's
     * `AdventureEntry.isSameAdventure(as:)` decides, worked out from the two sessions: the same campaign, then the
     * same code when both have one, otherwise the same name. `AdventureEntry` comes with the catalog package, and
     * this moves there then.
     */
    private fun isSameAdventure(first: PlayedSession, second: PlayedSession): Boolean {
        if (first.campaign != second.campaign) return false
        val code = AdventureClassifier.code(first.adventure).orEmpty()
        val otherCode = AdventureClassifier.code(second.adventure).orEmpty()
        if (code.isNotEmpty() && otherCode.isNotEmpty()) return code == otherCode
        return AdventureTitle.isSameKey(
            AdventureTitle.nameKey(first.adventure.title), AdventureTitle.nameKey(second.adventure.title)
        )
    }
}

package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.wealth.file
import io.github.scooper4711.chroniclekeeper.record.wealth.movePurchases
import io.github.scooper4711.chroniclekeeper.record.wealth.purchaseCount
import io.github.scooper4711.chroniclekeeper.record.wealth.reportedSessionKeys
import io.github.scooper4711.chroniclekeeper.record.wealth.takeSession

/**
 * A session whose number paizo.com writes with commas, and what the user kept for it in 0.1.2 and earlier, when that
 * number read as 0 and the data was filed under "event#0" (Apple #116).
 */
data class NumberedSession(
    /** Where the data is filed: "event#0". */
    val from: String,
    /** The session, with its number read in full. */
    val session: PlayedSession
)

/**
 * Finds the data a character filed under "event#0" that belongs to a session with a long number (Apple #116). Only
 * one clear case moves: the character lists no session at "event#0" any longer, exactly one of its sessions in that
 * event has a number of 1,000 or more, and nothing is filed under that session's own key yet.
 */
internal object NumberedSessions {
    /** Keys are put in order as UTF-16 text, where the Swift orders scalars: the same for these keys. */
    fun find(record: CharacterRecord): List<NumberedSession> = readAsZero(record).filter { numbered ->
        holds(numbered.from, record.settings) && !holds(numbered.session.keyWithinCharacter, record.settings)
    }

    /**
     * The first two conditions of `find`, which the roster alone answers: each session whose old key at 0 names it
     * and no other of the character's sessions. Not in the Swift, which has the three in one function: the PDF's
     * own rule (`CharacterStoreChronicles`) asks only these.
     */
    fun readAsZero(record: CharacterRecord): List<NumberedSession> {
        val sessions = record.sessions.map { it.session }.filter { it.isReported }
        val listed = sessions.map { it.keyWithinCharacter }.toSet()
        val candidates = sessions.filter { it.keyReadAsZero != null }.groupBy { it.keyReadAsZero.orEmpty() }
        return candidates.keys.sorted().mapNotNull { key ->
            val owners = candidates.getValue(key)
            if (owners.size == 1 && key !in listed) NumberedSession(key, owners.single()) else null
        }
    }

    /** Whether anything is filed under a key: a sheet, gold, income, a correction, a Replay or a purchase after it. */
    private fun holds(key: String, settings: CharacterSettings): Boolean =
        key in settings.reportedSessionKeys || settings.wealth.purchaseCount(key) > 0
}

/**
 * Files what was kept under "event#0" under the session whose long number read as 0, with the purchases bought or
 * sold after it: the Swift's `update` block in `fileUnderFullNumbers`. The correction leaves both its names
 * (`takeSession`) and is filed under both of the session's (`file`).
 */
fun CharacterSettings.filedUnderFullNumber(numbered: NumberedSession): CharacterSettings {
    val taken = takeSession(numbered.from)
    val filed = taken.transfer?.let { taken.settings.file(it, numbered.session) } ?: taken.settings
    return filed.copy(wealth = filed.wealth.movePurchases(numbered.from, numbered.session.keyWithinCharacter))
}

package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.wealth.reportedSessionKeys

/**
 * A session paizo.com moved to another of the user's characters, after a report for the wrong character was
 * corrected (#55). What the user kept for it is filed under the old character by event and session number, and one
 * player has one character in a session, so that key alone says it is the same session.
 */
data class MovedSession(
    /** The session's event and session number (`PlayedSession.keyWithinCharacter`). */
    val key: String,
    /** The character the user's data for it is filed under. */
    val from: String,
    /** The session, as paizo.com now lists it. */
    val session: PlayedSession,
    /** The character paizo.com now lists it for. */
    val to: String
)

/**
 * Finds the moved sessions: a key a character kept something for, which it no longer lists, and which another of
 * the user's characters now does.
 */
internal object MovedSessions {
    /** Keys are put in order as UTF-16 text, where the Swift orders scalars: the same for these keys. */
    fun find(characters: List<CharacterRecord>): List<MovedSession> {
        val owners = listers(characters)
        return characters.flatMap { record ->
            val own = record.sessions.map { it.session.keyWithinCharacter }.toSet()
            (record.settings.reportedSessionKeys - own).sorted().mapNotNull { key ->
                val owner = owners[key]
                // "event#0" isn't one session: in 0.1.2 and earlier every long number read as 0 (`NumberedSessions`).
                if (key.endsWith("#0") || owner == null || owner.first == record.id) {
                    null
                } else {
                    MovedSession(key, record.id, owner.second, owner.first)
                }
            }
        }
    }

    /** Who lists each reported session, by its key: the character's number and the session. The first one wins. */
    private fun listers(characters: List<CharacterRecord>): Map<String, Pair<String, PlayedSession>> {
        val listed = mutableMapOf<String, Pair<String, PlayedSession>>()
        for (record in characters) {
            for (session in record.sessions.map { it.session }.filter { it.isReported }) {
                listed.putIfAbsent(session.keyWithinCharacter, Pair(record.id, session))
            }
        }
        return listed
    }
}

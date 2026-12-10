package io.github.scooper4711.chroniclekeeper.record.sheets

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import java.time.Instant

/**
 * Finds the reported session each unreported chronicle sheet belongs to (R1.15). A character plays an adventure
 * once for credit, so a sheet and a session of the same character with the same scenario number are the same
 * session, whenever each was dated. A sheet never matches another scenario number.
 *
 * Android never knows a sheet's event code (the user types none), so among several sessions of one adventure the
 * oldest is taken; the path through the event code is kept as the Swift has it.
 */
class PendingSheetMatcher private constructor(
    /** Sheets whose own character has the session: the sheet becomes that session's. */
    val adoptions: List<Match>,
    /**
     * Sheets with no session under their own character, whose scenario number and event code are those of a
     * session of another of the user's characters. Nothing moves on its own: the user is asked.
     */
    val elsewhere: List<Match>
) {
    /** An unreported sheet and the session paizo.com now lists for it. */
    data class Match(
        /** The session the app made from the sheet. */
        val sheet: PlayedSession,
        /** The character the sheet was added to. */
        val from: String,
        val session: PlayedSession,
        /** The character paizo.com reported the session for. */
        val to: String
    ) {
        /** Names the match among a sheet's cleared warnings, so "Keep Waiting" is remembered. */
        val id: String
            get() = "elsewhere:$to/${session.keyWithinCharacter}"
    }

    companion object {
        /**
         * The Swift's initializer. `hasSheet` says whether a character's session has a chronicle sheet already,
         * which then keeps it.
         */
        operator fun invoke(
            characters: List<CharacterRecord>,
            hasSheet: (String, PlayedSession) -> Boolean
        ): PendingSheetMatcher {
            val taken = mutableSetOf<String>()
            val adoptions = mutableListOf<Match>()
            val waiting = mutableListOf<Pair<PlayedSession, CharacterRecord>>()
            for (record in characters) {
                val open = openSessions(record, hasSheet)
                for (sheet in sheets(record)) {
                    val free = open.filter { name(it, record) !in taken }
                    val session = session(sheet, free)
                    if (session != null) {
                        taken.add(name(session, record))
                        adoptions.add(Match(sheet, record.id, session, record.id))
                    } else {
                        waiting.add(Pair(sheet, record))
                    }
                }
            }
            val elsewhere = waiting.mapNotNull { (sheet, record) ->
                elsewhere(sheet, record, characters) { number, session ->
                    hasSheet(number, session) || "$number/${session.keyWithinCharacter}" in taken
                }
            }
            return PendingSheetMatcher(adoptions, elsewhere)
        }

        // MARK: - The sheet's own character

        /**
         * The character's unreported sheets, the one played first first, so two sheets of one adventure take its
         * sessions in order. Ties on the day go by ID, compared in UTF-16 order where the Swift compares scalars:
         * the same for the IDs the app makes.
         */
        private fun sheets(record: CharacterRecord): List<PlayedSession> =
            record.sessions.map { it.session }.filter { !it.isReported }
                .sortedWith(compareBy<PlayedSession> { it.date ?: Instant.MIN }.thenBy { it.id })

        /** The reported sessions that have no sheet yet, oldest first. */
        private fun openSessions(
            record: CharacterRecord,
            hasSheet: (String, PlayedSession) -> Boolean
        ): List<PlayedSession> =
            record.sessions.map { it.session }.filter { it.isReported && !hasSheet(record.id, it) }.reversed()

        /** The session with the sheet's scenario number; among several, the one with its event code, else the oldest */
        private fun session(sheet: PlayedSession, among: List<PlayedSession>): PlayedSession? {
            val code = AdventureClassifier.code(sheet.adventure) ?: return null
            val same = among.filter { AdventureClassifier.code(it.adventure) == code }
            return same.firstOrNull { hasSameEvent(it, sheet) } ?: same.firstOrNull()
        }

        // MARK: - Another character

        private fun elsewhere(
            sheet: PlayedSession,
            record: CharacterRecord,
            characters: List<CharacterRecord>,
            isTaken: (String, PlayedSession) -> Boolean
        ): Match? {
            val code = AdventureClassifier.code(sheet.adventure) ?: return null
            for (other in characters) {
                if (other.id == record.id || other.campaign != record.campaign) continue
                val session = other.sessions.map { it.session }.firstOrNull { session ->
                    session.isReported && AdventureClassifier.code(session.adventure) == code &&
                        hasSameEvent(session, sheet) && !isTaken(other.id, session)
                }
                if (session != null) return Match(sheet, record.id, session, other.id)
            }
            return null
        }

        /** Whether the sheet's event code was read and is the session's. */
        private fun hasSameEvent(session: PlayedSession, sheet: PlayedSession): Boolean =
            sheet.eventCode.isNotEmpty() && sheet.eventCode == session.eventCode

        private fun name(session: PlayedSession, record: CharacterRecord): String =
            "${record.id}/${session.keyWithinCharacter}"
    }
}

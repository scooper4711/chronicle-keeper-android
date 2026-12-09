package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import java.time.Duration
import java.time.Instant

/**
 * When a session counts as played, and whether paizo.com said so.
 *
 * `SessionDate` and `EventDates` come from the Swift `Roster/EventDates.swift`, ported whole because
 * `ProgressCalculator` needs them; the roster package keeps this file.
 */
data class SessionDate(
    /** Null when paizo.com gave no date and the session's event gives none either. */
    val day: Instant?,
    /** True when paizo.com gave no date and `day` is the last day of the session's convention instead. */
    val isInferred: Boolean = false
)

/**
 * paizo.com leaves the date off some sessions reported at a convention. Such a session counts as played on the
 * last date of any of the account's sessions at the same event, since Organized Play applies a convention's
 * Chronicles when it ends. A session at an event with no dated session at all stays undated.
 *
 * The dates are worked out from the whole account, as another character's session can be the one that dates the
 * event, and never written to the `PlayedSession`, which stays what paizo.com said.
 */
class EventDates private constructor(private val lastDays: Map<String, Instant>) {
    /** No event dates: every session keeps paizo.com's own date. */
    constructor() : this(emptyMap())

    constructor(sessions: List<PlayedSession>) : this(lastDaysOf(sessions))

    fun date(session: PlayedSession): SessionDate {
        session.date?.let { return SessionDate(day = it) }
        val lastDay = lastDays[session.eventCode] ?: return SessionDate(day = null)
        return SessionDate(day = lastDay, isInferred = true)
    }

    companion object {
        /**
         * A convention's sessions fall within days of each other. An event code a store or lodge reuses for years of
         * weekly play is no convention, and its newest session says nothing about when an undated one was played.
         */
        internal val longestConvention: Duration = Duration.ofDays(7)

        private fun lastDaysOf(sessions: List<PlayedSession>): Map<String, Instant> {
            val spans = mutableMapOf<String, Pair<Instant, Instant>>()
            // Sessions without an event code share no event.
            for (session in sessions) {
                if (session.eventCode.isEmpty()) continue
                val date = session.date ?: continue
                val span = spans[session.eventCode] ?: (date to date)
                spans[session.eventCode] = minOf(span.first, date) to maxOf(span.second, date)
            }
            return spans
                .filter { Duration.between(it.value.first, it.value.second) <= longestConvention }
                .mapValues { it.value.second }
        }
    }
}

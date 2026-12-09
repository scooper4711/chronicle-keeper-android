package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class EventDatesTest {
    private val firstDay = Instant.ofEpochSecond(1_727_000_000)
    private val lastDay = firstDay.plusSeconds(2 * 86_400)

    private fun session(number: Int, event: String = "con", on: Instant?): PlayedSession =
        SessionFactory.session(date = on, sessionNumber = number, eventCode = event)

    /** The session numbers, newest first, of a history worked out with the sessions' own event dates. */
    private fun historyOrder(sessions: List<PlayedSession>): List<Int> {
        val calculator = ProgressCalculator(Campaign.Pathfinder2, EventDates(sessions))
        return calculator.history(sessions, CharacterSettings()).map { it.session.sessionNumber }
    }

    @Test
    fun anUndatedSessionGetsItsEventsLastDay() {
        val sessions = listOf(session(1, on = firstDay), session(2, on = lastDay), session(3, on = null))
        val dates = EventDates(sessions)
        assertEquals(SessionDate(day = lastDay, isInferred = true), dates.date(sessions[2]))
        assertEquals(SessionDate(day = firstDay), dates.date(sessions[0]))
        assertEquals(SessionDate(day = lastDay), dates.date(sessions[1]))
    }

    @Test
    fun anEventWithNoDatedSessionStaysUndated() {
        val sessions = listOf(session(1, event = "other", on = lastDay), session(2, on = null))
        assertEquals(SessionDate(day = null), EventDates(sessions).date(sessions[1]))
    }

    @Test
    fun anEventCodeUsedForLongerThanAConventionDatesNothing() {
        val muchLater = firstDay.plus(EventDates.longestConvention).plusSeconds(86_400)
        val sessions = listOf(
            session(1, event = "store", on = firstDay), session(2, event = "store", on = muchLater),
            session(3, event = "store", on = null)
        )
        assertEquals(SessionDate(day = null), EventDates(sessions).date(sessions[2]))
    }

    @Test
    fun anEventAsLongAsAConventionStillDatesItsSessions() {
        val finalDay = firstDay.plus(EventDates.longestConvention)
        val sessions = listOf(session(1, on = firstDay), session(2, on = finalDay), session(3, on = null))
        assertEquals(SessionDate(day = finalDay, isInferred = true), EventDates(sessions).date(sessions[2]))
    }

    @Test
    fun sessionsWithoutAnEventCodeShareNoEvent() {
        val sessions = listOf(session(1, event = "", on = lastDay), session(2, event = "", on = null))
        assertEquals(SessionDate(day = null), EventDates(sessions).date(sessions[1]))
    }

    @Test
    fun withoutEventDatesASessionKeepsPaizosDate() {
        assertEquals(SessionDate(day = null), EventDates().date(session(1, on = null)))
        assertEquals(SessionDate(day = lastDay), EventDates().date(session(1, on = lastDay)))
    }

    @Test
    fun theRosterDatesASessionFromAnotherCharactersSessionAtTheEvent() {
        val other = PlayedSession(
            PlayedSessionFields(
                date = lastDay, eventCode = "con", sessionNumber = 9, playerNumber = "123456-2009",
                characterName = "Someone Else", points = SessionPoints(4.0, 0.0, Campaign.Pathfinder2)
            )
        )
        val summary = CharacterSummary("123456-2001", Campaign.Pathfinder2, "Sample Hero", emptyList(), emptyList())
        val roster = CharacterRoster(listOf(summary), listOf(session(1, on = null), other))
        val played = assertNotNull(roster.characters.firstOrNull()?.sessions?.firstOrNull())
        assertEquals(SessionDate(day = lastDay, isInferred = true), played.date)
        // The session itself stays what paizo.com said, so a saved copy never passes the guess off as the site's.
        assertNull(played.session.date)
    }

    @Test
    fun anInferredDateComesAfterTheSessionsReallyPlayedThatDay() {
        // The site lists newest first. Listed after the dated session, the undated one would count as played
        // before it; listed before, after it. Either way its Chronicle applies when the convention ends.
        assertEquals(listOf(1, 2), historyOrder(listOf(session(2, on = lastDay), session(1, on = null))))
        assertEquals(listOf(1, 2), historyOrder(listOf(session(1, on = null), session(2, on = lastDay))))
    }

    @Test
    fun anInferredDateDecidesWhetherSlowTrackWasAllowed() {
        val beforeSlowTrack = Instant.parse("2026-04-25T08:00:00Z")
        val points = SessionPoints(4.0, 0.0, Campaign.Starfinder2)
        val sessions = listOf(
            SessionFactory.session(points = points, date = beforeSlowTrack, sessionNumber = 1, eventCode = "con"),
            SessionFactory.session(
                points = points, reputation = null, date = null, sessionNumber = 2, eventCode = "con"
            )
        )
        val calculator = ProgressCalculator(Campaign.Starfinder2, EventDates(sessions))
        val progress = calculator.progress(sessions[1], CharacterSettings(defaultTrack = Track.Slow))
        assertEquals(Track.Normal, progress.track)
        assertEquals(TrackSource.CampaignRule, progress.trackSource)
    }
}

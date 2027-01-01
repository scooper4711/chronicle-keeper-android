package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.UnreportedFactory

/** A character's sessions for the tests of R2.12 and R5.12: each one a day after the last, played unless GM. */
object DuplicateFactory {
    fun session(title: String, day: Int, isGameMaster: Boolean = false, productID: String? = null): PlayedSession =
        SessionFactory.session(
            title = title,
            points = SessionPoints(4.0, if (isGameMaster) 1.0 else 0.0, Campaign.Pathfinder2),
            date = SessionFactory.defaultDate.plusSeconds(day * 86_400L), sessionNumber = day,
            productID = productID
        )

    fun record(
        sessions: List<PlayedSession>,
        settings: CharacterSettings = CharacterSettings()
    ): CharacterRecord = CharacterRoster(
        listOf(UnreportedFactory.summary()), sessions, mapOf(UnreportedFactory.HERO to settings)
    ).characters[0]

    /** The session paizo.com listed on that day. */
    fun progress(day: Int, record: CharacterRecord): SessionProgress? =
        record.sessions.firstOrNull { it.session.sessionNumber == day && it.isReported }
}

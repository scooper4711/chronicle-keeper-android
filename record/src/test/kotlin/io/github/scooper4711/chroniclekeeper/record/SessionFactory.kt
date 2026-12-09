package io.github.scooper4711.chroniclekeeper.record

import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import java.time.Instant

/** Builds sessions for tests that don't need a page. */
object SessionFactory {
    /** The day the default session was played; tests add days to it. */
    val defaultDate: Instant = Instant.ofEpochSecond(1_780_000_000)

    /**
     * A title of its own for each number, as a character's sessions are of different adventures unless a test
     * means a repeat (R2.12): "#6-01: Scenario 1".
     */
    fun scenarioTitle(number: Int): String = "#6-${if (number < 10) "0" else ""}$number: Scenario $number"

    @Suppress("LongParameterList") // Mirrors the Swift factory: a test names only what it changes.
    fun session(
        title: String = "#6-04: Sample Scenario 4",
        summary: String = "A Pathfinder Society Scenario designed for 1st- through 4th-level characters",
        points: SessionPoints = SessionPoints(
            achievementPoints = 4.0, gmCredits = 0.0, campaign = Campaign.Pathfinder2
        ),
        reputation: Double? = 4.0,
        date: Instant? = defaultDate,
        sessionNumber: Int = 1,
        eventCode: String = "1234",
        characterName: String = "Sample Hero",
        playerNumber: String = "123456-2001",
        productID: String? = null
    ): PlayedSession = PlayedSession(
        PlayedSessionFields(
            date = date,
            // One product per title unless a test names one: a box's two halves share a product.
            adventure = AdventureReference(productID ?: "product $title", title, summary),
            points = points,
            eventCode = eventCode,
            sessionNumber = sessionNumber,
            playerNumber = playerNumber,
            characterName = characterName,
            reputation = reputation,
            isGameMaster = points.gmCredits > 0
        )
    )
}

package io.github.scooper4711.chroniclekeeper.record.models

import java.time.Instant

/** Made-up values for the tests of the models and of the saved files. */
object ModelSamples {
    val reward = RewardOffer(
        kind = RewardOffer.Kind.ChronicleBoon,
        campaign = Campaign.Pathfinder2,
        name = "Sample Boon",
        summary = "Free once the character has played Sample Scenario #1-01."
    )

    val adventure = AdventureReference(
        productID = "abc123xy",
        title = "Sample Scenario #1-01",
        summary = "Designed for levels 1–4"
    )

    fun session(campaign: Campaign = Campaign.Pathfinder2, fields: PlayedSessionFields = PlayedSessionFields()) =
        PlayedSession(
            fields.copy(
                adventure = adventure,
                points = SessionPoints(achievementPoints = 1.0, gmCredits = 0.5, campaign = campaign),
                eventCode = "1234",
                sessionNumber = 7,
                playerNumber = "123456-2001",
                characterName = "Valeros the Test"
            )
        )

    val moment: Instant = Instant.parse("2026-01-15T18:30:00Z")
}

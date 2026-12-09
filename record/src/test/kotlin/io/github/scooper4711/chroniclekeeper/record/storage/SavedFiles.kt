package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import java.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer

/** One saved file of version 0.1: its name under `saved-format/0.1/`, and the made-up value it holds. */
class SavedFile<T>(val name: String, val serializer: KSerializer<T>, val value: T)

/** What version 0.1 saves, one file for each top-level type of the `models` package. */
object SavedFiles {
    private inline fun <reified T> file(name: String, value: T) = SavedFile(name, serializer<T>(), value)

    private val boon = Boon(
        characterName = "Valeros the Test",
        name = "Sample Boon",
        summary = "A sample boon with two uses.",
        quantity = 2,
        isConsumable = true,
        remainingUses = 1,
        downloadURL = "https://example.com/boon.pdf?character=17&reward=4"
    )

    private val session = PlayedSession(
        date = Instant.parse("2026-01-15T18:30:00Z"),
        gameMaster = "A. Player",
        adventure = AdventureReference("abc123xy", "Sample Scenario #1-01", "Designed for levels 1–4"),
        points = SessionPoints(achievementPoints = 1.0, gmCredits = 0.5, campaign = Campaign.Pathfinder2),
        eventCode = "1234",
        eventName = "Sample Game Day",
        sessionNumber = 7,
        playerNumber = "123456-2001",
        characterName = "Valeros the Test",
        faction = "Horizon Hunters",
        reputation = 4.0,
        isGameMaster = false,
        notes = "Made up.",
        unreportedID = "sheet-1"
    )

    private val offers = listOf(
        RewardOffer(RewardOffer.Kind.ChronicleBoon, Campaign.Pathfinder2, "Sample Boon", "Free once played."),
        RewardOffer(RewardOffer.Kind.GameReward, Campaign.Other("XYZ"), "Sample Reward", "Free with 10 Fame.")
    )

    val all: List<SavedFile<*>> = listOf(
        file("AdventureKind", AdventureKind.entries.toList()),
        file("Boon", boon),
        file("Boon.without-optionals", boon.copy(remainingUses = null)),
        file(
            "Campaign",
            listOf(
                Campaign.Pathfinder1, Campaign.Pathfinder2, Campaign.Starfinder1, Campaign.Starfinder2,
                Campaign.Other("XYZ")
            )
        ),
        file(
            "CharacterSummary",
            CharacterSummary(
                number = "123456-2001",
                campaign = Campaign.Starfinder2,
                name = "Valeros the Test",
                factions = listOf(NamedValue("Horizon Hunters", 68), NamedValue("Wayfinders", 12)),
                standing = listOf(NamedValue("Fame", 89))
            )
        ),
        file("LevelRange", LevelRange(lowest = 3, highest = 7)),
        file("PlayedSession", session),
        file(
            "PlayedSession.without-optionals",
            session.copy(date = null, reputation = null, unreportedID = null, points = session.points.copy(
                campaign = Campaign.Other("XYZ")
            ))
        ),
        file("RewardCatalog", RewardCatalog(offers, Instant.parse("2026-01-20T08:00:00Z"))),
        file("Track", Track.entries.toList()),
        file("TrackSource", TrackSource.entries.toList())
    )
}

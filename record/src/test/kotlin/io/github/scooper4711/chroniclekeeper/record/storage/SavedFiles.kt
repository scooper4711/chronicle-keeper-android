package io.github.scooper4711.chroniclekeeper.record.storage

import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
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
import io.github.scooper4711.chroniclekeeper.record.networking.AccountSnapshot
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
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
        characterName = "Sample Hero",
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
        characterName = "Sample Hero",
        faction = "Horizon Hunters",
        reputation = 4.0,
        isGameMaster = false,
        notes = "Made up.",
        unreportedID = "sheet-1"
    )

    private val summary = CharacterSummary(
        number = "123456-2001",
        campaign = Campaign.Starfinder2,
        name = "Sample Hero",
        factions = listOf(NamedValue("Horizon Hunters", 68), NamedValue("Wayfinders", 12)),
        standing = listOf(NamedValue("Fame", 89))
    )

    private val cardLink = OrganizedPlayCardLink("Organized Play", "https://example.com/card.pdf")

    private val account = AccountSnapshot(
        characters = listOf(summary),
        sessions = listOf(session),
        boons = listOf(boon),
        fetchedAt = Instant.parse("2026-01-20T08:00:00Z"),
        card = cardLink,
        covers = mapOf("sample-b" to "https://example.com/b.jpg", "sample-a" to "https://example.com/a.jpg")
    )

    private val offers = listOf(
        RewardOffer(RewardOffer.Kind.ChronicleBoon, Campaign.Pathfinder2, "Sample Boon", "Free once played."),
        RewardOffer(RewardOffer.Kind.GameReward, Campaign.Other("XYZ"), "Sample Reward", "Free with 10 Fame.")
    )

    private val link = AccessLink(AccessLink.Kind.Boon, "17/4", "Sample Boon", "Sample Hero")

    private val purchase = Purchase(
        id = "purchase-1",
        itemID = "sample-sword",
        name = "Sample Sword",
        level = 3,
        rarity = Rarity.Uncommon,
        unitPrice = 3_000_000_000L,
        quantity = 2,
        boughtAfter = "1234#1",
        addedAt = Instant.parse("2026-01-16T10:00:00Z")
    ).copy(soldAfter = "1234#2", accessLink = link)

    private val reading = SheetReading(
        code = "1-01",
        playerNumber = "123456",
        characterPart = "2001",
        xp = 4.0,
        funds = 4_500L,
        eventCode = "1234",
        source = SheetReading.Source.Recognized,
        clearedWarnings = setOf("xp", "funds"),
        title = "Sample Scenario #1-01",
        levels = LevelRange(1, 4),
        playedOn = "2026-11-21",
        addedAt = Instant.parse("2026-11-22T08:15:00Z"),
        pendingFile = "123456-2001/sheet-1"
    )

    private val wealth = CharacterWealth(
        startingFunds = 15_000L,
        earned = mapOf("1234#2" to 600L, "1234#1" to 4_500L),
        purchases = mapOf(
            "purchase-2" to purchase.copy(id = "purchase-2", soldAfter = null, accessLink = null),
            "purchase-1" to purchase
        ),
        sheetReadings = mapOf("1234#1" to reading),
        replays = mapOf("1234#2" to true, "1234#1" to false)
    )

    private val settings = CharacterSettings(
        defaultTrack = Track.Slow,
        startingLevel = 5,
        overrides = mapOf(
            "1234#2" to SessionOverride(track = Track.Normal),
            "1234#1" to SessionOverride(track = Track.Slow, xp = 2.5)
        ),
        notes = "Made up.",
        portraitFileName = "123456-2001.png",
        characterSheetLink = "https://example.com/sample-sheet"
    )

    /** The value saved as the file of this name. */
    fun value(name: String): Any? = all.first { it.name == name }.value

    val all: List<SavedFile<*>> = listOf(
        file("AccountSnapshot", account),
        file(
            "AccountSnapshot.without-optionals",
            AccountSnapshot(emptyList(), emptyList(), fetchedAt = Instant.parse("2026-01-20T08:00:00Z"))
        ),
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
        file("CharacterSummary", summary),
        file("AccessLink", link),
        file("CharacterSettings", settings),
        file("CharacterSettings.without-optionals", CharacterSettings()),
        file("CharacterWealth", wealth),
        file("CharacterWealth.without-optionals", CharacterWealth()),
        file("LevelRange", LevelRange(lowest = 3, highest = 7)),
        file("OrganizedPlayCardLink", cardLink),
        file("PlayedSession", session),
        file(
            "PlayedSession.without-optionals",
            session.copy(date = null, reputation = null, unreportedID = null, points = session.points.copy(
                campaign = Campaign.Other("XYZ")
            ))
        ),
        file("Purchase", purchase),
        file("Purchase.without-optionals", purchase.copy(soldAfter = null, accessLink = null)),
        file("Rarity", Rarity.entries.toList()),
        file("RewardCatalog", RewardCatalog(offers, Instant.parse("2026-01-20T08:00:00Z"))),
        file("SessionOverride", SessionOverride(track = Track.Slow, xp = 2.5)),
        file("SessionOverride.without-optionals", SessionOverride()),
        file("SheetReading", reading),
        file("SheetReading.without-optionals", SheetReading()),
        file("SheetReadingSource", SheetReading.Source.entries.toList()),
        file("Track", Track.entries.toList()),
        file("TrackSource", TrackSource.entries.toList())
    )
}

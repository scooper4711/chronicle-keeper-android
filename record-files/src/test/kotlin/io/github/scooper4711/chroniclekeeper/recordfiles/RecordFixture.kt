package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.SessionOverride
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetReading
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.PurchaseItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import java.time.Instant

/** The Apple app's made-up characters, with every field a backup holds. The samples are written from them. */
internal object RecordFixture {
    const val VALERIA = "123456-2001"
    const val ZIX = "123456-7001"
    val savedAt: Instant = Instant.ofEpochSecond(1_790_000_000)

    private val summaries = listOf(
        CharacterSummary(VALERIA, Campaign.Pathfinder2, "Valeria, the \"Bold\"", emptyList(), emptyList()),
        CharacterSummary(ZIX, Campaign.Starfinder2, "Zix", emptyList(), emptyList())
    )

    val sessions = listOf(
        session("#6-02: The Lantern Fair", 1, "2026-10-03", summaries[0]),
        session("Quest #14: The Swordlord's Challenge", 2, "2026-11-14", summaries[0]),
        session("#6-02: The Lantern Fair", 3, "2026-12-05", summaries[0]),
        session("#1-02: Shards of the Glass Moon", 4, "2026-12-06", summaries[1])
    )

    private fun session(title: String, number: Int, day: String, character: CharacterSummary) = PlayedSession(
        PlayedSessionFields(
            date = SheetDay.date(day),
            adventure = AdventureReference(productID = "product $title", title = title, summary = ""),
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = character.campaign),
            eventCode = "1234",
            sessionNumber = number,
            playerNumber = character.number,
            characterName = character.name,
            gameMaster = "A. Gamemaster"
        )
    )

    fun roster(settings: Map<String, CharacterSettings> = this.settings): CharacterRoster =
        CharacterRoster(summaries, sessions, settings)

    val reading = SheetReading(
        code = "6-02",
        playerNumber = "123456",
        characterPart = "2001",
        xp = 1.5,
        funds = 1370,
        eventCode = "1234",
        source = SheetReading.Source.PdfText,
        clearedWarnings = setOf(
            "character:2002", "adventure:6-04", "adventure:listed:6-04", "adventure:added:6-04", "xp:4.0", "funds:1370"
        ),
        title = "#6-02: The Lantern Fair",
        levels = LevelRange(1, 4),
        playedOn = "2026-10-03",
        addedAt = savedAt,
        pendingFile = "123456-2001/abc"
    )

    private val sword = Purchase(
        id = "p1", itemID = "abcDEF1234567890", name = "Longsword", unitPrice = 100, addedAt = savedAt
    ).soldAt("1234#3")

    val potion = Purchase(
        id = "p2", name = "", unitPrice = 0, boughtAfter = "1234#1", addedAt = savedAt.plusSeconds(60)
    )
        .described(PurchaseItem("", "-Potion, \"odd\"", 3, Rarity.Rare), unitPrice = 1205, quantity = 2)
        .linked(
            AccessLink(
                AccessLink.Kind("aLaterKind"), "123456-2001/1234#1", "#6-02: The Lantern Fair", "Valeria, the \"Bold\""
            )
        )

    private val rope = Purchase(id = "p3", name = "Rope", unitPrice = 5, addedAt = savedAt.plusSeconds(120)).soldAt("")

    private val pistol =
        Purchase(id = "z1", name = "Laser Pistol", unitPrice = 10, boughtAfter = "1234#4", addedAt = savedAt)

    private val valeriaWealth = CharacterWealth(
        startingFunds = 7550,
        earned = mapOf("1234#1" to 1370, "1234#2" to 0, "99#7" to 123450),
        purchases = listOf(sword, potion, rope).associateBy { it.id },
        sheetReadings = mapOf(
            "1234#1" to reading,
            "unreported/abc" to
                SheetReading(source = SheetReading.Source.Recognized, origin = SheetReading.SPREADSHEET)
        ),
        replays = mapOf("1234#3" to true),
        earnedIncome = mapOf("1234#1" to 200),
        pregenLevels = mapOf("1234#2" to 5),
        creditTimings = mapOf("1234#2" to "whenPlayed", "1234#3" to "aLaterWord"),
        chronicleNumbers = mapOf("1234#2" to 7)
    )

    private val valeriaSettings = CharacterSettings(
        defaultTrack = Track.Slow,
        startingLevel = 3,
        notes = "=not a formula,\nsecond line; \"quoted\"\n\n",
        portraitFileName = "123456-2001-ab12cd34.png",
        characterSheetLink = "https://example.com/sheet?id=1&x=2",
        wealth = valeriaWealth
    ).withOverride(SessionOverride(Track.Normal, 1.5), sessions[1])

    val settings: Map<String, CharacterSettings> = mapOf(
        VALERIA to valeriaSettings,
        ZIX to CharacterSettings(wealth = CharacterWealth(earned = mapOf("1234#4" to 1120)).add(pistol))
    )
}

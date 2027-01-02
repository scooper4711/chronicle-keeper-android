package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.roster.SheetDay
import io.github.scooper4711.chroniclekeeper.record.wealth.CharacterWealth
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.chroniclekeeper.record.wealth.PricedItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import java.time.Instant

/** The Apple app's made-up characters, sessions and items for an import. */
internal object ImportFixture {
    const val VALERIA = "123456-2001"
    const val PIP = "123456-2002"
    val now: Instant = Instant.ofEpochSecond(1_790_000_000)

    /** The last one is a first edition character, for which the app keeps no ledger, named as another one. */
    val summaries = listOf(
        CharacterSummary(VALERIA, Campaign.Pathfinder2, "Valeria Stonebrook", emptyList(), emptyList()),
        CharacterSummary(PIP, Campaign.Pathfinder2, "Pip Underbough", emptyList(), emptyList()),
        CharacterSummary("123456-7001", Campaign.Starfinder2, "Zix", emptyList(), emptyList()),
        CharacterSummary("123456-701", Campaign.Pathfinder1, "Pip Underbough", emptyList(), emptyList())
    )

    val sessions = listOf(
        session("#6-02: The Lantern Fair", 1, "2026-10-03"),
        session("#6-05: Ashes Over Highhelm", 2, "2026-11-14"),
        session("#6-02: The Lantern Fair", 3, "2026-12-05"),
        session("Crown of the Made-Up King", 4, "2026-12-12"),
        session("#6-02: The Lantern Fair", 5, "2026-10-03", summaries[1]),
        session("#1-02: Shards of the Glass Moon", 6, "2026-12-06", summaries[2]),
        session("#3-01: The Frostfur Made-Up", 7, "2026-09-01", summaries[3])
    )

    val items = listOf(
        item("potion1", "Healing Potion (Minor)", level = 1, price = 400),
        item("potion2", "Healing Potion (Lesser)", level = 3, price = 1200),
        item("sword", "Longsword", level = 0, price = 100),
        item("staff", "Wanderer\u2019s Staff", level = 5, price = 15_000).copy(rarity = Rarity.Uncommon),
        item("candle", "Candle", level = 0, price = 5).copy(batchSize = 10),
        item("ring1", "Odd Ring", level = 2, price = 3000),
        item("ring2", "Odd Ring", level = 4, price = 9000),
        item("pistol", "Laser Pistol", level = 0, price = 350).copy(game = ItemGame.Starfinder)
    )

    /** Valeria's second play of #6-02 counts, as a Replay covers it. */
    val settings = mapOf(VALERIA to CharacterSettings(wealth = CharacterWealth(replays = mapOf("1234#3" to true))))

    fun record(
        settings: Map<String, CharacterSettings> = this.settings,
        sessions: List<PlayedSession> = this.sessions
    ) = ImportRecord(summaries, sessions, settings, ItemFinder(ItemPriceList(items)))

    fun file(text: String, name: String = "file.csv") = ImportFile(name, text.toByteArray())

    fun session(title: String, number: Int, day: String?, character: CharacterSummary = summaries[0]) = PlayedSession(
        PlayedSessionFields(
            date = day?.let(SheetDay::date),
            adventure = AdventureReference(productID = "", title = title, summary = ""),
            points = SessionPoints(achievementPoints = 4.0, gmCredits = 0.0, campaign = character.campaign),
            eventCode = "1234",
            sessionNumber = number,
            playerNumber = character.number,
            characterName = character.name
        )
    )

    fun purchase(id: String, name: String, price: Long): Purchase =
        Purchase(id = id, name = name, unitPrice = price, addedAt = now)

    private fun item(id: String, name: String, level: Int, price: Long) =
        PricedItem(id, ItemGame.Pathfinder, name, level, price, source = "Made up")
}

/** One import after another, as the app will write them. */
internal class ImportTrip(
    var record: ImportRecord = ImportFixture.record(),
    var answers: ImportAnswers = ImportAnswers()
) {
    val wealth: CharacterWealth
        get() = record.settings[ImportFixture.VALERIA]?.wealth ?: CharacterWealth()

    fun preview(vararg files: ImportFile): ImportPreview =
        RecordImport.preview(files.toList(), record, ImportFixture.now, answers)

    fun write(vararg files: ImportFile): ImportPreview = preview(*files).also { preview ->
        for (change in preview.changes) record = record.with(change)
    }

    fun answer(line: Int, file: ImportFile, change: (LineAnswer) -> LineAnswer) {
        answerFile(file) { it.copy(lines = it.lines + (line to change(it.lines[line] ?: LineAnswer()))) }
    }

    fun answerFile(file: ImportFile, change: (ImportFileAnswers) -> ImportFileAnswers) {
        val existing = answers.files[file.id] ?: ImportFileAnswers()
        answers = answers.copy(files = answers.files + (file.id to change(existing)))
    }

    /** What the player has typed for Valeria before the import. */
    fun have(change: (CharacterWealth) -> CharacterWealth) {
        val settings = record.settings[ImportFixture.VALERIA] ?: CharacterSettings()
        val changed = settings.copy(wealth = change(settings.wealth))
        record = record.copy(settings = record.settings + (ImportFixture.VALERIA to changed))
    }
}

internal fun ImportPreview.line(number: Int): LineReport = lines.first { it.line == number }

internal val ImportPreview.outcomes: List<LineOutcome>
    get() = lines.map { it.outcome }

internal val ImportPreview.added: List<Purchase>
    get() = changes.flatMap { it.added }

internal val ImportPreview.changedSessions: List<String>
    get() = changes.first().sessions.map { it.session.keyWithinCharacter }

internal fun waits(reason: WaitReason) = LineOutcome.Waits(reason)

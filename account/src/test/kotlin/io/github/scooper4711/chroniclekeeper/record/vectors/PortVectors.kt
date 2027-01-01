package io.github.scooper4711.chroniclekeeper.record.vectors

import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureEntry
import io.github.scooper4711.chroniclekeeper.record.catalog.AdventureFinder
import io.github.scooper4711.chroniclekeeper.record.catalog.Eligibility
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAdventureSearch
import io.github.scooper4711.chroniclekeeper.record.demo.DemoRewards
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.RewardCatalog
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.rewards.RewardEligibility
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerLine
import io.github.scooper4711.chroniclekeeper.record.wealth.LegalityMark
import io.github.scooper4711.chroniclekeeper.record.wealth.WealthLedger
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement

/**
 * What the app works out for the demo account, in plain JSON, for the port to compute from the same demo data and
 * compare with the files the Apple app wrote. Money is in copper, dates are UTC days (`yyyy-MM-dd`), and a field
 * the result doesn't have is left out. The vector types are test types, not saved types: they have no golden files
 * and no entry in `SavedFiles`.
 */
object PortVectors {
    /** Writes a field that is null as nothing, as Foundation's encoder does for an optional. */
    private val json = Json { encodeDefaults = false }

    /** Every demo character's results, by character number. */
    fun characters(): Map<String, CharacterVector> {
        val roster = demoRoster()
        val eligibility = RewardEligibility(RewardCatalog(offers = DemoRewards.offers, fetchedAt = Instant.MIN))
        return roster.characters.associate { record ->
            val claimable = eligibility.claimable(record, roster.boons(record.id))
            record.id to CharacterVector(record, boons = roster.boons(record.id), claimable = claimable)
        }
    }

    /**
     * "Who can play" for three of the demo catalog's adventures: one two characters played, one above every
     * character's level, and a Starfinder one.
     */
    fun whoCanPlay(): List<WhoCanPlayVector> {
        val roster = demoRoster()
        return listOf("#6-02: The Lantern Fair", "#6-17: Embers over Brightwater", "#1-03: Static on the Drift")
            .mapNotNull { title -> DemoAdventureSearch.published.firstOrNull { it.title == title } }
            .map { WhoCanPlayVector(AdventureEntry.published(it), roster) }
    }

    /** The demo account as the app shows it: its sessions, its ledgers and sheets, and its boons. */
    fun demoRoster(): CharacterRoster {
        val account = DemoAccount.snapshot()
        return CharacterRoster(account.characters, account.sessions, DemoWealth.settings).attaching(account.boons)
    }

    /** A date as the UTC day the vectors name it by; null when the session has none. */
    fun day(date: SessionDate): String? = date.day?.atZone(ZoneOffset.UTC)?.toLocalDate()?.toString()

    fun element(vector: CharacterVector): JsonElement = json.encodeToJsonElement(CharacterVector.serializer(), vector)

    fun element(vectors: List<WhoCanPlayVector>): JsonElement =
        json.encodeToJsonElement(ListSerializer(WhoCanPlayVector.serializer()), vectors)

    /** The name of an enum case as Swift's raw value spells it: the Kotlin case with a lowercase first letter. */
    internal fun rawValue(case: Enum<*>): String = case.name.replaceFirstChar { it.lowercase(Locale.ROOT) }
}

@Serializable
data class CharacterVector(
    val number: String,
    val name: String,
    val campaign: String,
    val level: Level,
    /** Newest first, as the Sessions tab lists them. */
    val sessions: List<SessionVector>,
    val ledger: LedgerVector,
    val boons: List<String>,
    val claimableRewards: List<Reward>
) {
    @Serializable
    data class Level(val level: Int, val xp: Double, val xpIntoLevel: Double, val xpPerLevel: Double)

    @Serializable
    data class Reward(val offers: List<String>, val reason: String, val sessionIDs: List<String>, val faction: String)

    constructor(record: CharacterRecord, boons: List<Boon>, claimable: List<ClaimableReward>) : this(
        number = record.id,
        name = record.name,
        campaign = record.campaign.shortName,
        level = Level(record.level.level, record.level.xp, record.level.xpIntoLevel, record.level.xpPerLevel),
        sessions = record.sessions.map(::SessionVector),
        ledger = LedgerVector(WealthLedger(record)),
        boons = boons.map { it.name },
        claimableRewards = claimable.map {
            Reward(it.offers.map { offer -> offer.name }, it.reason, it.sessionIDs, it.faction)
        }
    )
}

@Serializable
data class SessionVector(
    val id: String,
    val key: String,
    val adventure: String,
    val kind: String,
    val isReported: Boolean,
    val date: String? = null,
    val dateIsInferred: Boolean,
    val track: String,
    val trackSource: String,
    val xp: Double,
    val xpSource: String,
    val xpLost: Double,
    val totalXP: Double,
    val levelWhenPlayed: Int,
    val isOutOfLevelRange: Boolean,
    val creditLevel: Int,
    val creditProgress: Double,
    val applyOrder: Int,
    /** The session that earned the Chronicle first, for a repeat (R2.12). */
    val duplicateOf: String? = null,
    val isReplayed: Boolean,
    val counts: Boolean
) {
    constructor(progress: SessionProgress) : this(
        id = progress.id,
        key = progress.session.keyWithinCharacter,
        adventure = progress.session.adventure.title,
        kind = PortVectors.rawValue(progress.kind),
        isReported = progress.isReported,
        date = PortVectors.day(progress.date),
        dateIsInferred = progress.date.isInferred,
        track = PortVectors.rawValue(progress.track),
        trackSource = PortVectors.rawValue(progress.trackSource),
        xp = progress.xp,
        xpSource = PortVectors.rawValue(progress.xpSource),
        xpLost = progress.xpLost,
        totalXP = progress.totalXP,
        levelWhenPlayed = progress.levelWhenPlayed,
        isOutOfLevelRange = progress.isOutOfLevelRange,
        creditLevel = progress.creditLevel,
        creditProgress = progress.creditProgress,
        applyOrder = progress.applyOrder,
        duplicateOf = progress.duplicate?.earlierSessionID,
        isReplayed = progress.isReplayed,
        counts = progress.counts
    )
}

@Serializable
data class LedgerVector(
    val currency: String,
    val balance: Long,
    val isOverspent: Boolean,
    val adventuresWithoutGold: Int,
    val groups: List<Group>
) {
    @Serializable
    data class Group(
        /**
         * The key purchases carry in `boughtAfter`: empty for the starting funds, "unlisted" for purchases whose
         * adventure paizo.com no longer lists.
         */
        val key: String,
        val place: String,
        val characterLevel: Int,
        val lines: List<Line>
    )

    @Serializable
    data class Line(
        val type: String,
        /** What the line adds to the balance; negative for a purchase, 0 for gold not counted. */
        val amount: Long,
        val balance: Long,
        /** The gold entered for the adventure, which a line not counted shows; absent when the field is empty. */
        val entered: Long? = null,
        val item: String? = null,
        val marks: List<Mark>? = null
    )

    @Serializable
    data class Mark(
        val type: String,
        val itemLevel: Int? = null,
        val limit: Int? = null,
        val rarity: String? = null
    )

    constructor(ledger: WealthLedger) : this(
        currency = if (ledger.currency == Currency.Credits) "credits" else "gold",
        balance = ledger.balance,
        isOverspent = ledger.isOverspent,
        adventuresWithoutGold = ledger.adventuresWithoutGold,
        groups = ledger.groups.map { group ->
            Group(group.id, place(group.place), group.characterLevel, group.lines.map(::line))
        }
    )

    private companion object {
        fun place(place: LedgerGroup.Place): String = when (place) {
            LedgerGroup.Place.Start -> "start"
            is LedgerGroup.Place.Session -> "session"
            LedgerGroup.Place.Unlisted -> "unlisted"
        }

        fun line(line: LedgerLine): Line {
            fun made(type: String, entered: Long? = null, item: String? = null, marks: List<Mark>? = null) =
                Line(type, line.amount, line.balance, entered, item, marks)
            return when (val entry = line.entry) {
                is LedgerLine.Entry.StartingFunds -> made("startingFunds", entered = entry.amount)
                is LedgerLine.Entry.Earned -> made("earned", entered = entry.amount)
                is LedgerLine.Entry.NotCounted -> made("notCounted", entered = entry.amount)
                is LedgerLine.Entry.EarnedIncome -> made("earnedIncome", entered = entry.amount)
                is LedgerLine.Entry.PurchaseMade ->
                    made("purchase", item = entry.purchase.name, marks = entry.marks.map(::mark))
                is LedgerLine.Entry.Sale -> made("sale", item = entry.purchase.name)
            }
        }

        fun mark(mark: LegalityMark): Mark = when (mark) {
            is LegalityMark.AboveLevel -> Mark("aboveLevel", itemLevel = mark.itemLevel, limit = mark.limit)
            is LegalityMark.NotCommon -> Mark("notCommon", rarity = PortVectors.rawValue(mark.rarity))
        }
    }
}

@Serializable
data class WhoCanPlayVector(
    val adventure: String,
    val campaign: String,
    val lowestLevel: Int? = null,
    val highestLevel: Int? = null,
    /** In the app's order: those who can play first, then by level, then by name. */
    val candidates: List<Candidate>
) {
    @Serializable
    data class Candidate(
        val number: String,
        val name: String,
        val level: Int,
        val eligibility: String,
        /** The day the character played it, for "alreadyPlayed". */
        val playedOn: String? = null
    )

    constructor(adventure: AdventureEntry, roster: CharacterRoster) : this(
        adventure = adventure.title,
        campaign = adventure.campaign.shortName,
        lowestLevel = adventure.levelRange?.lowest,
        highestLevel = adventure.levelRange?.highest,
        candidates = AdventureFinder.candidates(adventure, roster).map { candidate ->
            val (eligibility, playedOn) = when (val result = candidate.eligibility) {
                Eligibility.Eligible -> "eligible" to null
                is Eligibility.AlreadyPlayed -> "alreadyPlayed" to PortVectors.day(result.date)
                is Eligibility.OutsideLevels -> "outsideLevels" to null
            }
            Candidate(
                candidate.character.id, candidate.character.name, candidate.character.level.level, eligibility,
                playedOn
            )
        }
    )
}

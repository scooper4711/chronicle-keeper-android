package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.SessionPoints
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureLevels
import io.github.scooper4711.chroniclekeeper.record.roster.EventDates
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.record.wealth.creditTiming
import java.time.Instant
import kotlin.math.floor

/** Turns a character's sessions into XP and a level, inferring slow track where the site doesn't say. */
class ProgressCalculator(
    campaign: Campaign,
    /** Dates for the sessions paizo.com gave none, worked out from the whole account's sessions. */
    val eventDates: EventDates = EventDates(),
    /** The levels of the adventures paizo.com gives none for. */
    private val table: LevelTable = LevelTable.bundled
) {
    val rules: CampaignRules = CampaignRules(campaign)

    fun progress(session: PlayedSession, settings: CharacterSettings): SessionProgress {
        val kind = AdventureClassifier.kind(session.adventure)
        val override = settings.overrideFor(session) ?: SessionOverride()
        // The user's own correction beats the sheet, whichever of the two it sets (R2.11).
        val sheet = if (override == SessionOverride()) sheetCredit(session, kind, settings) else null
        var (track, trackSource) = trackOf(session, kind, override, settings)
        val sheetTrack = sheet?.track
        if (sheetTrack != null) {
            track = sheetTrack
            trackSource = TrackSource.Chronicle
        }
        var (xp, xpSource) = normalXP(session, kind)
        xp *= track.rewardFactor
        if (sheet != null) {
            xp = sheet.xp
            xpSource = XPSource.Chronicle
        }
        override.xp?.let { entered ->
            xp = entered
            xpSource = XPSource.Override
        }
        val levels = AdventureLevels.range(session.adventure, rules.campaign, table)
        val pregens = pregenLevels(session, levels)
        val pregen = markedPregen(session, pregens, settings)
        return SessionProgress(
            session = session, date = eventDates.date(session), kind = kind, track = track,
            trackSource = trackSource, xp = xp, xpSource = xpSource, levels = levels, pregenLevel = pregen,
            offeredPregenLevels = pregens.filter { it in PREGEN_LEVELS || it == pregen },
            isPregenCredit = pregen != null || isPregenCredit(session, levels),
            creditTiming = creditTiming(session, pregen, settings),
            knownNumber = settings.wealth.chronicleNumbers[session.keyWithinCharacter]
        )
    }

    /**
     * The level of the pregen the player marked. Only one the adventure has: another device or a file can hold
     * anything, and a level past the range would hold the credit only to lose it. Any the adventure has was offered
     * once, and still counts.
     */
    private fun markedPregen(session: PlayedSession, pregens: IntRange, settings: CharacterSettings): Int? =
        settings.wealth.pregenLevels[session.keyWithinCharacter]?.takeIf { it in pregens }

    /** Without a choice, a pregen's applies at once (Stephen, 2026-12-21); all else waits, as it always did. */
    private fun creditTiming(session: PlayedSession, pregen: Int?, settings: CharacterSettings): CreditTiming =
        settings.wealth.creditTiming(session.keyWithinCharacter)
            ?: if (pregen != null) CreditTiming.AtOnce else CreditTiming.Held

    /**
     * The levels of the pregens a session's mark can name (R2.13): the adventure's, or every character
     * level where they aren't known (Apple #265). None for GM credit, which nobody earned by playing, and for a
     * first edition, whose guides weren't read for it.
     */
    private fun pregenLevels(session: PlayedSession, levels: LevelRange?): IntRange = when {
        session.isGameMaster || rules.campaign !in SECOND_EDITION -> IntRange.EMPTY
        levels == null -> 1..rules.maximumLevel
        else -> levels.lowest..levels.highest
    }

    /**
     * Whether the session is GM credit that the Guide treats as a pregen at the adventure's lowest level (R2.13),
     * and so only for a known range. Second edition only.
     */
    private fun isPregenCredit(session: PlayedSession, levels: LevelRange?): Boolean =
        session.isGameMaster && rules.campaign in SECOND_EDITION && levels != null

    /**
     * Every session, newest first, each with the level it was credited at and where that fell in the order
     * credit was actually banked (see `CreditApplier`). Sessions without a date count as the oldest, in the site's
     * order. Within a day, a date inferred from the event's last day comes after the sessions really played that
     * day, as the convention's Chronicles apply when it ends; then adventures for lower levels come first, then
     * the site's order (newest first). Chronicle numbers somebody knows beat both guesses within the day (#308
     * there). Held sessions of one day apply in that order too (#54).
     */
    fun history(sessions: List<PlayedSession>, settings: CharacterSettings): List<SessionProgress> {
        val oldestFirst = sessions.withIndex()
            .map { Numbered(it.index, progress(it.value, settings)) }
            .sortedWith { first, second -> compareByAge(first, second) }
            .map { it.progress }
        val applier = CreditApplier(rules, settings.startingLevel) { xp -> level(xp, settings.startingLevel) }
        val marked = DuplicateCredits.mark(oldestFirst.settledByNumber(), settings.wealth.replays)
        return applier.apply(marked.numbered()).reversed()
    }

    /** A session's progress with its place in the site's list, which is newest first. */
    private class Numbered(val offset: Int, val progress: SessionProgress)

    /** The order of `isEarlier`, as a comparison: `isEarlier` is a strict order, so this never returns 0 for two. */
    private fun compareByAge(first: Numbered, second: Numbered): Int = when {
        isEarlier(first, second) -> -1
        isEarlier(second, first) -> 1
        else -> 0
    }

    /**
     * `offset` is the session's place in the site's list, which is newest first. paizo.com gives no time of day,
     * and lists one day's sessions in the order they were reported, not played (#54). So within a day an
     * adventure for lower levels counts first: a level only rises during a day, so that order holds back no
     * session another order would apply (R2.6). The site's order decides the rest.
     */
    private fun isEarlier(first: Numbered, second: Numbered): Boolean {
        val one = first.progress.date
        val two = second.progress.date
        if (one.day != two.day) return (one.day ?: Instant.MIN) < (two.day ?: Instant.MIN)
        if (one.isInferred != two.isInferred) return two.isInferred
        val low = lowestLevel(first.progress)
        val high = lowestLevel(second.progress)
        if (one.day != null && low != high) return low < high
        return first.offset > second.offset
    }

    /** An adventure without a known range sorts as level 1: it is never held. */
    private fun lowestLevel(progress: SessionProgress): Int = progress.levels?.lowest ?: 1

    /** The level a character reaches with this much XP, counting up from the level they began play at. */
    fun level(xp: Double, startingLevel: Int = 1): CharacterLevel {
        val start = rules.startingLevel(startingLevel)
        // Capped before it becomes an Int: an XP correction with a slip of the finger would otherwise wrap the level.
        val earned = minOf(floor(maxOf(xp, 0.0) / rules.xpPerLevel), rules.maximumLevel.toDouble()).toInt()
        val level = minOf(start + earned, rules.maximumLevel)
        val intoLevel = maxOf(xp, 0.0) - (level - start).toDouble() * rules.xpPerLevel
        return CharacterLevel(level = level, xp = xp, xpIntoLevel = intoLevel, xpPerLevel = rules.xpPerLevel)
    }

    // MARK: Track

    internal fun trackOf(
        session: PlayedSession,
        kind: AdventureKind,
        override: SessionOverride,
        settings: CharacterSettings
    ): Pair<Track, TrackSource> {
        override.track?.let { return it to TrackSource.Override }
        if (!rules.allowsSlowTrack(eventDates.date(session).day)) return Track.Normal to TrackSource.CampaignRule
        inferredTrack(session, kind)?.let { return it to TrackSource.Inferred }
        return settings.defaultTrack to TrackSource.CharacterDefault
    }

    /**
     * Slow track halves the reputation, so half the normal reputation means slow and the full amount
     * (or more, with a bonus) means normal. Anything else is ambiguous.
     */
    private fun inferredTrack(session: PlayedSession, kind: AdventureKind): Track? {
        val earned = session.reputation
        val normal = rules.normalReputation(kind)
        if (!rules.hasFactions || earned == null || normal == null || normal <= 0) return null
        if (earned >= normal) return Track.Normal
        return if (earned == normal / 2) Track.Slow else null
    }

    // MARK: The chronicle sheet

    /**
     * What a session's chronicle sheet says it gave, when that is XP the adventure can give (R2.11); null without
     * a sheet, without XP read from it, or when the XP read is impossible, which `SheetChecker` reports.
     */
    internal fun sheetCredit(session: PlayedSession, kind: AdventureKind, settings: CharacterSettings): SheetCredit? {
        val xp = settings.wealth.sheetReadings[session.keyWithinCharacter]?.xp ?: return null
        val allowsSlow = rules.allowsSlowTrack(eventDates.date(session).day)
        val normal = rules.normalXP(kind)
        if (normal == null) {
            // No rule for this kind: the amounts adventures give, with no way to tell the track from them.
            val amounts = XP_AWARDS + (if (allowsSlow) XP_AWARDS.map { it / 2 } else emptyList())
            return if (amounts.contains(xp)) SheetCredit(xp = xp, track = null) else null
        }
        if (xp == normal) return SheetCredit(xp = xp, track = Track.Normal)
        return if (allowsSlow && xp == normal / 2) SheetCredit(xp = xp, track = Track.Slow) else null
    }

    // MARK: XP

    private fun normalXP(session: PlayedSession, kind: AdventureKind): Pair<Double, XPSource> {
        rules.normalXP(kind)?.let { return it to XPSource.Rules }
        return estimatedXP(session.points, session.isGameMaster) to XPSource.Estimated
    }

    /**
     * Achievement Points are the adventure's XP times the event's multiplier (1 to 2), doubled for the GM,
     * and slow track doesn't change them. Scenario-sized XP is tried first, being the most common.
     */
    internal fun estimatedXP(points: SessionPoints, isGameMaster: Boolean): Double {
        val base = points.achievementPoints / (if (isGameMaster) 2 else 1)
        return XP_AWARDS.firstOrNull { EVENT_MULTIPLIERS.contains(base / it) } ?: 0.0
    }

    private companion object {
        val SECOND_EDITION = setOf(Campaign.Pathfinder2, Campaign.Starfinder2)
        val PREGEN_LEVELS = setOf(1, 3, 5)

        /** The XP an adventure can give on normal track: a scenario's, a long adventure's, a quest's and a bounty's. */
        val XP_AWARDS: List<Double> = listOf(4.0, 12.0, 2.0, 1.0)

        val EVENT_MULTIPLIERS: Set<Double> = setOf(1.0, 1.25, 1.5, 1.75, 2.0)
    }
}

/** What a chronicle sheet's XP means for its session: the XP, and the track where the adventure's kind tells it. */
internal data class SheetCredit(val xp: Double, val track: Track?)

/** A character's level and how far it is through it. */
data class CharacterLevel(val level: Int, val xp: Double, val xpIntoLevel: Double, val xpPerLevel: Double) {
    val fractionIntoLevel: Double
        get() = minOf(xpIntoLevel / xpPerLevel, 1.0)
}

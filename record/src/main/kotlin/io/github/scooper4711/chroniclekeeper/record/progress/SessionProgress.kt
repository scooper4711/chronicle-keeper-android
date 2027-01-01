package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.record.models.TrackSource
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import kotlinx.serialization.Serializable

/**
 * Where a session's XP came from. Not saved: the Swift type is `Codable`, but no saved type holds it, so it has no
 * serial names here.
 */
enum class XPSource {
    /** The Guide's value for the adventure's kind. */
    Rules,

    /** Worked out from the Achievement Points, because the kind didn't fix it. */
    Estimated,

    /** The user entered it. */
    Override,

    /** Read from the session's chronicle sheet (R2.11). */
    Chronicle
}

/**
 * What a session contributed to a character: its kind, track and XP, with where each came from.
 *
 * The fields from `levelWhenPlayed` on are worked out by `CreditApplier` (and `DuplicateCredits` for the last two);
 * they are `internal(set)` in Swift, and here a changed copy carries them.
 */
data class SessionProgress(
    val session: PlayedSession,
    /**
     * When the session counts as played: paizo.com's date, or the last day of its convention where paizo.com gave
     * none (see `EventDates`).
     */
    val date: SessionDate,
    val kind: AdventureKind,
    val track: Track,
    val trackSource: TrackSource,
    val xp: Double,
    val xpSource: XPSource,
    /**
     * The levels its adventure is for, as far as the reckoning knew them; null when it didn't. Every rule and every
     * text reads these, so that they can't disagree.
     */
    val levels: LevelRange?,
    /**
     * The character's level at the start of the session: their starting level plus the XP of every earlier session,
     * each on its own track.
     */
    val levelWhenPlayed: Int = 1,
    /**
     * The level the credit is treated as applied at: `levelWhenPlayed`, or, when that falls outside the
     * adventure's level range, the nearest level inside it. A held Chronicle isn't applied until the character
     * reaches the pregen's level (Applying Credit), and this is our best stand-in for that level without
     * Paizo's own record of when each held Chronicle was actually applied.
     */
    val creditLevel: Int = 1,
    /**
     * How far into `creditLevel` the character was when this session's credit landed, in XP (0 for a held
     * session that was never applied).
     */
    val creditProgress: Double = 0.0,
    /**
     * XP this session would have given that didn't count, because the character's level was already at, or
     * would have risen past, this adventure's own highest level: "a character's level cannot exceed the level
     * of any Chronicle applied to them" (Applying Credit). 0 when nothing was lost.
     */
    val xpLost: Double = 0.0,
    /** The character's total banked XP through and including this session (after any loss above is subtracted). */
    val totalXP: Double = 0.0,
    /**
     * Where this session's credit falls in the order it was actually banked: sessions applied immediately keep
     * their played order, but a held Chronicle (see `wasHeld`) moves later, to when it was finally
     * applied as part of a batch once the character caught up to it.
     */
    val applyOrder: Int = 0,
    /** The Chronicle's number when somebody knows it (#308 there); null when the app counts it. */
    val knownNumber: Int? = null,
    /** The Chronicle's number, known or counted; null for a session that earned none. */
    val chronicleNumber: Int? = null,
    /** The number of the Chronicle this one was counted after only because of their numbers, or null. */
    val countedAfterNumber: Int? = null,
    /**
     * Set when the character had already earned this adventure's Chronicle (R2.12): a repeat. Unless a Replay
     * covers it, its XP, gold, access and rewards don't count.
     */
    val duplicate: DuplicateCredit? = null,
    /** Whether the user covered this repeat with a Replay, which lets the character earn its rewards normally. */
    val isReplayed: Boolean = false,
    /** The level of the pregen the session was played as (R2.13), or null when the character played it. */
    val pregenLevel: Int? = null,
    /**
     * The pregens' levels to offer for the session (R2.13): "Pregens are only 1/3/5" (Stephen, 2026-12-24), and of
     * those the adventure's. Another one marked before that was known still counts, so it stays on offer until the
     * player picks another. Empty where there is nothing to choose, as for GM credit and first editions.
     */
    val offeredPregenLevels: List<Int> = emptyList(),
    /** Whether the Guide lets a 1st-level character apply the credit at once below the range (R2.13). */
    val isPregenCredit: Boolean = false,
    /**
     * When the credit applies, should it reach the character below the level it waits for: the player's choice, or
     * the default.
     */
    val creditTiming: CreditTiming = CreditTiming.Held,
    /**
     * The level the credit waits for, or would have waited for had it not applied early; null when the character had
     * that level already.
     */
    val heldLevel: Int? = null,
    /**
     * Whether the credit waited for the character to reach a level: below the adventure's range, or below the
     * pregen's level (R2.6, R2.13).
     */
    val wasHeld: Boolean = false,
    /**
     * The level a held Chronicle still waits for, when the character hasn't reached it yet: nothing of it is credited
     * so far, though `xpLost` holds its XP out of the totals until then. Null once it applied.
     */
    val waitsForLevel: Int? = null
) {
    /**
     * Whether the level played at was below the adventure's level range (see "Applying Credit" in the Guide to
     * Organized Play). The level is still shown, marked, rather than hidden.
     */
    val isOutOfLevelRange: Boolean
        get() = counts && levels != null && levelWhenPlayed < levels.lowest

    /**
     * The title with the levels it is for after it, "#6-04: Sample Scenario (3–7)", or the plain title when its
     * levels aren't known.
     */
    val titleWithLevels: String
        get() = levels?.let { "${session.adventure.shownTitle} (${it.shortText})" } ?: session.adventure.shownTitle

    /** Whether the Guide's own choice for a 1st-level character is open: now, or held (R2.13). */
    val hasFirstLevelChoice: Boolean
        get() = heldLevel != null && isPregenCredit && levelWhenPlayed == 1

    /**
     * Whether the credit counts below the level the Guide holds it for, because the player says so. The app says it
     * in words wherever the session shows, for as long as it is so (Stephen, 2026-12-24).
     */
    val countsBelowLevel: Boolean
        get() = heldLevel != null && !wasHeld && !hasFirstLevelChoice

    /**
     * The level the gold field's hint is for (R5.2): the level played at, or a pregen's level; a pregen's Chronicle
     * given at once to a 1st-level character awards gold as if at 1st level (R2.13). Held GM credit is for the level
     * it applies at: "A GM's character receives credit for the level range they are in when the Chronicle is
     * applied". One that counts below its level is for the character's level, as the Guide's own early case is.
     */
    val goldLevel: Int
        get() {
            if (session.isGameMaster && wasHeld) return creditLevel
            val pregen = pregenLevel ?: return levelWhenPlayed
            val isForThePregen = wasHeld || (levelWhenPlayed > 1 && !countsBelowLevel)
            return if (isForThePregen) pregen else levelWhenPlayed
        }

    val id: String
        get() = session.id

    /** Whether paizo.com lists the session; false for one made from a chronicle sheet added ahead of it (R1.14). */
    val isReported: Boolean
        get() = session.isReported

    /** Whether the session's Chronicle counts: false for a repeat no Replay covers (R2.12). */
    val counts: Boolean
        get() = duplicate == null || isReplayed
}

/** The user's corrections for one session. */
@Serializable
data class SessionOverride(val track: Track? = null, val xp: Double? = null)

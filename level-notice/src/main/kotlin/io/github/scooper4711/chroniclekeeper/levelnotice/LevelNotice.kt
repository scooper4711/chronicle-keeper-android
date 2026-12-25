package io.github.scooper4711.chroniclekeeper.levelnotice

import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterLevel
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.progress.XPText
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.store.CharacterStore
import kotlin.math.abs

/**
 * The smallest difference in XP that tells: the cap at an adventure's highest level takes a hair less than a whole
 * number, and a slow-track quest gives half a point.
 */
private const val LEAST_XP = 0.1

/**
 * What changed for the player's characters when the app learned the levels of more adventures (#152): which sessions
 * count differently, and what that does to each character. It only tells; the choices are on each session's page.
 *
 * It compares two whole reckonings and reads only what each one wrote on its sessions, never a session's own levels,
 * so what follows from another session's change is found too.
 */
data class LevelNotice(
    /** Whom the changes are for, in the roster's order. */
    val characters: List<CharacterChange>
) {
    val isEmpty: Boolean
        get() = characters.isEmpty()

    /** Whether any XP waits that counted before, which the title and the introduction are about. */
    val hasWaitingXP: Boolean
        get() = characters.any { character -> character.sessions.any { it.waitsNow } }

    /** Whether any of the XP that waits can be a pregen's, by what its session's page offers. */
    internal val canBePregens: Boolean
        get() = characters.any { character -> character.sessions.any { it.waitsNow && it.offersPregens } }

    companion object {
        /** `before` is reckoned without the table of levels, `now` with it, from the same sessions and settings. */
        fun between(before: CharacterRoster, now: CharacterRoster): LevelNotice {
            val earlier = before.characters.associateBy { it.id }
            return LevelNotice(
                now.characters.mapNotNull { record -> earlier[record.id]?.let { CharacterChange.between(it, record) } }
            )
        }

        /**
         * Compares the account as it is with how the app reckoned it before it shipped with levels: from paizo.com's
         * descriptions alone. Called in the store's lane, as it reads what the store keeps there.
         */
        fun of(store: CharacterStore): LevelNotice = between(store.reckoned(LevelTable.empty), store.roster.value)
    }
}

/** One character's part of the notice. */
data class CharacterChange(
    val id: String,
    val name: String,
    /** "now level 2 instead of 3" or "now 4 XP less"; null when the total is what it was. */
    val total: String?,
    /** The sessions that count differently, newest first. */
    val sessions: List<SessionChange>
) {
    internal companion object {
        /** Null when nothing the player should know changed. */
        fun between(before: CharacterRecord, now: CharacterRecord): CharacterChange? {
            val earlier = before.sessions.associateBy { it.id }
            val sessions = now.sessions.mapNotNull { progress ->
                earlier[progress.id]?.let { SessionChange.between(it, progress) }
            }
            if (sessions.isEmpty()) return null
            return CharacterChange(now.id, now.name, total(before.level, now.level), sessions)
        }

        private fun total(before: CharacterLevel, now: CharacterLevel): String? {
            if (before.level != now.level) return "now level ${now.level} instead of ${before.level}"
            val difference = abs(before.xp - now.xp)
            if (difference <= LEAST_XP) return null
            return "now ${XPText.of(difference)} XP ${if (now.xp < before.xp) "less" else "more"}"
        }
    }
}

/** What a session's change comes to. */
sealed interface LevelEffect {
    /** Its XP counted, and now waits for this level. */
    data class Waits(val level: Int) : LevelEffect

    /** More of its XP is lost to the adventure's highest level. */
    data class Loses(val xp: Double) : LevelEffect

    /** More of its XP counts, as another session of the character changed. */
    data class Gains(val xp: Double) : LevelEffect

    /**
     * The pregen it is marked with isn't one of the adventure's levels, so the mark does nothing. Without it, the XP
     * can wait for a level where it didn't before.
     */
    data class DropsPregen(val level: Int, val levels: LevelRange, val waitsFor: Int?) : LevelEffect
}

/** One session that counts differently. */
data class SessionChange(
    val id: String,
    /** The adventure's title with its levels. */
    val title: String,
    val effect: LevelEffect,
    /** Whether its page has Played As, which it hasn't for GM credit, nor where no pregen fits the levels. */
    internal val offersPregens: Boolean
) {
    /** Whether its XP waits now and didn't before. */
    internal val waitsNow: Boolean
        get() = effect is LevelEffect.Waits || (effect is LevelEffect.DropsPregen && effect.waitsFor != null)

    internal companion object {
        fun between(before: SessionProgress, now: SessionProgress): SessionChange? = effect(before, now)?.let {
            SessionChange(now.id, now.titleWithLevels, it, offersPregens = now.offeredPregenLevels.isNotEmpty())
        }

        private fun effect(before: SessionProgress, now: SessionProgress): LevelEffect? {
            // First: it says why the session counts as it does now, and what to do about it.
            dropped(before, now)?.let { return it }
            val lost = now.xpLost - before.xpLost
            if (lost > LEAST_XP) return now.waitsForLevel?.let { LevelEffect.Waits(it) } ?: LevelEffect.Loses(lost)
            return if (lost < -LEAST_XP) LevelEffect.Gains(-lost) else null
        }

        private fun dropped(before: SessionProgress, now: SessionProgress): LevelEffect? {
            val pregen = before.pregenLevel ?: return null
            val levels = now.levels ?: return null
            if (now.pregenLevel != null) return null
            return LevelEffect.DropsPregen(pregen, levels, now.waitsForLevel.takeIf { before.waitsForLevel == null })
        }
    }
}

package io.github.scooper4711.chroniclekeeper.record.progress

import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming

/**
 * Applies every session's XP in the order the Guide to Organized Play's "Applying Credit" rules give it, not
 * simply the order played:
 *
 * - A session played within, or above, its adventure's own level range is applied immediately, in full, as
 *   it's played ("Normally, Chronicles are applied as soon as they are issued").
 * - A session played *below* its adventure's range is held (queued, in the order played) until the character's
 *   level reaches that range. Held sessions are then applied as a batch, in the order they were earned, each
 *   capped so it can't carry the character's level past that specific adventure's own highest level: "a
 *   character's level cannot exceed the level of any Chronicle applied to them, [so] any out-of-level
 *   Chronicles applied are lost."
 *
 * Swift passes the banked XP to the applying functions as `inout`; here `Bank` carries it, and the order number is
 * passed in as in the Swift.
 */
internal class CreditApplier(
    private val rules: CampaignRules,
    private val startingLevel: Int,
    private val levelOf: (Double) -> CharacterLevel
) {
    /** The XP banked so far: the Swift's `bankedXP` variable, shared by the functions that change it. */
    private class Bank(var xp: Double = 0.0)

    /** A session held until the character reaches its range, with its place in the list. */
    private class Held(val index: Int, val session: SessionProgress)

    /**
     * `sessions` is oldest first; the result keeps that same position for every session (so the date order the
     * caller expects is undisturbed), even though a held session's credit lands later, out of turn. Each
     * session's `applyOrder` records when its credit actually landed.
     */
    fun apply(sessions: List<SessionProgress>): List<SessionProgress> {
        val resolved = arrayOfNulls<SessionProgress>(sessions.size)
        val held = ArrayDeque<Held>()
        val bank = Bank()
        var order = 0

        for ((index, session) in sessions.withIndex()) {
            val before = levelOf(bank.xp)
            val holdLevel = holdLevel(session, before)
            if (!session.counts) {
                order += 1
                resolved[index] = notCounted(session, before, order, bank.xp)
            } else if (holdLevel != null && before.level < holdLevel) {
                held.addLast(Held(index, holding(session, before)))
            } else {
                order += 1
                resolved[index] = applyImmediately(session, before, order, bank)
            }
            while (held.isNotEmpty() && isEligible(held.first().session, bank.xp)) {
                val next = held.removeFirst()
                order += 1
                resolved[next.index] = applyHeld(next.session, order, bank)
            }
        }
        for (leftover in held) {
            order += 1
            resolved[leftover.index] = neverReached(leftover.session, order, bank.xp)
        }
        return resolved.filterNotNull()
    }

    private fun isEligible(session: SessionProgress, bankedXP: Double): Boolean {
        val level = holdLevel(session, before = null) ?: return true
        return levelOf(bankedXP).level >= level
    }

    /**
     * The level a session's credit waits for: the adventure's lowest, or a pregen's level when higher (R2.13). A
     * credit given to a 1st-level character applies at once when its timing says so; null when nothing is waited
     * for.
     */
    private fun holdLevel(session: SessionProgress, before: CharacterLevel?): Int? {
        val range = AdventureClassifier.levelRange(session.session.adventure) ?: return null
        if (before?.level == 1 && session.creditTiming == CreditTiming.AtOnce) return null
        return maxOf(session.pregenLevel ?: range.lowest, range.lowest)
    }

    private fun holding(session: SessionProgress, before: CharacterLevel): SessionProgress =
        session.copy(levelWhenPlayed = before.level, isOutOfLevelRange = isBelowRange(session, before), wasHeld = true)

    private fun isBelowRange(session: SessionProgress, before: CharacterLevel): Boolean =
        AdventureClassifier.levelRange(session.session.adventure)?.let { before.level < it.lowest } ?: false

    private fun applyImmediately(
        session: SessionProgress,
        before: CharacterLevel,
        order: Int,
        bank: Bank
    ): SessionProgress {
        // Only a credit given at once to a 1st-level character applies below the range (R2.13).
        val played = session.copy(levelWhenPlayed = before.level, isOutOfLevelRange = isBelowRange(session, before))
        val credited = creditedAt(played, before)
        bank.xp += credited.xp
        return credited.copy(totalXP = bank.xp, applyOrder = order)
    }

    /**
     * Applies one held session now that the character has caught up to its range, capping it at the adventure's
     * own highest level: the excess, if any, is lost. The credited level and progress are where the character
     * was walking in, before this session's own XP is added, not where it leaves them.
     */
    private fun applyHeld(session: SessionProgress, order: Int, bank: Bank): SessionProgress {
        val credited = creditedAt(session, levelOf(bank.xp))
        val range = AdventureClassifier.levelRange(session.session.adventure)
        if (range == null) {
            bank.xp += credited.xp
            return credited.copy(totalXP = bank.xp, applyOrder = order)
        }
        val start = rules.startingLevel(startingLevel)
        val ceiling = (range.highest + 1 - start).toDouble() * rules.xpPerLevel - LEVEL_CAP_EPSILON
        val applied = maxOf(0.0, minOf(credited.xp, ceiling - bank.xp))
        bank.xp += applied
        return credited.copy(xpLost = credited.xp - applied, totalXP = bank.xp, applyOrder = order)
    }

    /** A second copy of a Chronicle the character already earned (R2.12): none of its XP is banked. */
    private fun notCounted(
        session: SessionProgress,
        before: CharacterLevel,
        order: Int,
        bankedXP: Double
    ): SessionProgress {
        val credited = creditedAt(session.copy(levelWhenPlayed = before.level), before)
        return credited.copy(xpLost = credited.xp, totalXP = bankedXP, applyOrder = order)
    }

    /** A held session the character hasn't caught up to yet: its credit isn't banked, and waits for that level. */
    private fun neverReached(session: SessionProgress, order: Int, bankedXP: Double): SessionProgress {
        val level = holdLevel(session, before = null)
        val credited = if (level != null) session.copy(creditLevel = level, waitsForLevel = level) else session
        return credited.copy(xpLost = credited.xp, totalXP = bankedXP, applyOrder = order)
    }

    private fun creditedAt(session: SessionProgress, level: CharacterLevel): SessionProgress =
        session.copy(creditLevel = level.level, creditProgress = level.xpIntoLevel)

    private companion object {
        /**
         * Comfortably smaller than the smallest XP award (a slow-track quest's half point), so the ceiling above
         * excludes the next level's first XP value without excluding any real award just below it.
         */
        const val LEVEL_CAP_EPSILON = 0.000_001
    }
}

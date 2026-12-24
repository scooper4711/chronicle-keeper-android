package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming

/**
 * When a session below the level its credit waits for applies (`CreditTimingMenu`, R2.13): held until that level, as
 * the Guide says, or when it was played. A pregen's Chronicle or GM credit given to a 1st-level character has the
 * Guide's own choice instead: now, with gold as if at 1st level, or held.
 */
data class CreditTimingState(
    /** "Now, at level 1", "When played" or "Held until level 3". */
    val label: String,
    val choices: List<CreditTimingChoice>
) {
    companion object {
        /**
         * Whether the session has the choice: one that is or was held, or counts below its level. A pregen's
         * Chronicle applied at once has it below the adventure's range, or where the range isn't known, since only
         * the player can tell there (Apple #265).
         */
        fun offers(progress: SessionProgress): Boolean {
            if (progress.wasHeld || progress.countsBelowLevel || progress.isOutOfLevelRange) return true
            val isRangeKnown = AdventureClassifier.levelRange(progress.session.adventure) != null
            return progress.hasFirstLevelChoice && !isRangeKnown
        }

        /** The menu for a session that has the choice (`offers`); null for any other. */
        fun of(progress: SessionProgress): CreditTimingState? {
            val level = progress.heldLevel?.takeIf { offers(progress) } ?: return null
            val isFirstLevel = progress.hasFirstLevelChoice
            // What "not held" means here.
            val early = if (isFirstLevel) CreditTiming.AtOnce else CreditTiming.WhenPlayed
            val label = when {
                progress.wasHeld -> "Held until level $level"
                isFirstLevel -> "Now, at level 1"
                else -> "When played"
            }
            val earlyText = if (isFirstLevel) "Now, at Level 1" else "When Played"
            return CreditTimingState(
                label,
                listOf(
                    CreditTimingChoice(earlyText, early, !progress.wasHeld),
                    CreditTimingChoice("Hold Until Level $level", CreditTiming.Held, progress.wasHeld)
                )
            )
        }
    }
}

/** One choice of the "Applies" menu. */
data class CreditTimingChoice(val text: String, val timing: CreditTiming, val isChecked: Boolean)

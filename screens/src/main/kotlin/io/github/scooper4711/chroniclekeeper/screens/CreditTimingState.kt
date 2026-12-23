package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming

/**
 * When a credit given to a 1st-level character below the adventure's range applies (`CreditTimingMenu`, R2.13):
 * now, with gold as if at 1st level, or held until the level it would wait for. GM credit counts as a pregen at the
 * adventure's lowest level, so both have the choice.
 */
data class CreditTimingState(
    /** "Now, at level 1" or "Held until level 3". */
    val label: String,
    val choices: List<CreditTimingChoice>
) {
    companion object {
        /**
         * Whether the session has the choice: one that can have it, which reached the character at 1st level below
         * the adventure's range.
         */
        fun offers(progress: SessionProgress): Boolean =
            progress.creditTiming != null && progress.levelWhenPlayed == 1 && progress.isOutOfLevelRange

        /** The menu for a session that has the choice (`offers`); null for any other. */
        fun of(progress: SessionProgress): CreditTimingState? {
            // The Swift's picker reads a missing timing as held; `offers` rules a missing one out, so none is read.
            val chosen = progress.creditTiming?.takeIf { offers(progress) } ?: return null
            val held = heldLevel(progress)
            val label = if (chosen == CreditTiming.AtOnce) "Now, at level 1" else "Held until level $held"
            val choices = listOf(
                CreditTimingChoice("Now, at Level 1", CreditTiming.AtOnce, chosen == CreditTiming.AtOnce),
                CreditTimingChoice("Hold Until Level $held", CreditTiming.Held, chosen == CreditTiming.Held)
            )
            return CreditTimingState(label, choices)
        }

        /** The level a held credit waits for: the adventure's lowest, or a pregen's level when higher. */
        private fun heldLevel(progress: SessionProgress): Int {
            val lowest = AdventureClassifier.levelRange(progress.session.adventure)?.lowest ?: 1
            return maxOf(progress.pregenLevel ?: lowest, lowest)
        }
    }
}

/** One choice of the "Applies" menu. */
data class CreditTimingChoice(val text: String, val timing: CreditTiming, val isChecked: Boolean)

package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress
import java.util.Locale

/**
 * The line under an adventure's title in the ledger (R5.16, `LedgerLevelText`): the level it was played or credited
 * at, and the level it took the character to, which the purchases below it are checked against.
 */
object LedgerLevelText {
    /** Null for GM credit that doesn't count: nobody played it, and it was credited nowhere. */
    fun of(progress: SessionProgress, levelAfter: Int): String? {
        val played = played(progress)
        // A repeat no Replay covers gives nothing (R5.12), so it says only how it was played.
        if (!progress.counts) return played?.let { sentence(it) }
        progress.waitsForLevel?.let { return sentence(played, "waits for level $it") }
        return sentence(
            played,
            if (isCreditedElsewhere(progress)) "credited at level ${progress.creditLevel}" else null,
            if (levelAfter > progress.creditLevel) "reached level $levelAfter" else null
        )
    }

    /** Null for GM credit, which nobody played this character for. */
    private fun played(progress: SessionProgress): String? = when {
        progress.session.isGameMaster -> null
        progress.pregenLevel != null -> "played as a level ${progress.pregenLevel} pregen"
        else -> "played at level ${progress.levelWhenPlayed}"
    }

    /** Whether the level the credit landed at has to be said: the words about playing don't name it. */
    private fun isCreditedElsewhere(progress: SessionProgress): Boolean {
        // The character sat at the table only when it wasn't a pregen or the GM's credit.
        val hasOwnLevel = progress.pregenLevel == null && !progress.session.isGameMaster
        return !hasOwnLevel || progress.creditLevel != progress.levelWhenPlayed
    }

    private fun sentence(vararg parts: String?): String =
        parts.filterNotNull().joinToString(", ").replaceFirstChar { it.titlecase(Locale.ROOT) }
}

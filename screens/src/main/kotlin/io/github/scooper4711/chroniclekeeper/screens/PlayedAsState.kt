package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.SessionProgress

/**
 * Who played the session (`PlayedAsMenu`): the character, or a pregen of one of the levels offered (R2.13). The
 * credit of a pregen's Chronicle waits for the character to reach the pregen's level, unless the character is at
 * 1st level.
 */
data class PlayedAsState(
    /** "This character" or "A level 3 pregen". */
    val label: String,
    val choices: List<PlayedAsChoice>
) {
    companion object {
        const val THIS_CHARACTER = "This Character"

        /** The menu with a pregen of each level on offer; null for a session with none to choose from. */
        fun of(progress: SessionProgress): PlayedAsState? {
            val levels = progress.offeredPregenLevels.ifEmpty { return null }
            val chosen = progress.pregenLevel
            val choices = listOf(PlayedAsChoice(THIS_CHARACTER, null, chosen == null)) +
                levels.map { PlayedAsChoice("A Level $it Pregen", it, it == chosen) }
            return PlayedAsState(chosen?.let { "A level $it pregen" } ?: "This character", choices)
        }
    }
}

/** One choice of the "Played As" menu: the character itself (`level` null) or a pregen of that level. */
data class PlayedAsChoice(val text: String, val level: Int?, val isChecked: Boolean)

package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.FactionAbbreviation
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import io.github.scooper4711.chroniclekeeper.record.rules.CampaignRules
import io.github.scooper4711.chroniclekeeper.record.rules.ReputationLadder
import io.github.scooper4711.chroniclekeeper.record.rules.reputationLadder

/** Paizo's own reputation and Fame totals, as the Summary tab shows them (`ReputationGrid`). */
data class ReputationState(
    /** The factions in the site's order, then the campaign-wide totals. */
    val tiles: List<ReputationTileState>,
    /** The campaign gives statuses (R2.10), so every tile has room for a status line and the grid stays even. */
    val hasStatuses: Boolean,
    /** Said instead of the tiles when paizo.com has shown none; null otherwise. */
    val emptyNote: String?,
    /**
     * The one line the section shows when folded, "EA 12 · GA 4 · Fame 56"; the empty note when there is one,
     * since a folded section with nothing to say still says why.
     */
    val folded: String,
    /** The folded line for the screen reader, with the full names: "Envoy's Alliance 12, Grand Archive 4, Fame 56". */
    val foldedDescription: String
) {
    companion object {
        const val EMPTY_NOTE = "paizo.com shows no reputation for this character yet."

        /**
         * The narrowest a tile gets, in dp. The Swift's adaptive grid asks 112 of a painted tile and 150 of a plain
         * one; this takes less, so that three tiles fit across a phone 360 dp wide with the page's margins.
         */
        const val MINIMUM_TILE_WIDTH = 96

        /** The space between tiles, in dp. */
        const val GAP = 12

        /** How many tiles fit across `widthDp`: the grid wraps, and one is the least. */
        fun columns(widthDp: Int): Int = maxOf(1, (widthDp + GAP) / (MINIMUM_TILE_WIDTH + GAP))

        /** The factions and the standing by their full names, as the Swift's folded line's accessibility label. */
        private fun spoken(summary: CharacterSummary): String =
            (summary.factions + summary.standing).joinToString(", ") { "${it.name} ${it.value}" }

        fun of(summary: CharacterSummary, rules: CampaignRules): ReputationState {
            val ladder = rules.reputationLadder
            val factions = summary.factions.map { ReputationTileState.of(it, ladder) }
            val standing = summary.standing.map { ReputationTileState.of(it, ReputationLadder.none) }
            val emptyNote = if (factions.isEmpty() && standing.isEmpty()) EMPTY_NOTE else null
            return ReputationState(
                tiles = factions + standing,
                hasStatuses = !ladder.isEmpty,
                emptyNote = emptyNote,
                folded = emptyNote ?: FactionAbbreviation.summary(summary),
                foldedDescription = emptyNote ?: spoken(summary)
            )
        }
    }
}

/** A tile: the number, the faction's name and the status the reputation has earned ("Liked"; empty for none). */
data class ReputationTileState(
    val number: String,
    val name: String,
    val status: String,
    /** "12 more to Admired": the Swift's help and hint. Empty at the top, and where the campaign has no statuses. */
    val hint: String,
    val mark: FactionMark
) {
    companion object {
        fun of(value: NamedValue, ladder: ReputationLadder) = ReputationTileState(
            number = value.value.toString(),
            name = value.name,
            status = ladder.status(value.value),
            hint = ladder.distanceToNextStatus(value.value),
            mark = FactionMark.of(value.name)
        )
    }
}

/**
 * What stands for a faction on its tile (`FactionSymbol`). The Swift draws Paizo's symbols and, for Fame, a rosette;
 * Android ships no faction art yet, so Fame gets a star and every other name its first letters in a circle.
 */
sealed interface FactionMark {
    data object Fame : FactionMark

    data class Initials(val letters: String) : FactionMark

    companion object {
        fun of(name: String): FactionMark = if (name == "Fame") Fame else Initials(BrowserText.initials(name))
    }
}

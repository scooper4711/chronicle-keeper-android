package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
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
    val emptyNote: String?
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

        fun of(summary: CharacterSummary, rules: CampaignRules): ReputationState {
            val ladder = rules.reputationLadder
            val factions = summary.factions.map { ReputationTileState.of(it, ladder) }
            val standing = summary.standing.map { ReputationTileState.of(it, ReputationLadder.none) }
            return ReputationState(
                tiles = factions + standing,
                hasStatuses = !ladder.isEmpty,
                emptyNote = if (factions.isEmpty() && standing.isEmpty()) EMPTY_NOTE else null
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

package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.progress.UnreportedText
import io.github.scooper4711.chroniclekeeper.record.rewards.ClaimableReward
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRecord

/**
 * What the adventures table shows (`AdventuresTable`): every session the character has, with the track each one
 * counted on and the XP it gave, in the site's order or in the order credit was banked.
 */
data class AdventuresState(
    /** "Adventures (12)", or "Adventures (12 · 2 not reported)". */
    val title: String,
    /** The site's own order, newest first. */
    private val byDate: List<AdventureRowState>,
    /** The order credit was banked (`SessionProgress.applyOrder`). */
    private val byLevel: List<AdventureRowState>
) {
    /** Said instead of the table when paizo.com lists no session for the character. */
    val emptyNote: String?
        get() = if (byDate.isEmpty()) EMPTY_NOTE else null

    /** The rows in the order `sort` asks for. */
    fun rows(sort: AdventureSort): List<AdventureRowState> = if (sort == AdventureSort.Level) byLevel else byDate

    companion object {
        const val EMPTY_NOTE = "No sessions on paizo.com yet."

        /**
         * The narrowest a section, in dp, that gets the five columns. The Swift keeps the five columns wherever the
         * horizontal size class isn't compact, which has no width of its own; 600 is Material's compact limit.
         */
        const val WIDE_FROM = 600

        /** Whether a section `widthDp` wide gets the five columns; narrower, each session gets two lines. */
        fun isWide(widthDp: Int): Boolean = widthDp >= WIDE_FROM

        /** `claimable` is what the character may claim; each row carries the rewards its session earned. */
        fun of(record: CharacterRecord, claimable: List<ClaimableReward> = emptyList()): AdventuresState {
            val rows = record.sessions.map {
                AdventureRowState.of(it, record).copy(claimable = ClaimText.forSession(claimable, it.id))
            }
            // The Swift's `sorted` isn't stable and Kotlin's is: sessions with one apply order keep the site's order.
            val applied = rows.sortedBy { it.applyOrder }
            return AdventuresState(UnreportedText.adventuresTitle(record), rows, applied)
        }
    }
}

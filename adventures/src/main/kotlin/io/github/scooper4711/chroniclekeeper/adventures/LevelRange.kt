package io.github.scooper4711.chroniclekeeper.adventures

import kotlinx.serialization.Serializable

/** The character levels an adventure is designed for. The lower number is always `lowest`. */
@ConsistentCopyVisibility
@Serializable
data class LevelRange private constructor(val lowest: Int, val highest: Int) {
    fun contains(level: Int): Boolean = level in lowest..highest

    val displayText: String
        get() = if (lowest == highest) "Level $lowest" else "Levels $lowest\u2013$highest"

    /**
     * The levels worded as a product description words them, so `AdventureLevels.inText` reads them back:
     * the description of an adventure the app knows only from a catalog.
     */
    val summaryText: String
        get() = if (lowest == highest) "Designed for level $lowest" else "Designed for levels $lowest\u2013$highest"

    /** The bare numbers, for after a title: "3–7", or "1" for a single level. */
    val shortText: String
        get() = if (lowest == highest) "$lowest" else "$lowest\u2013$highest"

    companion object {
        /** The two levels in either order. */
        operator fun invoke(lowest: Int, highest: Int): LevelRange =
            LevelRange(minOf(lowest, highest), maxOf(lowest, highest))
    }
}

package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.DescribedLevels
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference

/**
 * The one place that says which levels an adventure is for (#152). Ask a session's `SessionProgress.levels`, or an
 * `AdventureEntry`, where there is one.
 */
internal object AdventureLevels {
    /** The levels paizo.com's description gives; null when it gives none. */
    fun range(adventure: AdventureReference): LevelRange? = DescribedLevels.inText(adventure.summary)
}

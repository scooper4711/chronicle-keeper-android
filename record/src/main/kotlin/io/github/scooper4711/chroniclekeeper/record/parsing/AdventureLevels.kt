package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.DescribedLevels
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.LevelTable
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign

/**
 * The one place that says which levels an adventure is for (#152). Ask a session's `SessionProgress.levels`, or an
 * `AdventureEntry`, where there is one.
 */
internal object AdventureLevels {
    /**
     * paizo.com's description where it gives the levels, else the table the app ships with; null when neither does.
     */
    fun range(
        adventure: AdventureReference,
        campaign: Campaign,
        table: LevelTable = LevelTable.bundled
    ): LevelRange? = DescribedLevels.inText(adventure.summary) ?: table.levels(adventure.title, campaign.shortName)
}

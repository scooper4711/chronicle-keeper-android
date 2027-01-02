package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.AdventureCode
import io.github.scooper4711.chroniclekeeper.adventures.AdventureKind
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSessionFields
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import io.github.scooper4711.chroniclekeeper.record.progress.ProgressCalculator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AdventureClassifierTest {
    private fun adventure(title: String, summary: String = ""): AdventureReference =
        AdventureReference(productID = "", title = title, summary = summary)

    private fun titleWithLevels(adventure: AdventureReference): String {
        val session = PlayedSession(PlayedSessionFields(adventure = adventure))
        return ProgressCalculator(Campaign.Pathfinder2).progress(session, CharacterSettings()).titleWithLevels
    }

    @Test
    fun levelRange() {
        val cases = listOf(
            Triple("designed for 1st- through 4th-level characters", 1, 4),
            Triple("designed for 7th- through 10th-level characters", 7, 10),
            Triple("designed for levels 1\u20138 (subtiers 1-2, 3-6, 7-8)", 1, 8),
            Triple("designed for levels 3\u20136 (subtiers 3\u20134 and 5\u20136)", 3, 6),
            Triple("A Pathfinder Bounty designed for 3rd-level characters", 3, 3),
            Triple("A Pathfinder Society adventure for 5th-6th level characters, playable in 2-3 hours.", 5, 6),
            Triple("designed for 5th to 9th level characters (Tiers: 5\u20136 and 8\u20139).", 5, 9),
            Triple("A Pathfinder Society Scenario for characters of 3rd to 7th level (Tier 3\u20137).", 3, 7),
            Triple("designed for 12th level characters (Tier: 12).", 12, 12),
            Triple("A Pathfinder Society Scenario designed for Levels 7\u201311.", 7, 11),
            Triple("A Pathfinder Society Scenario designed for level 1-2.", 1, 2),
            Triple("A Pathfinder Society Scenario designed for level 5 pregenerated characters.", 5, 5),
        )
        for ((summary, lowest, highest) in cases) {
            val levels = AdventureLevels.range(adventure("", summary), Campaign.Pathfinder2)
            assertEquals(LevelRange(lowest, highest), levels, summary)
        }
    }

    @Test
    fun titleWithLevels() {
        val cases = listOf(
            Triple(
                "#5-19: Sample Gathering", "designed for levels 3\u20137 (subtiers 3\u20134 and 5\u20137)",
                "#5-19: Sample Gathering (3\u20137)"
            ),
            Triple(
                "Pathfinder Bounty #19: Sample Wake", "A Pathfinder Bounty designed for 1st-level characters",
                "Pathfinder Bounty #19: Sample Wake (1)"
            ),
            Triple("Starfinder Free RPG Day", "", "Starfinder Free RPG Day"),
        )
        for ((title, summary, expected) in cases) {
            assertEquals(expected, titleWithLevels(adventure(title, summary)), title)
        }
    }

    @Test
    fun noLevelRangeWithoutADescription() {
        assertNull(AdventureLevels.range(adventure("Starfinder Free RPG Day"), Campaign.Starfinder1))
    }

    @Test
    fun code() {
        val cases = listOf(
            "PFS(2ed) #7-16: A Sample Journey" to "7-16",
            "Starfinder Society Scenario #1-10: Rites" to "1-10",
            "Pathfinder Society Scenario #5\u201317: Fate of the Sample" to "5-17",
            "Pathfinder Quest (Series 2) #15: Name" to "Quest 15",
            "Pathfinder Bounty #19: Sample Tidings" to "Bounty 19",
        )
        for ((title, code) in cases) {
            assertEquals(code, AdventureClassifier.code(adventure(title)), title)
        }
    }

    /** The title made from a code reads back as that code and as the right kind, like one of paizo.com's own. */
    @Test
    fun aTitleFromACodeReadsBackAsTheCode() {
        val cases = listOf(
            Triple("6-04", "#6-04", AdventureKind.Scenario),
            Triple("Quest 14", "Quest #14", AdventureKind.QuestSeries2),
            Triple("Quest 3", "Quest #3", AdventureKind.QuestSeries1),
            Triple("Bounty 19", "Bounty #19", AdventureKind.Bounty),
        )
        for ((code, title, kind) in cases) {
            val adventure = adventure(AdventureCode.title(code))
            assertEquals(title, adventure.title)
            assertEquals(code, AdventureClassifier.code(adventure))
            assertEquals(code, AdventureCode.typed(code))
            assertEquals(kind, AdventureClassifier.kind(adventure), code)
        }
    }
}

package io.github.scooper4711.chroniclekeeper.adventures

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdventureKindReaderTest {
    @Test
    fun kindFromTheSummary() {
        val cases = listOf(
            "A Pathfinder Society Scenario designed for 1st- through 4th-level characters" to AdventureKind.Scenario,
            "A Pathfinder Society Special designed for 1st- through 8th-level characters" to AdventureKind.Scenario,
            "A Pathfinder Society Quest designed for levels 1-4 (Subtiers 1-2 and 3-4)" to AdventureKind.QuestSeries1,
            "A Pathfinder Bounty designed for 1st-level characters" to AdventureKind.Bounty,
            "A Starfinder Society Scenario designed for 1st- through 2nd-level characters" to AdventureKind.Scenario,
        )
        for ((summary, kind) in cases) {
            assertEquals(kind, AdventureKindReader.kind("Anything", summary), summary)
        }
    }

    @Test
    fun kindFromTheTitle() {
        val cases = listOf(
            "#5-19: Sample Gathering" to AdventureKind.Scenario,
            "Intro: Year of Sample Wonder" to AdventureKind.Scenario,
            "Pathfinder Bounty #19: Sample Tidings" to AdventureKind.Bounty,
            "Pathfinder Quest (Series 2) #15: Something" to AdventureKind.QuestSeries2,
            "Quest #14: Something" to AdventureKind.QuestSeries2,
            "Quest #3: Something" to AdventureKind.QuestSeries1,
            "Some Adventure Path Volume" to AdventureKind.Adventure,
            "Starfinder Free RPG Day" to AdventureKind.Other,
        )
        for ((title, kind) in cases) {
            assertEquals(kind, AdventureKindReader.kind(title, ""), title)
        }
    }

    @Test
    fun seriesTwoQuestSummaryKeepsTheSeriesFromTheTitle() {
        val quest = Pair("Pathfinder Quest (Series 2) #15", "A Pathfinder Society Quest designed for levels 1-4")
        assertEquals(AdventureKind.QuestSeries2, AdventureKindReader.kind(quest.first, quest.second))
    }

    @Test
    fun aNumberedQuestIsAQuestWhateverItsDescriptionCallsIt() {
        val quest = Pair(
            "Pathfinder Quest (Series 2) #26: Sample Plea",
            "A Pathfinder Society Scenario designed for 1st- through 4th-level characters, playable in 2-3 hours."
        )
        assertEquals(AdventureKind.QuestSeries2, AdventureKindReader.kind(quest.first, quest.second))
        val scenario = Pair(
            "#3-09: The Quest for Sample Treasure\u2014Part I",
            "A Pathfinder Society Scenario designed for Levels 1\u20135."
        )
        assertEquals(AdventureKind.Scenario, AdventureKindReader.kind(scenario.first, scenario.second))
    }

    @Test
    fun aScenarioNamedForAQuestAndPlayedAtAConventionIsStillAScenario() {
        val scenario = Pair(
            "#3-09: The Quest for Sample Treasure\u2014Part I - [Some Con] PFS #3-09: " +
                "The Quest for Sample Treasure\u2014Part I",
            "A Pathfinder Society Scenario designed for Levels 1\u20135."
        )
        assertEquals(AdventureKind.Scenario, AdventureKindReader.kind(scenario.first, scenario.second))
        assertEquals("3-09", AdventureCode.inText(scenario.first))
        val published = AdventureKindReader.kindOfPublished("#3-09: The Quest for Sample Treasure\u2014Part I")
        assertEquals(AdventureKind.Scenario, published)
    }

    @Test
    fun tellsAPublishedAdventuresKindFromItsTitle() {
        val cases = listOf(
            "#7-01: Intro: Year of Sample's Spark" to AdventureKind.Scenario,
            "Intro #1: The Sample Confirmation" to AdventureKind.Scenario,
            "Quest #9: Sample Origins" to AdventureKind.QuestSeries1,
            "Bounty #10: Sample Roundup" to AdventureKind.Bounty,
            "Adventure: The Fall of Sample Stone, Part 2: The Sample Request" to AdventureKind.Adventure,
            "AP 175: Quest for the Sample Flame, Part 1: Sample Moon" to AdventureKind.Adventure,
            "Mod: We Be Sample!" to AdventureKind.Adventure,
            "One-Shot #1: Sample Waves" to AdventureKind.Other
        )
        for ((title, kind) in cases) {
            assertEquals(kind, AdventureKindReader.kindOfPublished(title), title)
        }
    }

    @Test
    fun `adventure kinds have names`() {
        assertEquals(
            listOf("Scenario", "Quest", "Quest", "Bounty", "Adventure", "Other"),
            AdventureKind.entries.map { it.displayName }
        )
        assertTrue(AdventureKind.Bounty.isRepeatable)
        assertFalse(AdventureKind.Scenario.isRepeatable)
    }
}

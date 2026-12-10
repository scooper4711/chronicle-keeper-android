package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.AdventureReference
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AdventureClassifierTest {
    private fun adventure(title: String, summary: String = ""): AdventureReference =
        AdventureReference(productID = "", title = title, summary = summary)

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
            assertEquals(kind, AdventureClassifier.kind(adventure("Anything", summary)), summary)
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
            assertEquals(kind, AdventureClassifier.kind(adventure(title)), title)
        }
    }

    @Test
    fun seriesTwoQuestSummaryKeepsTheSeriesFromTheTitle() {
        val quest = adventure("Pathfinder Quest (Series 2) #15", "A Pathfinder Society Quest designed for levels 1-4")
        assertEquals(AdventureKind.QuestSeries2, AdventureClassifier.kind(quest))
    }

    @Test
    fun aNumberedQuestIsAQuestWhateverItsDescriptionCallsIt() {
        val quest = adventure(
            "Pathfinder Quest (Series 2) #26: Sample Plea",
            "A Pathfinder Society Scenario designed for 1st- through 4th-level characters, playable in 2-3 hours."
        )
        assertEquals(AdventureKind.QuestSeries2, AdventureClassifier.kind(quest))
        val scenario = adventure(
            "#3-09: The Quest for Sample Treasure\u2014Part I",
            "A Pathfinder Society Scenario designed for Levels 1\u20135."
        )
        assertEquals(AdventureKind.Scenario, AdventureClassifier.kind(scenario))
    }

    @Test
    fun aScenarioNamedForAQuestAndPlayedAtAConventionIsStillAScenario() {
        val scenario = adventure(
            "#3-09: The Quest for Sample Treasure\u2014Part I - [Some Con] PFS #3-09: " +
                "The Quest for Sample Treasure\u2014Part I",
            "A Pathfinder Society Scenario designed for Levels 1\u20135."
        )
        assertEquals(AdventureKind.Scenario, AdventureClassifier.kind(scenario))
        assertEquals("3-09", AdventureClassifier.code(scenario))
        val published = AdventureClassifier.kindOfPublished("#3-09: The Quest for Sample Treasure\u2014Part I")
        assertEquals(AdventureKind.Scenario, published)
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
            assertEquals(LevelRange(lowest, highest), AdventureClassifier.levelRange(adventure("", summary)), summary)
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
            assertEquals(expected, adventure(title, summary).titleWithLevels, title)
        }
    }

    @Test
    fun noLevelRangeWithoutADescription() {
        assertNull(AdventureClassifier.levelRange(adventure("Starfinder Free RPG Day")))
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

    /** The title lines of chronicle sheets, as the seasons print them and as text recognition may give them. */
    @Test
    fun codeFromASheetsTitle() {
        val cases = listOf(
            "Pathfinder Society Scenario #1\u201300:" to "1-00",
            "Scenario #2-13:" to "2-13",
            "Scenario # 6-04" to "6-04",
            "Scenario #1\u201404" to "1-04",
            "Pathfinder Society 8-01: Intro to the Sample Year" to "8-01",
            "Quest #22" to "Quest 22",
            "Bounty #19:" to "Bounty 19",
        )
        for ((text, code) in cases) {
            assertEquals(code, AdventureClassifier.codeInText(text), text)
        }
    }

    @Test
    fun textWithoutACode() {
        val texts = listOf(
            "Pathfinder Society Intro: Year of Sample Influence", "Intro #1:", "Character Chronicle #", ""
        )
        for (text in texts) {
            assertNull(AdventureClassifier.codeInText(text), "\"$text\"")
        }
    }

    /** A scenario number as the user types it for a sheet added ahead of its report (R1.14). */
    @Test
    fun codeAsTyped() {
        val cases = listOf(
            "6-04" to "6-04", "#6-4" to "6-04", " 6 \u2013 04 " to "6-04", "1-00" to "1-00",
            "quest 14" to "Quest 14", "Quest #14" to "Quest 14", "BOUNTY19" to "Bounty 19",
            "Pathfinder Society Scenario #2-13:" to "2-13",
        )
        for ((text, code) in cases) {
            assertEquals(code, AdventureClassifier.codeTyped(text), "\"$text\"")
        }
    }

    @Test
    fun typedTextThatIsNoScenarioNumber() {
        for (text in listOf("", "six", "6", "6-04b", "Quest", "Module 3")) {
            assertNull(AdventureClassifier.codeTyped(text), "\"$text\"")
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
            val adventure = adventure(AdventureClassifier.titleForCode(code))
            assertEquals(title, adventure.title)
            assertEquals(code, AdventureClassifier.code(adventure))
            assertEquals(code, AdventureClassifier.codeTyped(code))
            assertEquals(kind, AdventureClassifier.kind(adventure), code)
        }
    }

    @Test
    fun aCodeOfNoKnownShapeIsItsOwnTitle() {
        assertEquals("Special", AdventureClassifier.titleForCode("Special"))
    }
}

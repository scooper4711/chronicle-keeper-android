package io.github.scooper4711.chroniclekeeper.record.catalog

import io.github.scooper4711.chroniclekeeper.adventures.CoverTable
import io.github.scooper4711.chroniclekeeper.adventures.LevelRange
import io.github.scooper4711.chroniclekeeper.adventures.WarhornName
import io.github.scooper4711.chroniclekeeper.record.SessionFactory
import io.github.scooper4711.chroniclekeeper.record.models.AdventureKind
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.parsing.AdventureClassifier
import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WarhornScenarioTest {
    private fun adventure(listed: Listed): PublishedAdventure = assertNotNull(listed.scenario().adventure)

    @Test
    fun aScenarioBecomesAnAdventure() {
        val listed = Listed(
            name = "PFS2 6-04: Sample Scenario 4", levels = listOf(3, 6), tags = listOf("Metaplot"),
            cover = "https://cdn.paizo.com/cover.jpg"
        )
        val entry = AdventureEntry.published(adventure(listed))
        assertEquals("#6-04: Sample Scenario 4", entry.title)
        assertEquals("6-04", entry.code)
        assertEquals(Campaign.Pathfinder2, entry.campaign)
        assertEquals(AdventureKind.Scenario, entry.kind)
        assertEquals(LevelRange(3, 6), entry.levelRange)
        assertFalse(entry.isRepeatable)
        assertEquals("https://cdn.paizo.com/cover.jpg", entry.coverArt)
    }

    @Test
    fun aCoverKeptOutsidePaizoAndWarhornIsLeftOut() {
        val listed = Listed(name = "PFS2 6-04: Sample Scenario 4", cover = "https://i.imgur.com/cover.png")
        assertNull(adventure(listed).coverArt)
    }

    @Test
    fun spellsTitlesTheWayTheSessionsTabDoes() {
        val cases = listOf(
            "PF2 Bounty 10: Sample Roundup" to "Bounty #10: Sample Roundup",
            "PFS2 Quest (Series 2) #14: The Sample Challenge\u2019s End" to
                "Quest (Series 2) #14: The Sample Challenge\u2019s End",
            "PFS2 Intro 1: The Sample Confirmation" to "Intro #1: The Sample Confirmation",
            "SF1 One-Shot #1: Sample Band" to "One-Shot #1: Sample Band",
            "PFS Special: Sample Ruins, Level 1: The Sample Grave" to
                "Special: Sample Ruins, Level 1: The Sample Grave",
            "PFS1 4-EX: Day of the Sample" to "#4-EX: Day of the Sample",
            "SFS1 1-16: Sample Dreams" to "#1-16: Sample Dreams",
            "Sample Starter Box: Secrets of the Sample Star" to "Sample Starter Box: Secrets of the Sample Star"
        )
        for ((name, title) in cases) {
            assertEquals(title, WarhornName.paizoTitle(name), name)
        }
    }

    @Test
    fun readsTheCodeAndKindOfQuestsAndBounties() {
        val bounty = AdventureEntry.published(
            adventure(Listed(name = "PF2 Bounty 10: Sample Roundup", levels = listOf(1, 1)))
        )
        val quest = AdventureEntry.published(
            adventure(
                Listed(name = "PFS2 Quest (Series 2) #14: The Sample Challenge", tags = listOf("Repeatable"))
            )
        )
        assertEquals("Bounty 10", bounty.code)
        assertEquals(AdventureKind.Bounty, bounty.kind)
        assertTrue(bounty.isRepeatable)
        assertEquals("Level 1", bounty.levelRange?.displayText)
        assertEquals("Quest 14", quest.code)
        assertEquals(AdventureKind.QuestSeries2, quest.kind)
        assertTrue(quest.isRepeatable)
        val played = SessionFactory.session(title = "Pathfinder Quest (Series 2) #14: The Sample Challenge")
        assertTrue(quest.matches(played))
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
            assertEquals(kind, AdventureClassifier.kindOfPublished(title), title)
        }
    }

    @Test
    fun leavesOutWhatPaizoDidNotPublish() {
        val cases = listOf(
            Listed(name = "PFS 6-04: Sample Beacon - subtier 7-8", isCustom = true),
            Listed(name = "OTHER1-09 Sample Bounty", campaign = "OTHER1"),
            Listed(name = "#6-04 Sample Below", campaign = null),
            Listed(name = "PFS2: Scenario Pending"),
            Listed(name = "SFS2 Infinite Scenario (L1-2)", campaign = "SFS2")
        )
        for (listed in cases) {
            assertNull(listed.scenario().adventure, listed.name)
        }
    }

    @Test
    fun readsLevelsEvenWhenOnlyOneIsGiven() {
        val cases = listOf(
            listOf(5, null) to "Level 5", listOf(null, 3) to "Level 3", listOf(null, null) to "",
            listOf(0, 0) to ""
        )
        for ((levels, text) in cases) {
            val range = adventure(Listed(name = "PFS2 1-00: A", levels = levels)).levelRange
            assertEquals(text, range?.displayText.orEmpty(), levels.toString())
        }
    }

    @Test
    fun anAnswerWithErrorsFailsWithWarhornsReason() {
        val reply = """{"errors":[{"message":"Query has complexity of 6505"}]}"""
        val failure = assertFailsWith<ParsingError> { WarhornPage.read(reply.toByteArray()) }
        assertEquals("Searching Warhorn's catalog", failure.operation)
        assertEquals("Query has complexity of 6505", failure.reason)
        assertFailsWith<ParsingError> { WarhornPage.read("<html>".toByteArray()) }
        assertFailsWith<ParsingError> { WarhornPage.read("{}".toByteArray()) }
    }

    // The tests below are this port's own.

    @Test
    fun aMissingFieldOrOneOfTheWrongKindIsAnAnswerTheAppDoesNotExpect() {
        val replies = listOf(
            """{"data":{"globalScenarios":{"nodes":[{"name":"A"}],"pageInfo":{"hasNextPage":false}}}}""",
            """{"data":{"globalScenarios":{"nodes":[],"pageInfo":{"hasNextPage":"yes"}}}}""",
            """[1, 2]"""
        )
        for (reply in replies) {
            val failure = assertFailsWith<ParsingError>(reply) { WarhornPage.read(reply.toByteArray()) }
            assertEquals("the answer isn't the one the app expects", failure.reason)
        }
    }

    @Test
    fun anAnswerWithNeitherScenariosNorReasonsSaysSo() {
        val failure = assertFailsWith<ParsingError> { WarhornPage.read("""{"errors":[]}""".toByteArray()) }
        assertEquals("the answer has no scenarios", failure.reason)
    }

    @Test
    fun theLastPageHasNoCursorAndKeysThisVersionDoesNotKnowAreIgnored() {
        val reply = """
            {"data":{"globalScenarios":{"nodes":[],"pageInfo":{"hasNextPage":false,"endCursor":"9","more":1}},
            "other":true}}
        """.trimIndent()
        assertNull(WarhornPage.read(reply.toByteArray()).nextCursor)
    }

    /** `adventures` knows the campaigns by code alone, for the table of covers: it has to know the same ones. */
    @Test
    fun theTableOfCoversKnowsTheSameCampaigns() {
        for ((code, campaign) in WarhornScenario.campaigns) {
            assertEquals(code, campaign.shortName)
            val cover = "https://cdn.paizo.com/$code.jpg"
            val table = CoverTable(listOf(CoverTable.Row(code, "Adventure: Sample Gathering", cover)))
            assertEquals(cover, table.cover("Sample Gathering", campaign.shortName))
        }
    }
}

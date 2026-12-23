package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.catalog.Eligibility
import io.github.scooper4711.chroniclekeeper.record.demo.DemoAccount
import io.github.scooper4711.chroniclekeeper.record.demo.DemoWealth
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.LevelRange
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import io.github.scooper4711.chroniclekeeper.record.roster.SessionDate
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "Who can play...?" (`AdventureFinderView`, `AdventureEntryRow`, `CandidateList`): what each part shows. */
class AdventureFinderStateTest {
    private val roster = DemoAccount.snapshot().let { CharacterRoster(it.characters, it.sessions, DemoWealth.settings) }
    private val formats = DayFormats.standard(Locale.US, ZoneOffset.UTC)

    private fun stateOf(text: String = "", campaign: Campaign? = null, chosenId: String? = null) =
        AdventureFinderState.of(roster, emptyMap(), FinderQuestion(text, campaign), chosenId)

    private fun AdventureFinderState.titles() = matches.map { it.title }

    @Test
    fun withNoTextEveryAdventureOfTheSessionsIsListedInTheCatalogsOrder() {
        val state = stateOf()
        assertTrue(state.isOpen)
        assertEquals("#6-01: Lanterns in the Fog", state.titles().first())
        assertEquals(1, state.titles().count { it == "#6-02: The Lantern Fair" })
        assertEquals(AdventureFinderState.NOTE_FOR_NO_TEXT, state.note)
        assertEquals(AdventureFinderState.TITLE, state.title)
    }

    @Test
    fun withNothingTypedAndNoSessionsTheFinderSaysThereAreNoAdventuresYet() {
        val noSessions = CharacterRoster(emptyList(), emptyList())
        val empty = AdventureFinderState.of(noSessions, emptyMap(), FinderQuestion("  "), null)
        assertEquals(EmptyFinder.NOTHING_YET, empty.nothingYet)
        assertEquals("No Adventures Yet", empty.nothingYet?.title)
        assertEquals("", empty.note, "no note about a list that isn't there")
    }

    @Test
    fun aSearchThatMatchesNothingOrAListWithAdventuresIsNotNothingYet() {
        assertNull(stateOf("no such adventure").nothingYet)
        assertTrue(stateOf("no such adventure").matches.isEmpty())
        assertNull(stateOf().nothingYet)
    }

    @Test
    fun theTextMatchesACodeOrATitleWithoutRegardToCase() {
        assertEquals(listOf("#6-09: Tides of the Glass Sea"), stateOf("6-09").titles())
        assertEquals(listOf("#6-09: Tides of the Glass Sea"), stateOf("  GLASS sea ").titles())
        assertEquals(emptyList(), stateOf("no such adventure").titles())
        assertEquals("", stateOf("6-09").note)
    }

    @Test
    fun theCampaignFilterKeepsOnlyThatCampaignsAdventures() {
        val starfinder = stateOf(campaign = Campaign.Starfinder2).titles()
        assertEquals(listOf("SFS2 #1-03: Static on the Drift", "SFS2 #1-06: The Hollow Moon"), starfinder)
        assertTrue(stateOf(campaign = Campaign.Pathfinder2).titles().none { it.startsWith("SFS2") })
    }

    @Test
    fun theFilterShowsAllAndEachCampaignOfTheRosterOnlyWhenThereAreSeveral() {
        val choices = stateOf().campaigns
        assertEquals(CampaignChoice(null, "All"), choices.first())
        assertEquals(roster.campaigns.map { it.shortName }, choices.drop(1).map { it.label })
        val snapshot = DemoAccount.snapshot()
        val single = CharacterRoster(
            snapshot.characters.filter { it.campaign == Campaign.Pathfinder2 },
            snapshot.sessions
        )
        assertEquals(emptyList(), AdventureFinderState.of(single, emptyMap(), FinderQuestion(), null).campaigns)
    }

    @Test
    fun aRowSaysItsCampaignKindLevelsAndWhetherItRepeats() {
        val rows = stateOf().matches.associateBy { it.title }
        val scenario = assertNotNull(rows["#6-02: The Lantern Fair"])
        assertEquals("PFS2 \u00B7 Scenario \u00B7 Levels 1\u20134", scenario.details)
        assertEquals("TL", scenario.initials)
        val bounty = assertNotNull(rows["Pathfinder Bounty #21: The Clockwork Hound"])
        assertTrue(bounty.details.endsWith("Repeatable"))
    }

    @Test
    fun pickingAnAdventureSplitsTheCharactersIntoThoseWhoCanPlayAndThoseWhoCannot() {
        val id = stateOf("6-05").matches.single().id
        val state = stateOf(chosenId = id)
        val chosen = assertNotNull(state.chosen)
        assertEquals("#6-05: Ashes Over Highhelm", state.title)
        assertTrue(chosen.canPlay.all { it.canPlay } && chosen.cannotPlay.none { it.canPlay })
        assertEquals(
            listOf("Zenobia Everbright", "Morrow Ashgrove"), chosen.canPlay.map { it.character.name }
        )
        assertEquals(listOf("Pip Underbough", "Valeria Stonebrook"), chosen.cannotPlay.map { it.character.name })
        assertTrue(chosen.canPlay.all { it.character.campaign == Campaign.Pathfinder2 })
    }

    @Test
    fun aCharacterWhoCannotPlayIsToldWhy() {
        val played = assertNotNull(stateOf(chosenId = stateOf("6-05").matches.single().id).chosen)
        assertTrue(played.cannotPlay.last().reason(formats).startsWith("played "))
        assertEquals("", played.canPlay.first().reason(formats))
        val levels = assertNotNull(stateOf(chosenId = stateOf("6-09").matches.single().id).chosen)
        assertEquals(4, levels.cannotPlay.size)
        assertEquals("level 2, range Levels 3\u20136", levels.cannotPlay.last().reason(formats))
    }

    @Test
    fun eachReasonIsWordedAsTheSwiftWordsIt() {
        val row = CharacterRowState.of(roster.characters.first(), emptyList())
        val day = Instant.parse("2024-09-26T12:00:00Z")
        fun reason(eligibility: Eligibility) = CandidateRowState(row, eligibility).reason(formats)
        assertEquals("", reason(Eligibility.Eligible))
        assertEquals("played Sep 26, 2024", reason(Eligibility.AlreadyPlayed(SessionDate(day))))
        assertEquals("played about Sep 26, 2024", reason(Eligibility.AlreadyPlayed(SessionDate(day, true))))
        assertEquals("already played", reason(Eligibility.AlreadyPlayed(SessionDate(null))))
        assertEquals(
            "level 9, range Levels 1\u20134", reason(Eligibility.OutsideLevels(9, LevelRange(1, 4)))
        )
    }

    @Test
    fun anAdventureNobodyPlayedHasNoChosenStateForAnUnknownId() {
        assertNull(stateOf(chosenId = "PFS2|9-99").chosen)
        assertFalse(stateOf().matches.isEmpty())
    }
}

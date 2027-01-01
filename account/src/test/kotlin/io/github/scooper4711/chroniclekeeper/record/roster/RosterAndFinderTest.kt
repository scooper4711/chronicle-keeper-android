package io.github.scooper4711.chroniclekeeper.record.roster

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.parsing.SummaryPageParser
import io.github.scooper4711.chroniclekeeper.record.progress.CharacterSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The roster's tests from the Swift `RosterAndFinderTests`; the catalog's and the finder's wait for their package
 * (`port-notes.tsv`).
 */
class RosterAndFinderTest {
    private fun roster(settings: Map<String, CharacterSettings> = emptyMap()): CharacterRoster {
        val summaries = SummaryPageParser.characters(Fixture.text("summary"))
        val sessions = Fixture.sessionsPage1().sessions + Fixture.sessionsPage2().sessions
        return CharacterRoster(summaries, sessions, settings)
    }

    private fun character(number: String, roster: CharacterRoster): CharacterRecord =
        assertNotNull(roster.characters.firstOrNull { it.summary.number == number })

    @Test
    fun matchesEverySessionToACharacter() {
        val roster = roster()
        assertTrue(roster.unmatchedSessions.isEmpty())
        assertEquals(77, roster.characters.sumOf { it.sessions.size })
    }

    @Test
    fun matchesGameMasterSessionsByNameAndCampaign() {
        val record = character("123456-2002", roster())
        assertEquals(19, record.sessions.size)
        assertTrue(record.sessions.any { it.session.isGameMaster })
    }

    @Test
    fun calculatesLevels() {
        val roster = roster()
        assertEquals(6, character("123456-2002", roster).level.level)
        assertEquals(3, character("123456-2701", roster).level.level)
    }

    @Test
    fun aHigherStartingLevelAddsItsXP() {
        val started = roster(mapOf("123456-2002" to CharacterSettings(startingLevel = 5)))
        assertEquals(10, character("123456-2002", started).level.level)
    }

    @Test
    fun firstEditionCharactersAlwaysStartAtFirstLevel() {
        val unchanged = character("123456-701", roster()).level.level
        val started = roster(mapOf("123456-701" to CharacterSettings(startingLevel = 5)))
        assertEquals(unchanged, character("123456-701", started).level.level)
    }

    @Test
    fun listsSessionsNewestFirst() {
        val dates = character("123456-2002", roster()).sessions.mapNotNull { it.session.date }
        assertEquals(dates.sortedDescending(), dates)
    }

    @Test
    fun ordersCampaignsForTheSidebar() {
        assertEquals(listOf(Campaign.Pathfinder2, Campaign.Starfinder2, Campaign.Starfinder1), roster().campaigns)
    }

    @Test
    fun leavesUnknownCharactersUnmatched() {
        val roster = CharacterRoster(emptyList(), Fixture.sessionsPage1().sessions)
        assertEquals(50, roster.unmatchedSessions.size)
    }
}

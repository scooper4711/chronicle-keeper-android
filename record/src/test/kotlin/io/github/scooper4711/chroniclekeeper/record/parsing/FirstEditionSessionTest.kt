package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterRoster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jsoup.Jsoup

/**
 * #40: a first-edition Pathfinder Society player's session, shaped as paizo.com showed one on 2026-12-07: 13 cells
 * and an empty Points cell. 1.2.0 skipped such rows and stopped with "Paizo's website has changed". The names and
 * numbers are made up.
 */
class FirstEditionSessionTest {
    @Test
    fun readsAFirstEditionPlayersSession() {
        val page = SessionsPageParser.page(pageStartingWithAFirstEditionSession())
        assertEquals(50, page.sessions.size)
        val session = page.sessions.first()
        assertEquals("123456-1", session.characterNumber)
        assertEquals("Sample Hero", session.characterName)
        assertEquals("#13: The Sample Prince", session.adventure.title)
        assertEquals(9, session.sessionNumber)
        assertEquals("The Concordance", session.faction)
        assertEquals(0.0, session.points.achievementPoints)
        assertFalse(session.isGameMaster)
    }

    @Test
    fun theSessionCountsForItsCharacter() {
        val session = SessionsPageParser.page(pageStartingWithAFirstEditionSession()).sessions.first()
        val summary = CharacterSummary("123456-1", Campaign.Pathfinder1, "Sample Hero", emptyList(), emptyList())
        val roster = CharacterRoster(listOf(summary), listOf(session))
        val record = roster.characters.first()
        assertTrue(roster.unmatchedSessions.isEmpty())
        assertEquals(1, record.sessions.size)
        assertEquals(1.0, record.level.xp)
    }

    /** The first page of the Sessions tab, its first session row replaced by a first-edition player's session. */
    private fun pageStartingWithAFirstEditionSession(): String {
        val document = Jsoup.parse(Fixture.text("sessions-page1"))
        val row = document.select("tr").first { row -> row.children().count { it.tagName() == "td" } == 13 }
        row.html(firstEditionPlayerCells)
        return document.html()
    }

    private val firstEditionPlayerCells = """
        <td class="tiny"><time datetime="2026-12-07T08:00:00Z">Today</time></td>
        <td class="tiny"><a href="https://paizo.com/people/GameMaster">Game Master 1</a></td>
        <td class="tiny"><a href="https://paizo.com/products/btpy1abc"
          title="A Pathfinder Society Scenario">#13: The Sample Prince</a></td>
        <td align="center" class="tiny">
        </td>
        <td class="tiny"> 0009999 </td>
        <td class="tiny"><a href="https://paizo.com/events/evt9999">Sample Event 9</a></td>
        <td class="tiny"><a href="/editSession?sessionNumber=9">9</a></td>
        <td class="tiny"> 123456-1 </td>
        <td class="tiny"><a href="https://paizo.com/people/Sample">Sample Hero</a></td>
        <td class="tiny"> The Concordance </td>
        <td class="tiny"> ${"\u2014"} </td>
        <td class="tiny"></td>
        <td class="tiny"><a href="/editSession?sessionNumber=9">Edit</a></td>
    """.trimIndent()
}

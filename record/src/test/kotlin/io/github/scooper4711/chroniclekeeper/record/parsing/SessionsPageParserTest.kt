package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.record.CardGameRows
import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.networking.OrganizedPlayClient
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jsoup.Jsoup

class SessionsPageParserTest {
    @Test
    fun readsTheFirstPage() {
        val page = Fixture.sessionsPage1()
        assertEquals(50, page.sessions.size)
        assertEquals(PageRange(first = 1, last = 50, total = 77), page.range)
        val next = assertNotNull(page.nextPage)
        assertTrue(next.path.startsWith("/cgi-bin/WebObjects/Store.woa/1/ajax/"))
        assertTrue(next.containerID.startsWith("auc_"))
    }

    @Test
    fun readsTheLastPageFromTheAjaxFragment() {
        val page = Fixture.sessionsPage2()
        assertEquals(27, page.sessions.size)
        assertEquals(true, page.range?.isLastPage)
        assertNull(page.nextPage)
    }

    @Test
    fun countsACardGameSessionWithoutReadingIt() {
        val rows = CardGameRows.SESSION + CardGameRows.GUILD_SESSION
        val html = CardGameRows.added(Fixture.text("sessions-page2-ajax"), rows)
        val page = SessionsPageParser.page(html)
        assertEquals(27, page.sessions.size)
        assertEquals(2, page.cardGameRows)
        assertTrue(page.sessions.none { "Invented Deck" in it.adventure.title })
    }

    @Test
    fun countsCardGameSessionsByEveryNameTheReporterLists() {
        val names = listOf("9-9X: The Made-Up Cellar", "9-9: The Made-Up Tower", "Curse of the Crimson Throne 9Z: Up")
        val rows = names.joinToString("") { CardGameRows.named(it) }
        val html = CardGameRows.added(Fixture.text("sessions-page2-ajax"), rows)
        assertEquals(3, SessionsPageParser.page(html).cardGameRows)
    }

    @Test
    fun aRowOfTwelveCellsThatIsNoCardGameIsNotCounted() {
        val html = CardGameRows.added(Fixture.text("sessions-page2-ajax"), CardGameRows.NOT_A_CARD_GAME)
        val page = SessionsPageParser.page(html)
        assertEquals(0, page.cardGameRows)
        assertEquals(0, Fixture.sessionsPage1().cardGameRows)
    }

    @Test
    fun readsAGameMasterRow() {
        val session = Fixture.sessionsPage1().sessions.first()
        assertTrue(session.isGameMaster)
        assertEquals(Campaign.Starfinder2, session.campaign)
        assertEquals(8.0, session.points.achievementPoints)
        assertEquals(1.0, session.points.gmCredits)
        assertEquals(2.0, session.reputation)
        assertTrue(session.faction.isEmpty())
        assertNull(session.characterNumber)
        assertEquals(5, session.sessionNumber)
        assertEquals("Starfinder Society Scenario #1-10: Rites of Rekindling", session.adventure.title)
        assertEquals("btq0e8yu", session.adventure.productID)
        assertEquals(Instant.parse("2026-11-07T08:00:00Z"), session.date)
    }

    @Test
    fun readsAPlayedRow() {
        val sessions = Fixture.sessionsPage1().sessions
        val played = assertNotNull(sessions.firstOrNull { it.campaign == Campaign.Pathfinder2 && !it.isGameMaster })
        assertEquals(true, played.characterNumber?.startsWith("123456-20"))
        assertTrue(played.reputation != null)
        assertTrue(played.faction.isNotEmpty())
        assertTrue(played.gameMaster.startsWith("Game Master"))
    }

    @Test
    fun keepsRowsWithoutADate() {
        val sessions = Fixture.sessionsPage2().sessions
        assertEquals(4, sessions.count { it.date == null })
    }

    @Test
    fun everyRowHasACampaignAndAnAdventure() {
        val sessions = Fixture.sessionsPage1().sessions + Fixture.sessionsPage2().sessions
        assertTrue(sessions.all { it.campaign !is Campaign.Other })
        assertTrue(sessions.all { it.adventure.title.isNotEmpty() })
        assertEquals(77, sessions.map { it.id }.toSet().size)
    }

    @Test
    fun readsARowWhosePointsTheAppDoesNotKnow() {
        for (points in listOf("", "\u2014", "2 Fame", "0.00 Adventure Card Guild Points")) {
            val page = SessionsPageParser.page(firstPage(replacingCell = 3, with = points))
            assertEquals(50, page.sessions.size, "\"$points\"")
            val session = page.sessions.first()
            assertEquals(0.0, session.points.achievementPoints, "\"$points\"")
            assertEquals(0.0, session.points.gmCredits, "\"$points\"")
            assertEquals("Starfinder Society Scenario #1-10: Rites of Rekindling", session.adventure.title)
        }
    }

    @Test
    fun rejectsANextLinkWithoutAnAjaxTarget() {
        val html = """<a href="/next">next &gt;</a>"""
        assertFailsWith<ParsingError> { SessionsPageParser.page(html) }
    }

    /**
     * paizo.com writes a long session number with commas (Apple #116), and "1,234" reads as 1234. Anything else
     * that isn't a number reads as 0.
     */
    @Test
    fun readsASessionNumber() {
        for ((text, number) in listOf("1,234,567" to 1_234_567, "1,234" to 1_234, "12" to 12, "1.234" to 0, "" to 0)) {
            val page = SessionsPageParser.page(firstPage(replacingCell = 6, with = text))
            assertEquals(number, page.sessions.first().sessionNumber, "\"$text\"")
        }
    }

    /** The first page, with one cell of its first session row replaced. */
    private fun firstPage(replacingCell: Int, with: String): String {
        val document = Jsoup.parse(Fixture.text("sessions-page1"))
        val row = document.select("tr").first { row -> row.children().count { it.tagName() == "td" } == 13 }
        row.children().filter { it.tagName() == "td" }[replacingCell].html(with)
        return document.html()
    }
}

/** paizo.com writes a thousand sessions as "1,234" (Apple #171). */
class SessionsPageRangeTest {
    @Test
    fun readsATotalWithAThousandsComma() {
        val page = SessionsPageParser.page("<html><body><p>1 to 50 of 1,234</p></body></html>")
        assertEquals(PageRange(first = 1, last = 50, total = 1234), page.range)
        assertEquals(false, page.range?.isLastPage)
    }

    @Test
    fun readsTheLastPageOfThousands() {
        val page = SessionsPageParser.page("<html><body><p>1,201 to 1,234 of 1,234</p></body></html>")
        assertEquals(PageRange(first = 1201, last = 1234, total = 1234), page.range)
        assertEquals(true, page.range?.isLastPage)
    }

    @Test
    fun plansEveryPageOfThousands() {
        val range = PageRange(first = 1, last = 50, total = 1234)
        assertEquals(24, OrganizedPlayClient.pagesAfter(range, maximum = 199))
    }
}

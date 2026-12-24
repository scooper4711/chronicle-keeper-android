package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE
import io.github.scooper4711.chroniclekeeper.record.models.PlayedSession
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** "51 to 77 of 77": the rows a Sessions page shows. */
data class PageRange(val first: Int, val last: Int, val total: Int) {
    val isLastPage: Boolean
        get() = last >= total
}

/** One page of the Sessions tab, or the Ajax fragment that replaces it. */
data class SessionsPage(
    val sessions: List<PlayedSession>,
    val range: PageRange?,
    /** The "next >" link, which is session-bound and comes from the page just loaded. */
    val nextPage: AjaxLink?,
    /** Adventure Card Society sessions, which the app leaves out but the page's total counts. */
    val cardGameRows: Int
)

/** Reads the Sessions tab of My Organized Play. */
object SessionsPageParser {
    private const val OPERATION = "Reading a Sessions page"
    private const val SESSION_CELLS = 13
    private val cardGameAdventure = Regex(
        """\bPACS\b|\bACG\b|Adventure Card|(?:^|\s)\d+-\d+[A-Z]?:|\bCurse of the Crimson Throne \d+[A-Z]?:"""
    )
    private val rangePattern = Regex("(\\d[\\d,]*)$SPACE+to$SPACE+(\\d[\\d,]*)$SPACE+of$SPACE+(\\d[\\d,]*)")

    fun page(html: String): SessionsPage {
        val document = parseDocument(html, OPERATION)
        val rows = document.select("tr")
        return SessionsPage(
            sessions = rows.filter(::isSessionRow).map(SessionRowParser::session),
            range = range(document),
            nextPage = nextPage(document),
            cardGameRows = rows.count(::isCardGameRow)
        )
    }

    /**
     * Session rows are the table's only rows of 13 cells. Their Points cell isn't checked: a session may earn
     * nothing, or points the app doesn't know, and is still a session that the page's total counts (#40).
     */
    private fun isSessionRow(row: Element): Boolean = cellCount(row) == SESSION_CELLS

    /**
     * An Adventure Card Society session has no Reputation cell: 12 cells (a tester's account, 2026-12-19), with an
     * adventure such as "PACS Standalone Adventure #1", "ACG #3-1", "4-6A: …" or "Curse of the Crimson Throne 1D:
     * …" (the names paizo.com's event reporter lists for the card game, 2026-12-19). Any
     * other row of 12 cells still counts as unread, so that a change on paizo.com isn't left out silently (Mary;
     * the same rule as chronicle-keeper#206).
     */
    private fun isCardGameRow(row: Element): Boolean {
        val cells = row.children().filter { it.tagName() == "td" }
        return cells.size == SESSION_CELLS - 1 && cardGameAdventure.containsMatchIn(cells[2].text())
    }

    private fun cellCount(row: Element): Int = row.children().count { it.tagName() == "td" }

    private fun range(document: Document): PageRange? {
        val match = rangePattern.find(document.text()) ?: return null
        val (first, last, total) = match.destructured
        return PageRange(
            first = PageText.pageNumber(first) ?: 0,
            last = PageText.pageNumber(last) ?: 0,
            total = PageText.pageNumber(total) ?: 0
        )
    }

    private fun nextPage(document: Document): AjaxLink? {
        val link = document.select("a").firstOrNull { it.text() == "next >" } ?: return null
        return AjaxLink.from(link)
            ?: throw ParsingError(OPERATION, "the next-page link has no Ajax target")
    }
}

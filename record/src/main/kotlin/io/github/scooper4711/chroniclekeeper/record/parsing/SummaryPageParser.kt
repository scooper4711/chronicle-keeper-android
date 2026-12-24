package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.adventures.PageText.SPACE
import io.github.scooper4711.chroniclekeeper.record.card.OrganizedPlayCardLink
import io.github.scooper4711.chroniclekeeper.record.models.Campaign
import io.github.scooper4711.chroniclekeeper.record.models.CharacterSummary
import io.github.scooper4711.chroniclekeeper.record.models.NamedValue
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Reads the characters from the Summary tab of My Organized Play. */
object SummaryPageParser {
    private const val OPERATION = "Reading the Summary page"
    private val standingNames = setOf("Fame", "Total Reputation", "Prestige", "Total Prestige")
    private val numberPattern = Regex("#$SPACE*(\\d+-\\d+)")
    private val cardTitlePattern = Regex("Download Your$SPACE+(.+?)$SPACE+Card")
    private val valuePattern = Regex("(.+?):$SPACE*(-?\\d[\\d,]*)")

    fun characters(html: String): List<CharacterSummary> {
        val document = parseDocument(html, OPERATION)
        return document.select("tr").mapNotNull(::character)
    }

    /**
     * The "Download Your Venture-Captain Card" button, or null when the page has none. A button whose text doesn't
     * read that way is still the card's: the address is what counts. `base` is the address the page came from, which
     * a link on it is relative to.
     */
    fun cardLink(html: String, base: String): OrganizedPlayCardLink? {
        val document = parseDocument(html, OPERATION, base)
        val link = document.select("a[href*=downloadOrgPlayCard]").firstOrNull() ?: return null
        val url = link.absUrl("href")
        return if (url.isEmpty()) null else OrganizedPlayCardLink(title = cardTitle(link.text()), downloadURL = url)
    }

    /** "Venture-Captain" of "Download Your Venture-Captain Card". */
    private fun cardTitle(text: String): String =
        cardTitlePattern.matchEntire(text)?.groupValues?.get(1) ?: "Organized Play"

    private fun character(row: Element): CharacterSummary? {
        val cells = row.children().filter { it.tagName() == "td" }
        if (cells.size < 4) return null
        val match = numberPattern.matchEntire(cells[0].text()) ?: return null
        val (factions, standing) = values(cells[3])
        return CharacterSummary(
            number = match.groupValues[1],
            campaign = Campaign(cells[1].text()),
            name = cells[2].text(),
            factions = factions,
            standing = standing
        )
    }

    /** "Horizon Hunters: 68", "Fame: 1,089", each in its own `nobr`. */
    private fun values(cell: Element): Pair<List<NamedValue>, List<NamedValue>> {
        val pairs = cell.select("nobr").mapNotNull { namedValue(it.text()) }
        val (standing, factions) = pairs.partition { it.name in standingNames }
        return factions to standing
    }

    private fun namedValue(text: String): NamedValue? {
        val match = valuePattern.matchEntire(text) ?: return null
        return NamedValue(name = match.groupValues[1], value = PageText.pageNumber(match.groupValues[2]) ?: 0)
    }
}

/**
 * Reads a page's HTML. `baseUri` is where the page came from, for the links that are to be made absolute.
 * Throws a `ParsingError` naming the operation when the HTML can't be read.
 */
internal fun parseDocument(html: String, operation: String, baseUri: String = ""): Document =
    try {
        Jsoup.parse(html, baseUri)
    } catch (failure: RuntimeException) {
        throw ParsingError(operation, "the HTML could not be read ($failure)")
    }

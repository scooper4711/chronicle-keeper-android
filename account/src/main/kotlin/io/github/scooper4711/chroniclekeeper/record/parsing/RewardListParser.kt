package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.record.models.RewardOffer
import io.github.scooper4711.chroniclekeeper.record.models.RewardPointType
import org.jsoup.nodes.Element

/**
 * A link the site's own script follows with an Ajax update: the component URL and the container it refreshes, as in
 * `<a href="/…/ajax/…" onclick="AUL.update('_2', {}, '…');return false;">`.
 */
data class AjaxLink(val path: String, val containerID: String) {
    /**
     * The container only: the path is bound to the sign-in session, so it stays out of any text, also that of a
     * `RewardListLink` or a `SessionsPage` holding this link.
     */
    override fun toString(): String = "AjaxLink(container $containerID)"

    companion object {
        private val updatePattern = Regex("AUL\\.update\\('([^']+)'")

        /** Null for a link that isn't an Ajax update. */
        internal fun from(link: Element): AjaxLink? {
            val path = link.attr("href")
            if (path.isEmpty()) return null
            val match = updatePattern.find(link.attr("onclick")) ?: return null
            return AjaxLink(path = path, containerID = match.groupValues[1])
        }
    }
}

/** One of the Boons tab's "Rewards purchaseable with … (click to expand)" links, for a list of free rewards. */
data class RewardListLink(
    val type: RewardPointType,
    /** The point type as the page words it, for messages. */
    val title: String,
    val link: AjaxLink
)

/** Reads the free reward lists of the Boons tab: the links that open them, and the table each opens to. */
object RewardListParser {
    private const val LINKS_OPERATION = "Reading the Boons tab"
    private val linkPattern = Regex("Rewards purchaseable with (.+?) \\(click to expand\\)")
    private val tableHeaders = listOf("Name", "Description", "Price", "Point Type")

    /**
     * The links to the lists of free rewards. The lists that cost points are left out; a page without any list (an
     * account with no character in these campaigns) has none.
     */
    fun links(html: String): List<RewardListLink> {
        val document = parseDocument(html, LINKS_OPERATION)
        return document.select("a").mapNotNull(::listLink)
    }

    private fun listLink(element: Element): RewardListLink? {
        val match = linkPattern.find(element.text()) ?: return null
        val title = match.groupValues[1]
        val type = RewardPointType.parse(title) ?: return null
        val link = AjaxLink.from(element)
            ?: throw ParsingError(LINKS_OPERATION, "the link to the list of $title has no Ajax target")
        return RewardListLink(type = type, title = title, link = link)
    }

    /**
     * The rewards of an opened list: the rows of the table headed "Name | Description | Price | Point Type". Rows
     * that cost points, or of another point type, are left out.
     */
    fun offers(html: String, list: String): List<RewardOffer> {
        val operation = "Reading the list of $list"
        val document = parseDocument(html, operation)
        val table = document.select("table").firstOrNull(::isRewardTable)
            ?: throw ParsingError(operation, "the list has no table of rewards")
        return table.select("tr").mapNotNull(::offer)
    }

    /** The page's layout table holds the reward tables, so a table counts only by its own first row. */
    private fun isRewardTable(table: Element): Boolean {
        val header = table.select("tr").firstOrNull() ?: return false
        val titles = header.children().filter { it.tagName() == "th" }.map { it.text() }
        return titles.take(4) == tableHeaders
    }

    private fun offer(row: Element): RewardOffer? {
        val cells = row.children().filter { it.tagName() == "td" }.map { it.text() }
        if (cells.size < 4 || PageText.decimal(cells[2]) != 0.0) return null
        val type = RewardPointType.parse(cells[3])
        if (type == null || cells[0].isEmpty()) return null
        return RewardOffer(type = type, name = cells[0], summary = cells[1])
    }
}

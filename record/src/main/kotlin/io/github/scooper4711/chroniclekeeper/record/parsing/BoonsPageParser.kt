package io.github.scooper4711.chroniclekeeper.record.parsing

import io.github.scooper4711.chroniclekeeper.adventures.PageText
import io.github.scooper4711.chroniclekeeper.record.models.Boon
import io.github.scooper4711.chroniclekeeper.record.models.BoonFields
import org.jsoup.nodes.Element

/**
 * Reads the boons the player has from the Boons tab of My Organized Play: the table under "Boons you have
 * purchased", one row per boon with a link to its PDF. The purchase forms above it are ignored.
 */
object BoonsPageParser {
    private val tableHeaders = listOf("Character", "Name", "Description", "Quantity")

    /** `base` is the address the page came from, which the PDF links on it are relative to. */
    fun boons(html: String, base: String): List<Boon> {
        val document = parseDocument(html, "Reading the Boons tab", base)
        val table = document.select("table").firstOrNull(::isBoonTable) ?: return emptyList()
        return table.select("tr").mapNotNull(::boon)
    }

    private fun isBoonTable(table: Element): Boolean = table.select("th").map { it.text() }.take(4) == tableHeaders

    private fun boon(row: Element): Boon? {
        val cells = row.children().filter { it.tagName() == "td" }
        if (cells.size < 7) return null
        val link = cells[6].select("a[href]").firstOrNull() ?: return null
        if (link.attr("href").isEmpty()) return null
        val texts = cells.map { it.text() }
        return Boon(
            BoonFields(
                characterName = texts[0],
                name = texts[1],
                summary = texts[2],
                quantity = PageText.integer(texts[3]) ?: 1,
                isConsumable = texts[4].equals("Yes", ignoreCase = true),
                remainingUses = PageText.integer(texts[5]),
                downloadURL = link.absUrl("href").ifEmpty { link.attr("href") }
            )
        )
    }
}

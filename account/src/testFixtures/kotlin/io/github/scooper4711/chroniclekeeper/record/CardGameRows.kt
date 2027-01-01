package io.github.scooper4711.chroniclekeeper.record

/**
 * Rows of the Sessions table as paizo.com draws an Adventure Card Society session: 12 cells, with no Reputation
 * cell. The words are made up; the layout follows a tester's page of 2026-12-19.
 */
object CardGameRows {
    /** A card game session in 12 cells. */
    const val SESSION = """<tr>
    <td><time datetime="2026-01-09T08:00:00Z">Jan 9, 2026</time></td>
    <td></td>
    <td><a href="https://paizo.com/products/btq0card">PACS Sample Adventure #1: The Invented Deck</a></td>
    <td></td>
    <td>1234567</td>
    <td>A Made-Up Game Store</td>
    <td>3</td>
    <td>123456-9001</td>
    <td>&mdash;</td>
    <td></td>
    <td></td>
    <td>Edit</td>
  </tr>
"""

    /** A card game session from the Adventure Card Guild's years, in 12 cells. */
    const val GUILD_SESSION = """<tr>
    <td><time datetime="2016-01-09T08:00:00Z">Jan 9, 2016</time></td>
    <td></td><td><a href="https://paizo.com/products/btq0guild">ACG #9-1: The Made-Up Harbor</a></td>
    <td></td><td>1234567</td><td>A Made-Up Game Store</td><td>3</td><td>123456-9001</td>
    <td>&mdash;</td><td></td><td></td><td>Edit</td>
  </tr>
"""

    /** A card game session named by its scenario code alone, as paizo.com lists some, in 12 cells. */
    fun named(adventure: String): String = GUILD_SESSION.replace("ACG #9-1: The Made-Up Harbor", adventure)

    /** A dated row of 12 cells whose adventure is no card game's: paizo.com changed something. */
    const val NOT_A_CARD_GAME = """<tr>
    <td><time datetime="2026-01-09T08:00:00Z">Jan 9, 2026</time></td>
    <td></td><td><a href="https://paizo.com/products/btq0else">Sample Scenario #1-01: The Made-Up Road</a></td>
    <td></td><td>1234567</td><td>A Made-Up Game Store</td><td>3</td><td>123456-2001</td>
    <td>&mdash;</td><td></td><td></td><td>Edit</td>
  </tr>
"""

    /** The page with `rows` put in after its last session, before the table's closing rule. */
    fun added(html: String, rows: String): String {
        val end = Regex("""<tr>\s*<td colspan="12"><hr /></td>""").findAll(html).last()
        return html.substring(0, end.range.first) + rows + html.substring(end.range.first)
    }
}

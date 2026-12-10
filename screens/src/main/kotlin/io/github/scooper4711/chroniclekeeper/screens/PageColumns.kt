package io.github.scooper4711.chroniclekeeper.screens

/** The parts of a character's page, in the order they stack in one column (`CharacterDetailView`). */
enum class PageSection { Header, Reputation, Adventures, Ledger, Boons, Settings }

/** One band of the page: a part across the whole width, or two stacks side by side. */
sealed interface PageBlock {
    data class Full(val section: PageSection) : PageBlock

    /** Each column stacks its own parts, so a long one leaves no gap beside it. */
    data class Columns(val left: List<PageSection>, val right: List<PageSection>) : PageBlock
}

/**
 * Which parts go in which column (`PageColumnsLayout`, R12.10). The parts are taken in pairs, the first of each pair
 * in the first column and the second in the second: the header and the reputation, the adventures and the ledger,
 * the boons and the settings. A part whose partner is absent spans both columns, below everything above it. Narrow,
 * every part present stacks in one column in order.
 *
 * The Swift also lets an empty part leave its partner to span, and decides it by the part's height. Of the parts that
 * can be absent only the reputation and the ledger are, and the campaign decides them. The boons are never empty
 * in the Swift: a character without boons still has the section, saying so, so the boons keep their partner.
 */
object PageColumns {
    /**
     * The narrowest page, in dp, that gets two columns: Material's expanded width. The Swift asks 1000 points of the
     * pane, which a 13-inch iPad's has beside its sidebar; an Android tablet's pane is narrower (a 1280 dp screen
     * keeps about 960 beside the list), so 1000 would almost never give two. The width is the detail pane's own, so
     * a window made narrow again goes back to one column.
     */
    const val TWO_COLUMNS_WIDTH = 840

    /** The first column's share of the width, as weights: the Swift gives the second three eighths. */
    const val FIRST_COLUMN_WEIGHT = 5f
    const val SECOND_COLUMN_WEIGHT = 3f

    /** Whether a page `widthDp` wide gets two columns. */
    fun isWide(widthDp: Int): Boolean = widthDp >= TWO_COLUMNS_WIDTH

    /** The page's bands for a campaign that does or doesn't show reputation and a ledger, in a wide page or not. */
    fun of(hasReputation: Boolean, hasLedger: Boolean, isWide: Boolean): List<PageBlock> {
        val pairs = listOf(
            PageSection.Header to PageSection.Reputation.takeIf { hasReputation },
            PageSection.Adventures to PageSection.Ledger.takeIf { hasLedger },
            PageSection.Boons to PageSection.Settings
        )
        if (!isWide) return pairs.flatMap { listOfNotNull(it.first, it.second) }.map { PageBlock.Full(it) }
        val blocks = mutableListOf<PageBlock>()
        val left = mutableListOf<PageSection>()
        val right = mutableListOf<PageSection>()
        for ((first, second) in pairs) {
            if (second != null) {
                left += first
                right += second
                continue
            }
            // A part alone spans both columns, below the pairs above it.
            if (left.isNotEmpty()) blocks += PageBlock.Columns(left.toList(), right.toList())
            left.clear()
            right.clear()
            blocks += PageBlock.Full(first)
        }
        if (left.isNotEmpty()) blocks += PageBlock.Columns(left.toList(), right.toList())
        return blocks
    }
}

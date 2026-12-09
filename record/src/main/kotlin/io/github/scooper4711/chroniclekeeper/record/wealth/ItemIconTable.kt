package io.github.scooper4711.chroniclekeeper.record.wealth

/**
 * Which icon file each item has: the table `scripts/item-icons.py` writes from Field Guide's icon choices, one
 * "item id, Rexard picture, icon file" row per item, after a header. Items without a row have no icon.
 */
class ItemIconTable(tsv: String) {
    private val icons: Map<String, String>

    init {
        val icons = mutableMapOf<String, String>()
        // A line ends at any of Swift's `Character.isNewline`: LF, VT, FF, CR, CR LF, NEL, LS and PS.
        for (row in tsv.split(newline).filter { it.isNotEmpty() }.drop(1)) {
            val columns = row.split("\t")
            if (columns.size != 3 || columns[0].isEmpty() || columns[2].isEmpty()) continue
            icons[columns[0]] = columns[2]
        }
        this.icons = icons
    }

    /** The icon file of the item with `itemID`; null for a custom item or one without an icon. */
    fun icon(itemID: String): String? = if (itemID.isEmpty()) null else icons[itemID]

    val count: Int
        get() = icons.size

    private companion object {
        val newline = Regex("\r\n|[\n\u000B\u000C\r\u0085\u2028\u2029]")
    }
}

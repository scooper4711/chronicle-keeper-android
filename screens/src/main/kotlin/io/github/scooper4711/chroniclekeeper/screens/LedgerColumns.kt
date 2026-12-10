package io.github.scooper4711.chroniclekeeper.screens

/**
 * The widths of the ledger's number columns, in dp, so every amount lines up under its header like a spreadsheet
 * (`LedgerColumn`). The menu's column is a touch target wide (the Swift's is 24 points, for a pointer).
 */
object LedgerColumns {
    const val INCOME = 110
    const val CHANGE = 90
    const val BALANCE = 90
    const val ACTIONS = 48
    const val SPACING = 8
    const val MINIMUM_LABEL = 120

    /** The gaps between the five columns. */
    private const val GAPS = 4

    /** The room a line keeps at each side of the ledger, under the column titles. */
    const val SIDE_ROOM = 6

    /**
     * Whether a ledger `widthDp` wide has room for the columns. Where it has not, each line puts its figures on a
     * second line and the column titles are left out, as the Swift does on an iPhone.
     */
    fun fit(widthDp: Int): Boolean =
        widthDp >= MINIMUM_LABEL + INCOME + CHANGE + BALANCE + ACTIONS + GAPS * SPACING + 2 * SIDE_ROOM
}

package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup

/** One group of the ledger (`LedgerGroupView`): its title, what it holds when folded, and its lines. */
data class LedgerGroupState(
    /** The key purchases in this group carry in `boughtAfter`; empty for starting gold. */
    val id: String,
    /** The name its folding is remembered by (`LedgerGroup.foldingKey`). */
    val foldingKey: String,
    val title: String,
    /** An adventure's levels in words (`LedgerLevelText`): "Played at level 3"; null where no level is meant. */
    val levelText: String?,
    /** What the group holds, shown while it is folded: "2 purchases, 1 sale · 120 gp". */
    val summary: String,
    /** A repeat no Replay covers (R5.12): half opaque, nothing can be typed, added or moved into it. */
    val isLocked: Boolean,
    /** The ledger-wide number of this group's first line, for the stripes. */
    val firstRow: Int,
    /** Whether "Add Purchase" shows. */
    val canAdd: Boolean,
    val addHint: String,
    /** Sell Inventory beside "Add Purchase" (R5.15); never shown where "Add Purchase" isn't. */
    val sellInventory: SellInventoryState,
    val rows: List<LedgerRowState>
) {
    /** Whether the stripe of the line at `index` of this group is filled: they alternate across groups. */
    fun isStriped(index: Int): Boolean = (firstRow + index) % 2 != 0
}

/** Builds the groups of a ledger. */
internal object LedgerGroups {
    fun of(context: LedgerContext): List<LedgerGroupState> {
        var next = 0
        return context.ledger.groups.map { group ->
            // The stripes count every line of the ledger, as a spreadsheet's rows are counted.
            group(group, next, context).also { next += group.lines.size }
        }
    }

    private fun group(group: LedgerGroup, firstRow: Int, context: LedgerContext): LedgerGroupState {
        val title = LedgerText.title(group)
        val canAdd = group.place != LedgerGroup.Place.Unlisted && !group.isLocked
        return LedgerGroupState(
            id = group.id,
            foldingKey = group.foldingKey,
            title = title,
            levelText = levelText(group),
            summary = group.foldedSummary(context.currency),
            isLocked = group.isLocked,
            firstRow = firstRow,
            canAdd = canAdd,
            addHint = LedgerText.addHint(title),
            sellInventory = if (canAdd) SellInventoryState.of(group, title, context) else SellInventoryState.none,
            rows = group.lines.map { LedgerRows.of(it, group, context) }
        )
    }

    /** Null for the starting gold and the adventures no longer listed, which nobody played at a level. */
    private fun levelText(group: LedgerGroup): String? = (group.place as? LedgerGroup.Place.Session)
        ?.let { LedgerLevelText.of(it.progress, group.characterLevel) }
}

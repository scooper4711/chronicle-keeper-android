package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.chroniclekeeper.record.wealth.PricedItem

/**
 * Finds the items a file names in the item list. Not the ledger's search, which looks for parts of a name as it is
 * typed: here exactly one item has to have the name, and none or several are never guessed at.
 *
 * Keep it between previews: reading every name takes a moment.
 */
class ItemFinder(private val list: ItemPriceList) {
    /** An item, and whether the name that found it says how many come for the price. */
    internal data class Found(val item: PricedItem, val hasCount: Boolean) {
        /** The name the purchase gets. */
        val name: String
            get() = if (hasCount) item.purchaseName else item.name
    }

    private val byName: Map<Pair<ItemGame, String>, List<Found>> = list.items
        .flatMap { item -> setOf(item.name, item.purchaseName).map { it to Found(item, it == item.purchaseName) } }
        .groupBy({ (name, found) -> found.item.game to PlainText.ofItem(name) }, { (_, found) -> found })

    /** The item with this ID, or else the only one of this name. */
    internal fun item(id: String?, name: String, game: ItemGame): Found? {
        val named = byName[game to PlainText.ofItem(name)].orEmpty()
        val item = id?.let(list::item)?.takeIf { it.game == game } ?: return named.singleOrNull()
        return named.firstOrNull { it.item.id == item.id } ?: Found(item, hasCount = item.batchSize == 1)
    }
}

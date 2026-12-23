package io.github.scooper4711.chroniclekeeper.record.wealth

/**
 * What can be sold after an adventure from its own place in the ledger (R5.15): what was bought before it and isn't
 * sold yet, in the order it was bought, then by name. Nothing bought after a repeat no Replay covers (R5.12), nothing
 * under a locked adventure, and nothing after a key the ledger doesn't know.
 */
fun CharacterWealth.sellable(after: String, order: LedgerOrder): List<Purchase> {
    if (!order.contains(after) || order.isLocked(after)) return emptyList()
    val position = order.position(after)
    return purchases.values
        .filter { !it.isSold && !order.isLocked(it.boughtAfter) && order.position(it.boughtAfter) < position }
        .sortedWith(compareBy({ order.position(it.boughtAfter) }, { it.name }, { it.id }))
}

/**
 * Sells several purchases after an adventure, as one change, so they are saved together (R5.15). One sold by now (on
 * another device, while the list was open) is left where it was sold.
 */
fun CharacterWealth.sell(ids: Iterable<String>, after: String, order: LedgerOrder): CharacterWealth =
    ids.fold(this) { wealth, id ->
        if (wealth.purchases[id]?.isSold == false) wealth.sell(id, after, order) else wealth
    }

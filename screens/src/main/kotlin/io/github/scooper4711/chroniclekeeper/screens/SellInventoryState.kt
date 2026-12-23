package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.record.wealth.sellable

/** One thing Sell Inventory offers (R5.15): its name, where it was bought, and what selling it gives back. */
data class SellableItem(
    val id: String,
    /** "Longsword", or "Healing Potion ×2". */
    val title: String,
    /** "Starting gold", or "Bought after #6-02: The Lantern Fair (1–4)". */
    val boughtWhere: String,
    val saleValue: Long,
    /** "+0.5 gp". */
    val saleText: String
)

/**
 * Sell Inventory under one adventure (`SellInventoryButton`, `SellInventorySheet`): what was bought before it and isn't
 * sold yet. The button shows only where there is something to sell.
 */
data class SellInventoryState(
    val items: List<SellableItem>,
    val currency: Currency,
    /** "Sells things bought before #6-05: Ashes Over Highhelm (1–4)". */
    val hint: String
) {
    val isShown: Boolean
        get() = items.isNotEmpty()

    /**
     * What's ticked and still listed, in the list's order: the list can change under the user while it is open.
     */
    fun ticked(chosen: Set<String>): List<SellableItem> = items.filter { it.id in chosen }

    /** "Sell", or "Sell 2 · +12 gp" once something is ticked. */
    fun sellTitle(chosen: Set<String>): String {
        val ticked = ticked(chosen)
        if (ticked.isEmpty()) return LedgerText.SELL
        return "${LedgerText.SELL} ${ticked.size} \u00b7 ${LedgerText.change(ticked.sumOf { it.saleValue }, currency)}"
    }

    internal companion object {
        val none = SellInventoryState(emptyList(), Currency.Gold, "")

        fun of(group: LedgerGroup, title: String, context: LedgerContext): SellInventoryState {
            val purchases = context.record.settings.wealth.sellable(group.id, context.ledger.order)
            return SellInventoryState(
                purchases.map { item(it, context) }, context.currency, LedgerText.sellHint(title)
            )
        }

        private fun item(purchase: Purchase, context: LedgerContext): SellableItem {
            val bought = context.ledger.groups.firstOrNull { it.id == purchase.boughtAfter }
            val title = bought?.let { LedgerText.title(it) } ?: LedgerText.EARLIER_ADVENTURE
            return SellableItem(
                id = purchase.id,
                title = LedgerText.withQuantity(purchase.name, purchase.quantity),
                boughtWhere = if (purchase.boughtAfter.isEmpty()) title else LedgerText.boughtAfter(title),
                saleValue = purchase.saleValue,
                saleText = LedgerText.change(purchase.saleValue, context.currency)
            )
        }
    }
}

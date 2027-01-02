package io.github.scooper4711.chroniclekeeper.recordimport

import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase

/** Tells the purchases a character has from the new ones, so that the same file twice adds nothing. */
internal class PurchaseMatcher(
    purchases: Map<String, Purchase>,
    /**
     * All of the character's, with the ones that wait for something else: what becomes of a line must not depend on
     * them, nor on the order.
     */
    lines: List<PurchaseLine>
) {
    /** What is the same without an ID. */
    private data class Kind(val name: String, val price: Long, val quantity: Int) {
        constructor(purchase: Purchase) :
            this(PlainText.ofItem(purchase.name), purchase.unitPrice, purchase.quantity)
    }

    private data class Placed(val kind: Kind, val boughtAfter: String) {
        constructor(purchase: Purchase) : this(Kind(purchase), purchase.boughtAfter)
    }

    sealed interface Result {
        data object New : Result

        /** The app has it: found by its ID or by what it is. */
        data class Has(val purchase: Purchase) : Result

        /** It came from this very line, so the app has it whatever the player made of it since. */
        data class CameFromHere(val purchase: Purchase) : Result
        data class Elsewhere(val purchase: Purchase) : Result

        /** Another line has its ID too, so which of them is this purchase isn't clear. */
        data class Shared(val purchase: Purchase) : Result
    }

    private val sharedIDs: Set<String> = lines.filter { it.ownID !in purchases }.mapNotNull { it.purchaseID }
        .groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    private val open = purchases.toMutableMap()
    private val results = mutableMapOf<String, Result>()

    /**
     * By the line's own ID. Each purchase answers to one line, so of k equal lines and m equal purchases, k minus m
     * lines are new.
     */
    fun match(drafts: List<PurchaseDraft>): Map<String, Result> {
        for (draft in drafts) open[draft.line.ownID]?.let { take(it, draft, Result.CameFromHere(it)) }
        rest(drafts).forEach(::matchByID)
        // First the ones sold alike, so that a sale goes to a purchase without one only when it has to.
        matchEqual(drafts) { one, other -> one.soldAfter == other.soldAfter }
        matchEqual(drafts) { _, _ -> true }
        val elsewhere = openInOrder().groupBy(::Kind)
        for (draft in rest(drafts)) {
            val other = if (draft.line.answer.isAnother) null else elsewhere[Kind(draft.purchase)]?.first()
            results[draft.line.ownID] = other?.let(Result::Elsewhere) ?: Result.New
        }
        return results
    }

    private fun matchByID(draft: PurchaseDraft) {
        val purchase = draft.line.purchaseID?.let(open::get) ?: return
        if (purchase.id in sharedIDs) {
            results[draft.line.ownID] = Result.Shared(purchase)
        } else {
            take(purchase, draft, Result.Has(purchase))
        }
    }

    private fun matchEqual(drafts: List<PurchaseDraft>, fits: (Purchase, Purchase) -> Boolean) {
        val equal = openInOrder().groupByTo(mutableMapOf(), ::Placed)
        for (draft in rest(drafts)) {
            val candidates = equal[Placed(draft.purchase)].orEmpty()
            val purchase = candidates.firstOrNull { it.id in open && fits(it, draft.purchase) } ?: continue
            take(purchase, draft, Result.Has(purchase))
        }
    }

    private fun take(purchase: Purchase, draft: PurchaseDraft, result: Result) {
        open.remove(purchase.id)
        results[draft.line.ownID] = result
    }

    private fun rest(drafts: List<PurchaseDraft>): List<PurchaseDraft> = drafts.filter { it.line.ownID !in results }

    private fun openInOrder(): List<Purchase> = open.values.sortedWith(compareBy({ it.addedAt }, { it.id }))

    /** The purchase the line names; none when the player said it is another one. */
    private val PurchaseLine.purchaseID: String?
        get() = if (answer.isAnother) null else row.purchaseID.value
}

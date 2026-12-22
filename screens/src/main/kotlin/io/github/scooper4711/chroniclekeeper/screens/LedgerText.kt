package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.LedgerGroup
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import java.util.Locale

/**
 * The words of the ledger (`WealthSection`, `WealthRows`, `PurchaseLine`, `LegalitySign`), as the Swift has them; they
 * stay here, not in resources, so that the JVM tests read what the user reads (as `BoonsState` does).
 */
object LedgerText {
    const val ADD_PURCHASE = "Add Purchase"
    const val EDIT = "Edit\u2026"
    const val SELL_AFTER = "Sell After"
    const val MOVE_TO = "Move To"
    const val UNDO_SALE = "Undo Sale"
    const val REMOVE = "Remove"
    const val UNLINK = "Unlink"
    const val LINK = "Link a Boon or Chronicle Sheet\u2026"
    const val NO_DESTINATION = "Move the purchase to an adventure first"
    const val NOT_LEGAL = "May not be Society legal"
    const val FROM_SHEET = "From the Chronicle Sheet"
    const val USE_SHEET_AMOUNT = "Use the Sheet's Amount"
    const val CLEAR_WARNING = "Clear Warning"
    const val ADVENTURE_OR_ITEM = "Adventure or Item"
    const val BOUGHT_AND_SOLD = "Bought & Sold"
    const val BALANCE = "Balance"
    const val STARTING_FUNDS_LABEL = "Starting funds"
    const val FROM_THE_CHRONICLE = "From the chronicle"
    const val INCOME_EARNED = "Income earned"
    const val OFF_SHEET = "Off sheet"
    const val BACK = "Back"
    const val SELL_INVENTORY = "Sell Inventory"
    const val SELL = "Sell"
    const val CANCEL = "Cancel"
    const val SELL_FOOTER = "Bought before this adventure and not sold yet. Selling gives back half the price."
    const val EARLIER_ADVENTURE = "an earlier adventure"
    const val FOLDED = "Collapsed"
    const val UNFOLDED = "Expanded"

    /** The section's title. */
    fun title(currency: Currency): String =
        if (currency == Currency.Credits) "Credits & Purchases" else "Gold & Purchases"

    /** The income column's title. */
    fun incomeTitle(currency: Currency): String =
        if (currency == Currency.Credits) "Credits & Earned Income" else "Treasure & Earned Income"

    /** "gold" or "credits", as the chronicle has it. */
    fun money(currency: Currency): String = if (currency == Currency.Credits) "credits" else "gold"

    fun balanceDescription(text: String): String = "Balance: $text"

    fun rowBalanceDescription(text: String): String = "Balance $text"

    fun overspent(currency: Currency): String =
        "The balance drops below zero. Move a purchase to after a later adventure, or check the " +
            "${money(currency)} entered."

    fun missingGold(count: Int, currency: Currency): String {
        val adventures = if (count == 1) "1 adventure has" else "$count adventures have"
        return "$adventures no ${money(currency)} entered yet, so the balance may be short. " +
            "Type what each chronicle gave."
    }

    /** A group's name in the ledger and in menus. */
    fun title(group: LedgerGroup): String = when (val place = group.place) {
        LedgerGroup.Place.Start -> "Before the First Adventure"
        is LedgerGroup.Place.Session -> {
            val unreported = if (place.progress.isReported) "" else " \u00B7 not reported"
            place.progress.session.adventure.titleWithLevels + unreported
        }
        LedgerGroup.Place.Unlisted -> "Adventures paizo.com no longer lists"
    }

    fun addHint(groupTitle: String): String = "Adds a purchase made after $groupTitle"

    fun sellHint(groupTitle: String): String = "Sells things bought before $groupTitle"

    fun boughtAfter(groupTitle: String): String = "Bought after $groupTitle"

    fun foldedHelp(isFolded: Boolean): String =
        if (isFolded) "Show this adventure's gold and purchases" else "Hide this adventure's gold and purchases"

    /** What a tap on a group's title does, for the screen reader. */
    fun foldedAction(isFolded: Boolean): String =
        if (isFolded) "Shows its gold and purchases" else "Hides its gold and purchases"

    /** What a menu item says. */
    fun title(item: MenuItem): String = when (item) {
        MenuItem.Edit -> EDIT
        is MenuItem.Unlink -> item.title
        MenuItem.Link -> LINK
        is MenuItem.SellAfter -> SELL_AFTER
        is MenuItem.MoveTo, is MenuItem.MoveSaleTo -> MOVE_TO
        MenuItem.UndoSale -> UNDO_SALE
        MenuItem.Remove -> REMOVE
    }

    fun foldedValue(isFolded: Boolean, summary: String): String = if (isFolded) "$FOLDED, $summary" else UNFOLDED

    fun level(level: Int): String = "Level $level"

    /** "Starting gold", "Gold earned", "Starting credits" or "Credits earned": words as the chronicle has them. */
    fun openingLabel(isStart: Boolean, currency: Currency): String {
        val money = money(currency)
        return if (isStart) "Starting $money" else "${money.replaceFirstChar { it.titlecase(Locale.ROOT) }} earned"
    }

    fun earnedLabel(groupTitle: String): String = "Earned on $groupTitle"

    /** The income field's label, which names the adventure it followed (R5.14). */
    fun incomeLabel(groupTitle: String): String = "Income earned after $groupTitle"

    fun upTo(amount: String): String = "up to $amount"

    /** "Name" or "Name ×2". */
    fun withQuantity(name: String, quantity: Int): String = if (quantity > 1) "$name \u00D7$quantity" else name

    fun spokenName(name: String, quantity: Int): String = if (quantity > 1) "$name, $quantity of them" else name

    fun sold(name: String, quantity: Int): String = "Sold: ${withQuantity(name, quantity)}"

    fun actionsFor(name: String): String = "Actions for $name"

    fun actionsForSale(name: String): String = "Actions for the sale of $name"

    /** "+5 sp" for money coming in, "−1 gp" for money going out. */
    fun change(copper: Long, currency: Currency): String =
        (if (copper > 0) "+" else "") + Money.format(copper, currency)
}

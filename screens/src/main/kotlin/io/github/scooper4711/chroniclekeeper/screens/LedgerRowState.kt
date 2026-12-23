package io.github.scooper4711.chroniclekeeper.screens

import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase

/** One line of a ledger group: what it is, and the figures after it. */
sealed interface LedgerRowState {
    /** The line's own ID (`LedgerLine.id`), which names it among its group's lines. */
    val id: String

    /** The balance after the line. */
    val balance: Figure
}

/** What a money field changes (`WealthRows.OpeningLine.field`). */
sealed interface MoneyTarget {
    /** The starting funds; none typed means the campaign's amount. */
    data object StartingFunds : MoneyTarget

    /** What the adventure with this key gave; none typed counts as nothing. */
    data class Earned(val key: String) : MoneyTarget

    /** Income earned after the adventure with this key and not on its sheet (R5.14); none typed counts as nothing. */
    data class EarnedIncome(val key: String) : MoneyTarget
}

/**
 * A money amount typed by hand (`MoneyField`): empty means none (null). `placeholder` is what could be typed.
 * `isEnabled` is false in a repeat no Replay covers (R5.12), whose gold shows but can't be typed.
 */
data class MoneyFieldState(
    val label: String,
    val amount: Long?,
    val placeholder: String,
    val target: MoneyTarget,
    val isEnabled: Boolean
)

/** Under an adventure's gold (R5.11): a mark when the amount is the chronicle sheet's, or the sheet's warning. */
sealed interface FundsNote {
    data object None : FundsNote

    /** "From the Chronicle Sheet". */
    data object FromSheet : FundsNote

    /** The sheet gives another amount than was typed: its message, which the user clears or accepts. */
    data class Warning(val id: String, val message: String) : FundsNote
}

/**
 * The line a group opens with: the starting funds, or the field for what an adventure gave (R5.1, R5.2). The line
 * under an adventure's gold for income earned after it (R5.14, the Swift's `EarnedIncomeLine`) has the same shape,
 * with no sheet's note.
 */
data class OpeningRow(
    override val id: String,
    override val balance: Figure,
    /** "Starting gold", "Gold earned" or "Income earned". */
    val label: String,
    /** The field's state; null for a group that has none. */
    val field: MoneyFieldState?,
    /** The adventure's key, for the sheet's actions; empty for the starting funds. */
    val sessionKey: String,
    val fundsNote: FundsNote,
    /** Said under the gold of a repeat no Replay covers; null otherwise. */
    val duplicateNote: String?
) : LedgerRowState

/** The mark on a purchase that may not be Society legal, or that the user linked to what allows it (R5.7, R5.10). */
sealed interface LegalitySign {
    data object None : LegalitySign

    /** A warning sign: `hint` is the reasons, `why` what the popover says over the way to link the purchase. */
    data class Warning(val label: String, val hint: String, val why: String) : LegalitySign

    /** A check for a linked purchase: `why` says what the link waives, which one it is and whose. */
    data class Check(val label: String, val why: String) : LegalitySign
}

/** A place in a purchase's or sale's menu. */
sealed interface MenuItem {
    data object Edit : MenuItem

    /** The way to unlink; `title` names what is linked ("Unlink Boon"). */
    data class Unlink(val title: String) : MenuItem

    /** The way to link a marked purchase to a boon or Chronicle Sheet. */
    data object Link : MenuItem

    /** A purchase's sale, after one of `places`. */
    data class SellAfter(val places: List<Destination>) : MenuItem

    /** A purchase, moved to after one of `places`. */
    data class MoveTo(val places: List<Destination>) : MenuItem

    /** A sale, moved to after one of `places`. */
    data class MoveSaleTo(val places: List<Destination>) : MenuItem

    data object UndoSale : MenuItem

    data object Remove : MenuItem
}

/**
 * A purchase (`PurchaseLine`): name, quantity and its sign, what it cost, and its menu. A tap asks to edit it. In a
 * locked group (R5.12) it can only be moved out or removed.
 */
data class PurchaseRow(
    override val id: String,
    override val balance: Figure,
    /** The purchase, which opens in the editor when the row is tapped. */
    val purchase: Purchase,
    /** The purchase's ID, which the menu's actions name. */
    val purchaseId: String,
    val itemId: String,
    /** "Longsword" or "Longsword ×2". */
    val name: String,
    /** What a screen reader says of the name: "Longsword, 2 of them". */
    val spokenName: String,
    /** "Level 3", which the level check goes by. */
    val levelText: String,
    /** Marked, and nothing linked that allows it: the warning sign and orange text (R5.7). */
    val isWarned: Boolean,
    val sign: LegalitySign,
    /** Says when the boon covers another purchase too; null when it doesn't. */
    val conflictNote: String?,
    /** Says when the sheet it is linked to is a duplicate credit's; null otherwise. */
    val uncountedNote: String?,
    val change: Figure,
    val actionsLabel: String,
    val isLocked: Boolean,
    val menu: List<MenuItem>
) : LedgerRowState

/** A sale, under the adventure it followed: "Sold: Longsword" and what it brought back (R5.4). */
data class SaleRow(
    override val id: String,
    override val balance: Figure,
    val purchaseId: String,
    val itemId: String,
    val name: String,
    val change: Figure,
    val actionsLabel: String,
    val menu: List<MenuItem>
) : LedgerRowState

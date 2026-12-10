package io.github.scooper4711.chroniclekeeper.ui

import android.content.Context
import androidx.core.content.edit
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.record.wealth.Money
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.screens.Figure
import io.github.scooper4711.chroniclekeeper.screens.LedgerFolds

/** The purchase editor (`PurchaseEditor`): the purchase to start from, what to do with the one it makes, and Cancel. */
typealias PurchaseEditorSlot = @Composable (initial: Purchase, onSave: (Purchase) -> Unit, onCancel: () -> Unit) -> Unit

/**
 * A money amount typed by hand (`MoneyField`): `amount` is null for none, `placeholder` is what could be typed, and
 * `onCommit` takes what was typed (null for an emptied field). The ledger's currency is `LocalLedgerCurrency`.
 */
typealias MoneyFieldSlot = @Composable (
    label: String, amount: Long?, placeholder: String, onCommit: (Long?) -> Unit
) -> Unit

/** The picker that links a purchase to a boon or Chronicle Sheet (`AccessLinkPicker`): the character, the purchase. */
typealias LinkPickerSlot = @Composable (characterId: String, purchaseId: String, onClose: () -> Unit) -> Unit

/** The currency of the ledger being drawn, for what a slot shows or reads of an amount. */
val LocalLedgerCurrency = compositionLocalOf { Currency.Gold }

/**
 * What the ledger's section draws through slots: the editor, the money field and the picker that links a purchase,
 * so the tests can draw placeholders. Without a `linkPicker` the menus and the legality popovers offer no link.
 */
class LedgerSlots(
    val editor: PurchaseEditorSlot,
    val moneyField: MoneyFieldSlot,
    val linkPicker: LinkPickerSlot? = null
) {
    companion object {
        /** What tests draw by default: a line saying where the editor will be, and the amount as read-only text. */
        val Placeholders = LedgerSlots(
            editor = { _, _, _ -> Text("Editor: E2b") },
            moneyField = { label, amount, placeholder, _ -> ReadOnlyMoney(label, amount, placeholder) }
        )

        /** What the app draws: the purchase editor, the money field and the link picker. */
        val App = LedgerSlots(
            editor = { initial, onSave, onCancel -> PurchaseEditor(initial, onSave, onCancel) },
            moneyField = { label, amount, placeholder, onCommit -> MoneyField(label, amount, placeholder, onCommit) },
            linkPicker = { characterId, purchaseId, onClose -> LinkPicker(characterId, purchaseId, onClose) }
        )
    }
}

/** The amount, or what could be typed in its place: what the tests' placeholder slot draws. */
@Composable
private fun ReadOnlyMoney(label: String, amount: Long?, placeholder: String) {
    val currency = LocalLedgerCurrency.current
    if (amount == null) {
        Text(placeholder, Modifier.semantics { contentDescription = label }, color = quiet())
    } else {
        val figure = Figure(Money.format(amount, currency), isNegative = false)
        LedgerFigure(figure, Modifier.semantics { contentDescription = label })
    }
}

/** Keeps the folded groups in the app's own preferences, under the Swift's keys (R5.13). */
/** Where the ledger keeps its folds; null draws on the user's preferences. The browser gives the demo its own. */
val LocalLedgerFolds = compositionLocalOf<LedgerFolds?> { null }

class PreferenceLedgerFolds(context: Context) : LedgerFolds {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun isFolded(characterId: String, foldingKey: String): Boolean =
        preferences.getBoolean(LedgerFolds.key(characterId, foldingKey), false)

    override fun setFolded(characterId: String, foldingKey: String, isFolded: Boolean) {
        preferences.edit { putBoolean(LedgerFolds.key(characterId, foldingKey), isFolded) }
    }

    private companion object {
        const val FILE = "ledger-folds"
    }
}

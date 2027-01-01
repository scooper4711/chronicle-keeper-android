package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.MoneyEntry
import io.github.scooper4711.chroniclekeeper.screens.TypedOutcome

/**
 * A money amount typed by hand (`MoneyField`): right-aligned digits; empty means none; text that doesn't read as
 * money is put back as it was. `KeptTextField` says when it is kept.
 *
 * The keyboard is the text one: "11 gp 2 sp" needs letters, as the Swift's numbers-and-punctuation keyboard has.
 */
@Composable
fun MoneyField(label: String, amount: Long?, placeholder: String, onCommit: (Long?) -> Unit) {
    val currency = LocalLedgerCurrency.current
    KeptTextField(
        KeptEntry(amount to currency, MoneyEntry.shown(amount, currency)) { MoneyEntry.commit(it, amount, currency) },
        KeptFieldLook(placeholder, KeyboardType.Text, TextAlign.End),
        Modifier.widthIn(max = MONEY_FIELD_WIDTH.dp).testTag(moneyFieldTag(label))
            .semantics { contentDescription = label }
    ) { outcome ->
        if (outcome is TypedOutcome.Saved) onCommit(outcome.value)
        if (outcome == TypedOutcome.Cleared) onCommit(null)
    }
}

/** The tag of the money field with this label, which the tests find. */
fun moneyFieldTag(label: String): String = "ledger.money.$label"

/** The Swift's `LedgerColumn.income`, the widest a money field draws. */
private const val MONEY_FIELD_WIDTH = 160

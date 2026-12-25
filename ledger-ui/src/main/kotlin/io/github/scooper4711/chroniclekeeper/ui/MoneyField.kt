package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.scooper4711.chroniclekeeper.record.wealth.Currency
import io.github.scooper4711.chroniclekeeper.screens.MoneyEntry

/**
 * A money amount typed by hand (`MoneyField`): right-aligned digits; empty means none; text that doesn't read as
 * money is put back as it was. Kept on Done, when the field loses focus, and when it leaves the screen with a change
 * typed (a page closed or another character chosen), which the Swift's field does by losing focus. A new amount is
 * kept too when the app goes to the background, since an app swiped away there gets no chance to (#160).
 *
 * The keyboard is the text one: "11 gp 2 sp" needs letters, as the Swift's numbers-and-punctuation keyboard has.
 */
@Composable
fun MoneyField(label: String, amount: Long?, placeholder: String, onCommit: (Long?) -> Unit) {
    val currency = LocalLedgerCurrency.current
    val text = rememberSaveable(amount, currency) { mutableStateOf(MoneyEntry.shown(amount, currency)) }
    val focus = LocalFocusManager.current
    var hadFocus by remember { mutableStateOf(false) }
    val commit by rememberUpdatedState { save(text, amount, currency, onCommit) }
    DisposableEffect(text) { onDispose { commit() } }
    // Only a new amount: the player may have emptied the field, or typed half, to look the number up in another app.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (MoneyEntry.commit(text.value, amount, currency) is MoneyEntry.Outcome.Saved) commit()
    }
    OutlinedTextField(
        value = text.value,
        onValueChange = { text.value = it },
        modifier = Modifier.widthIn(max = MONEY_FIELD_WIDTH.dp).testTag(moneyFieldTag(label))
            .semantics { contentDescription = label }
            .onFocusChanged { state ->
                if (hadFocus && !state.isFocused) commit()
                hadFocus = state.isFocused
            },
        placeholder = { Text(placeholder) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            textAlign = TextAlign.End, fontFeatureSettings = "tnum"
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() })
    )
}

/** What leaving the field does with the text typed: nothing, none, a new amount, or the old text back. */
private fun save(text: MutableState<String>, amount: Long?, currency: Currency, onCommit: (Long?) -> Unit) {
    when (val outcome = MoneyEntry.commit(text.value, amount, currency)) {
        MoneyEntry.Outcome.Unchanged -> Unit
        MoneyEntry.Outcome.Cleared -> onCommit(null)
        is MoneyEntry.Outcome.Saved -> {
            text.value = outcome.text
            onCommit(outcome.amount)
        }
        is MoneyEntry.Outcome.Refused -> text.value = outcome.text
    }
}

/** The tag of the money field with this label, which the tests find. */
fun moneyFieldTag(label: String): String = "ledger.money.$label"

/** The Swift's `LedgerColumn.income`, the widest a money field draws. */
private const val MONEY_FIELD_WIDTH = 160

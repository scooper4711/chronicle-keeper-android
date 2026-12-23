package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemGame
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.screens.PurchaseDraft
import io.github.scooper4711.chroniclekeeper.screens.PurchaseText

/** The game whose items the editor suggests, from the ledger being drawn; null where there is none. */
val LocalItemGame = compositionLocalOf<ItemGame?> { null }

/**
 * The item data the editor suggests from. Empty until the bundle brings `items.json` (package E1): every name typed
 * is then a custom item, with the user's own price, level and rarity.
 */
val LocalItemPrices = compositionLocalOf { ItemPriceList(emptyList()) }

/**
 * Adds or edits a purchase in place (`PurchaseEditor`, R5.3): the item's name with suggestions right under it, the
 * quantity, the price of one, a note on whose price it is, a custom item's level and rarity, and Cancel with Add or
 * Save. What it holds is a `PurchaseDraft`, kept while the editor is open; a rotation starts it again from `initial`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchaseEditor(initial: Purchase, onSave: (Purchase) -> Unit, onCancel: () -> Unit) {
    val currency = LocalLedgerCurrency.current
    val game = LocalItemGame.current
    val items = LocalItemPrices.current
    var draft by remember(initial.id, currency, game, items) {
        mutableStateOf(PurchaseDraft.of(initial, currency, game, items))
    }
    Column(
        Modifier.fillMaxWidth().padding(6.dp).testTag(PURCHASE_EDITOR)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NameField(draft, isNew = draft.isNew) { draft = it }
            QuantityStepper(draft.quantity) { draft = draft.setQuantity(it) }
            PriceField(draft.priceText) { draft = draft.setPriceText(it) }
        }
        ItemSuggestions(draft.suggestionRows) { draft = draft.pick(it) }
        PriceNoteView(draft.priceNote) { draft = draft.setPriceText(it) }
        if (draft.isCustom) {
            CustomItemFields(draft.item.level, draft.item.rarity, { draft = draft.setLevel(it) }) {
                draft = draft.setRarity(it)
            }
        }
        EditorButtons(draft, onCancel) { draft.finish()?.let(onSave) }
    }
}

@Composable
private fun NameField(draft: PurchaseDraft, isNew: Boolean, onChange: (PurchaseDraft) -> Unit) {
    val focus = remember { FocusRequester() }
    OutlinedTextField(
        value = draft.name,
        onValueChange = { onChange(draft.typeName(it)) },
        modifier = Modifier.widthIn(min = NAME_MIN_WIDTH.dp).focusRequester(focus).testTag(PURCHASE_NAME),
        label = { Text(PurchaseText.ITEM) },
        placeholder = { Text(PurchaseText.ITEM_PROMPT) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        // Return takes the first suggestion, as the Swift's field does.
        keyboardActions = KeyboardActions(onNext = { onChange(draft.pickFirst()) })
    )
    LaunchedEffect(focus) { if (isNew) focus.requestFocus() }
}

@Composable
private fun PriceField(text: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.widthIn(min = PRICE_MIN_WIDTH.dp, max = PRICE_MAX_WIDTH.dp).testTag(PURCHASE_PRICE)
            .semantics { contentDescription = PurchaseText.PRICE_LABEL },
        label = { Text(PurchaseText.PRICE) },
        placeholder = { Text(PurchaseText.PRICE_PROMPT) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
    )
}

@Composable
private fun EditorButtons(draft: PurchaseDraft, onCancel: () -> Unit, onFinish: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onCancel, Modifier.testTag(PURCHASE_CANCEL)) { Text(PurchaseText.CANCEL) }
        Button(onFinish, Modifier.testTag(PURCHASE_FINISH), enabled = draft.canFinish) { Text(draft.finishLabel) }
    }
}

const val PURCHASE_EDITOR = "ledger.editor"
const val PURCHASE_NAME = "ledger.editor.name"
const val PURCHASE_PRICE = "ledger.editor.price"
const val PURCHASE_CANCEL = "ledger.editor.cancel"
const val PURCHASE_FINISH = "ledger.editor.finish"

private const val NAME_MIN_WIDTH = 160
private const val PRICE_MIN_WIDTH = 110
private const val PRICE_MAX_WIDTH = 170

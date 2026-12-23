package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.record.wealth.PricedItem
import io.github.scooper4711.chroniclekeeper.record.wealth.Rarity
import io.github.scooper4711.chroniclekeeper.screens.PurchaseDraft
import io.github.scooper4711.chroniclekeeper.screens.PurchaseDraft.PriceNote
import io.github.scooper4711.chroniclekeeper.screens.PurchaseText

/**
 * "Qty", the number and a stepper: the Swift's short field and stepper. Here the stepper alone sets it, kept between
 * 1 and 999 by the draft; a long press on a step is not offered, so 50 arrows take a while (owed: a typed field).
 */
@Composable
fun QuantityStepper(quantity: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(PurchaseText.QUANTITY_SHORT, color = quiet())
        StepButton("\u2212", "Fewer", Modifier.testTag(QUANTITY_DOWN)) { onChange(quantity - 1) }
        Text(
            quantity.toString(),
            Modifier.widthIn(min = 32.dp).semantics { contentDescription = "${PurchaseText.QUANTITY}: $quantity" },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum")
        )
        StepButton("+", "More", Modifier.testTag(QUANTITY_UP)) { onChange(quantity + 1) }
    }
}

/** The items matching what was typed, one plain row each; a tap fills the item's price and level. */
@Composable
fun ItemSuggestions(rows: List<PurchaseDraft.SuggestionRow>, pick: (PricedItem) -> Unit) {
    if (rows.isEmpty()) return
    BoxWithConstraints(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp))
    ) {
        // On a phone the facts would leave a long name a few letters a line: they go under it, as at the largest text.
        val isStacked = isLargeText() || maxWidth < FACTS_BESIDE_FROM
        Column { for (row in rows) SuggestionLine(row, isStacked) { pick(row.item) } }
    }
}

@Composable
private fun SuggestionLine(row: PurchaseDraft.SuggestionRow, isStacked: Boolean, onPick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = PurchaseText.SUGGESTION_HINT, role = Role.Button, onClick = onPick)
            .padding(horizontal = 8.dp, vertical = 5.dp).testTag(suggestionTag(row.item.id))
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(row.item.id)
            Text(row.item.name, Modifier.weight(1f))
            if (!isStacked) SuggestionFacts(row)
        }
        // Each fact goes on the next line when it doesn't fit.
        if (isStacked) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SuggestionFacts(row) }
    }
}

@Composable
private fun SuggestionFacts(row: PurchaseDraft.SuggestionRow) {
    row.rarity?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = warningInk()) }
    Text(row.level, style = MaterialTheme.typography.labelSmall, color = quiet())
    Text(row.price, Modifier.widthIn(min = 90.dp), textAlign = TextAlign.End, style = tabular())
}

/** How wide the suggestions must be for an item's rarity, level and price beside its name. */
private val FACTS_BESIDE_FROM = 420.dp

/** Says whose price this is: the item data's overridden (with a way back), or a custom item's. */
@Composable
fun PriceNoteView(note: PriceNote?, useCatalogPrice: (String) -> Unit) {
    when (note) {
        null -> Unit
        is PriceNote.Overridden -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                note.text,
                Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                color = quiet()
            )
            TextButton({ useCatalogPrice(note.catalogText) }, Modifier.testTag(USE_CATALOG_PRICE)) {
                Text(note.buttonLabel)
            }
        }
        PriceNote.Custom -> Text(PriceNote.Custom.TEXT, style = MaterialTheme.typography.labelMedium, color = quiet())
    }
}

/** Level and rarity of an item typed by hand, which the legality marks need (R5.7). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomItemFields(level: Int, rarity: Rarity, onLevel: (Int) -> Unit, onRarity: (Rarity) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(PurchaseText.itemLevel(level), Modifier.testTag(ITEM_LEVEL))
            StepButton("\u2212", "Lower level") { onLevel(level - 1) }
            StepButton("+", "Higher level") { onLevel(level + 1) }
        }
        // Chips, which wrap: in one segmented button of four parts, "Uncommon" broke inside the word on a phone.
        FlowRow(
            Modifier.selectableGroup().semantics { contentDescription = PurchaseText.RARITY },
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (each in Rarity.entries) {
                FilterChip(
                    selected = each == rarity, onClick = { onRarity(each) },
                    label = { Text(PurchaseText.rarity(each)) },
                    modifier = Modifier.semantics { role = Role.RadioButton }
                )
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(
        onClick,
        modifier.semantics { contentDescription = description; onClick(description) { onClick(); true } }
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium)
    }
}

fun suggestionTag(itemId: String): String = "ledger.editor.suggestion.$itemId"

const val QUANTITY_DOWN = "ledger.editor.quantity.down"
const val QUANTITY_UP = "ledger.editor.quantity.up"
const val USE_CATALOG_PRICE = "ledger.editor.useCatalogPrice"
const val ITEM_LEVEL = "ledger.editor.level"

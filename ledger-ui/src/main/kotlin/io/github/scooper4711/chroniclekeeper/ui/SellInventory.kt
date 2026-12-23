package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.screens.LedgerGroupState
import io.github.scooper4711.chroniclekeeper.screens.LedgerScreen
import io.github.scooper4711.chroniclekeeper.screens.LedgerState
import io.github.scooper4711.chroniclekeeper.screens.LedgerText
import io.github.scooper4711.chroniclekeeper.screens.SellInventoryState
import io.github.scooper4711.chroniclekeeper.screens.SellableItem

/** The tag of a group's "Sell Inventory": `ledger.sell.<folding key>`. */
fun ledgerSellTag(foldingKey: String): String = "ledger.sell.$foldingKey"

/** The tag of the list's Sell button, which sells what is ticked. */
const val SELL_CHOSEN = "ledger.sell-chosen"

/** The tag of one item of the list, `ledger.sell.item.<purchase ID>`. */
fun sellItemTag(purchaseId: String): String = "ledger.sell.item.$purchaseId"

/**
 * Sell Inventory, beside Add Purchase (`SellInventoryButton`, R5.15): opens a list of what was bought before this
 * adventure and isn't sold yet. Shows nothing when there's nothing to sell.
 */
@Composable
fun SellInventoryButton(group: LedgerGroupState, context: LedgerLineContext) {
    val sale = group.sellInventory
    if (!sale.isShown) return
    val description = "${LedgerText.SELL_INVENTORY}. ${sale.hint}"
    TextButton(
        { context.screen.openSale(context.characterId, group.id) },
        Modifier.testTag(ledgerSellTag(group.foldingKey)).semantics { contentDescription = description }
    ) {
        // No icon: Material's core set has none for a sale, and its door-and-arrow reads as "go in".
        Text(LedgerText.SELL_INVENTORY)
    }
}

/**
 * The open list of this character, over the page. The page draws it, not the group whose button opened it: the group
 * is drawn afresh when a rotation changes the panes, and the list would close with it (#118).
 */
@Composable
fun SellInventoryHost(characterId: String, ledger: LedgerState, screen: LedgerScreen) {
    val open = screen.selling.collectAsStateWithLifecycle().value ?: return
    if (open.characterId != characterId) return
    val group = ledger.groups.firstOrNull { it.id == open.groupId } ?: return
    SellInventoryDialog(group.sellInventory, open.chosen, screen) { ids ->
        screen.sell(characterId, ids, after = group.id)
    }
}

/**
 * The list to sell from (`SellInventorySheet`): each item with where it was bought and what it gives back, and one
 * button that sells what's ticked, with the total.
 */
@Composable
private fun SellInventoryDialog(
    sale: SellInventoryState,
    chosen: List<String>,
    screen: LedgerScreen,
    onSell: (List<String>) -> Unit
) {
    val ticked = sale.ticked(chosen.toSet())
    Dialog(onDismissRequest = screen::closeSale) {
        Surface(
            Modifier.widthIn(max = DIALOG_MAX_WIDTH.dp).heightIn(max = DIALOG_MAX_HEIGHT.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(LedgerText.SELL_INVENTORY, style = MaterialTheme.typography.titleMedium)
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(sale.items, key = { it.id }) { item ->
                        SellableRow(item, isTicked = item.id in chosen) { screen.choose(item.id, it) }
                    }
                }
                Text(LedgerText.SELL_FOOTER, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(screen::closeSale) { Text(LedgerText.CANCEL) }
                    TextButton(
                        { onSell(ticked.map { it.id }); screen.closeSale() },
                        Modifier.testTag(SELL_CHOSEN),
                        enabled = ticked.isNotEmpty()
                    ) { Text(sale.sellTitle(chosen.toSet())) }
                }
            }
        }
    }
}

/** One item with its tick box; the whole row ticks, not just the box. */
@Composable
private fun SellableRow(item: SellableItem, isTicked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(sellItemTag(item.id))
            .toggleable(isTicked, role = Role.Checkbox, onValueChange = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = isTicked, onCheckedChange = null)
        // The price goes under the name at the largest text, where beside it a name broke inside a word.
        val isLarge = isLargeText()
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(item.title)
            Text(item.boughtWhere, style = MaterialTheme.typography.bodySmall)
            if (isLarge) Text(item.saleText)
        }
        if (!isLarge) Text(item.saleText, Modifier.padding(start = 8.dp))
    }
}

/** As the link picker's: a list that fits a phone and doesn't fill a tablet. */
private const val DIALOG_MAX_WIDTH = 560
private const val DIALOG_MAX_HEIGHT = 640

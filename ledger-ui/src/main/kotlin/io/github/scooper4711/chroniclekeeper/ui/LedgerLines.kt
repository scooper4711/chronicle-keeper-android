package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.FundsNote
import io.github.scooper4711.chroniclekeeper.screens.LedgerRowState
import io.github.scooper4711.chroniclekeeper.screens.LedgerScreen
import io.github.scooper4711.chroniclekeeper.screens.LedgerText
import io.github.scooper4711.chroniclekeeper.screens.MenuItem
import io.github.scooper4711.chroniclekeeper.screens.OpeningRow
import io.github.scooper4711.chroniclekeeper.screens.PurchaseRow
import io.github.scooper4711.chroniclekeeper.screens.SaleRow

/** What a ledger line needs to draw and to act: whose ledger, its screen, the slots, and whether the columns fit. */
class LedgerLineContext(
    val characterId: String,
    val screen: LedgerScreen,
    val slots: LedgerSlots,
    val isColumns: Boolean
)

/** One line of a group: the opening line, a purchase or a sale (`LedgerGroupView.row`). */
@Composable
fun LedgerLine(row: LedgerRowState, context: LedgerLineContext) {
    when (row) {
        is OpeningRow -> OpeningLine(row, context)
        is PurchaseRow -> PurchaseLine(row, context)
        is SaleRow -> SaleLine(row, context)
    }
}

/** The line a group opens with: the starting funds, or the field for what an adventure gave (R5.1, R5.2). */
@Composable
private fun OpeningLine(row: OpeningRow, context: LedgerLineContext) {
    LedgerLineLayout(
        LedgerLineFrame(context.isColumns, row.balance, AmountColumn.Income),
        label = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(row.label)
                FundsNoteView(row, context)
                row.duplicateNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = warningInk()) }
            }
        },
        amount = {
            row.field?.let { field ->
                if (field.isEnabled) {
                    context.slots.moneyField(field.label, field.amount, field.placeholder) { typed ->
                        context.screen.commit(context.characterId, field.target, typed)
                    }
                } else {
                    // A repeat no Replay covers shows its gold, but it can't be typed (R5.12).
                    LedgerSlots.Placeholders.moneyField(field.label, field.amount, field.placeholder) {}
                }
            }
        },
        actions = {}
    )
}

/** Under an adventure's gold (R5.11): a mark when the amount is the sheet's, or the warning when it differs. */
@Composable
private fun FundsNoteView(row: OpeningRow, context: LedgerLineContext) {
    when (val note = row.fundsNote) {
        FundsNote.None -> Unit
        FundsNote.FromSheet -> Text(LedgerText.FROM_SHEET, style = MaterialTheme.typography.bodySmall, color = quiet())
        is FundsNote.Warning -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(note.message, style = MaterialTheme.typography.bodySmall, color = warningInk())
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ context.screen.useSheetAmount(context.characterId, row.sessionKey) }) {
                    Text(LedgerText.USE_SHEET_AMOUNT)
                }
                TextButton({ context.screen.clearWarning(context.characterId, row.sessionKey, note.id) }) {
                    Text(LedgerText.CLEAR_WARNING)
                }
            }
        }
    }
}

/** A purchase: name, quantity and its sign, what it cost, and its menu. A tap asks to edit it (`PurchaseLine`). */
@Composable
private fun PurchaseLine(row: PurchaseRow, context: LedgerLineContext) {
    var isLinking by remember { mutableStateOf(false) }
    val picker = context.slots.linkPicker
    val link: (() -> Unit)? = picker?.let { { isLinking = true } }
    val edit = { context.screen.edit(context.characterId, row.purchaseId) }
    val tap = if (row.isLocked) Modifier else Modifier.clickable(onClickLabel = LedgerText.EDIT, onClick = edit)
    Column(tap) {
        LedgerLineLayout(
            LedgerLineFrame(context.isColumns, row.balance, AmountColumn.BoughtAndSold),
            label = { PurchaseLabel(row, link, context) },
            amount = { LedgerFigure(row.change) },
            actions = { PurchaseMenu(row, context, edit, link) }
        )
    }
    if (isLinking && picker != null) picker(context.characterId, row.purchaseId) { isLinking = false }
}

@Composable
private fun PurchaseLabel(row: PurchaseRow, link: (() -> Unit)?, context: LedgerLineContext) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            ItemIcon(row.itemId)
            LegalitySignView(row.sign, ledgerSignTag(row.purchaseId), link) {
                context.screen.unlink(context.characterId, row.purchaseId)
            }
            NameAndLevel(row)
        }
        row.conflictNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = warningInk()) }
        row.uncountedNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = warningInk()) }
    }
}

/** The name with the level beside it, or under it where a long name or a large font leaves no room (R5.3). */
@Composable
private fun NameAndLevel(row: PurchaseRow) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(row.name, color = if (row.isWarned) warningInk() else Color.Unspecified)
        Text(row.levelText, style = MaterialTheme.typography.bodySmall, color = quiet())
    }
}

@Composable
private fun PurchaseMenu(row: PurchaseRow, context: LedgerLineContext, edit: () -> Unit, link: (() -> Unit)?) {
    val screen = context.screen
    val id = context.characterId
    // Without a picker there is no way to link, so the item is left out (package E2b brings the picker).
    val items = row.menu.filter { it != MenuItem.Link || link != null }
    val actions = MenuActions(
        onItem = { item ->
            when (item) {
                MenuItem.Edit -> edit()
                is MenuItem.Unlink -> screen.unlink(id, row.purchaseId)
                MenuItem.Link -> link?.invoke()
                MenuItem.Remove -> screen.remove(id, row.purchaseId)
                else -> Unit
            }
        },
        onPlace = { item, place ->
            when (item) {
                is MenuItem.SellAfter -> screen.sell(id, row.purchaseId, place.id)
                is MenuItem.MoveTo -> screen.move(id, row.purchaseId, place.id)
                else -> Unit
            }
        }
    )
    LedgerMenu(row.purchaseId, row.actionsLabel, items, actions)
}

/** A sale, under the adventure it followed: "Sold: Longsword" and what it brought back (`SaleLine`). */
@Composable
private fun SaleLine(row: SaleRow, context: LedgerLineContext) {
    val screen = context.screen
    val id = context.characterId
    val actions = MenuActions(
        onItem = { item -> if (item == MenuItem.UndoSale) screen.undoSale(id, row.purchaseId) },
        onPlace = { item, place -> if (item is MenuItem.MoveSaleTo) screen.sell(id, row.purchaseId, place.id) }
    )
    LedgerLineLayout(
        LedgerLineFrame(context.isColumns, row.balance, AmountColumn.BoughtAndSold),
        label = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ItemIcon(row.itemId, Modifier.alpha(SOLD_ALPHA))
                Text(row.name, color = quiet())
            }
        },
        amount = { LedgerFigure(row.change) },
        actions = { LedgerMenu(row.purchaseId, row.actionsLabel, row.menu, actions) }
    )
}

private const val SOLD_ALPHA = 0.6f

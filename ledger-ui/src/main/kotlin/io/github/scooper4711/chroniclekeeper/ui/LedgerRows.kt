package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.Figure
import io.github.scooper4711.chroniclekeeper.screens.LedgerColumns
import io.github.scooper4711.chroniclekeeper.screens.LedgerText

/** Which column a line's amount goes in: money coming in, or bought and sold. */
enum class AmountColumn { Income, BoughtAndSold }

/** How a ledger line is laid out: in columns or not (`isColumns`), the `balance` after it, and its amount's column. */
data class LedgerLineFrame(val isColumns: Boolean, val balance: Figure, val column: AmountColumn)

/**
 * A ledger line's columns (`LedgerLineLayout`): what it is, money coming in, money spent or got back from a sale, the
 * balance after it, and its menu. Where the ledger has no room for the columns (`isColumns` false, as
 * `LedgerColumns.fit` decides) the figures go on a second line, without the empty column.
 */
@Composable
fun LedgerLineLayout(
    frame: LedgerLineFrame,
    label: @Composable () -> Unit,
    amount: @Composable () -> Unit,
    actions: @Composable () -> Unit
) {
    val (isColumns, balance, column) = frame
    if (isColumns) {
        Row(horizontalArrangement = Arrangement.spacedBy(LedgerColumns.SPACING.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f).widthIn(min = LedgerColumns.MINIMUM_LABEL.dp)) { label() }
            Cell(LedgerColumns.INCOME) { if (column == AmountColumn.Income) amount() }
            Cell(LedgerColumns.CHANGE) { if (column == AmountColumn.BoughtAndSold) amount() }
            BalanceAndActions(balance, actions)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            label()
            Row(Modifier, Arrangement.spacedBy(LedgerColumns.SPACING.dp), Alignment.Top) {
                Spacer(Modifier.weight(1f))
                amount()
                BalanceAndActions(balance, actions)
            }
        }
    }
}

@Composable
private fun Cell(width: Int, content: @Composable () -> Unit) {
    Box(Modifier.width(width.dp), contentAlignment = Alignment.TopEnd) { content() }
}

@Composable
private fun BalanceAndActions(balance: Figure, actions: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(LedgerColumns.SPACING.dp), verticalAlignment = Alignment.Top) {
        val description = LedgerText.rowBalanceDescription(balance.text)
        LedgerFigure(
            // Wider than its column where a large font needs it: a balance cut short reads as another amount.
            balance, Modifier.widthIn(min = LedgerColumns.BALANCE.dp).semantics { contentDescription = description }
        )
        Box(Modifier.size(LedgerColumns.ACTIONS.dp), contentAlignment = Alignment.Center) { actions() }
    }
}

/** The column titles over the ledger's lines (`LedgerHeader`); drawn only where the columns fit. */
@Composable
fun LedgerHeader(titles: List<String>) {
    val style = MaterialTheme.typography.labelMedium
    Row(
        Modifier.fillMaxWidth().padding(horizontal = LedgerColumns.SIDE_ROOM.dp),
        horizontalArrangement = Arrangement.spacedBy(LedgerColumns.SPACING.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val label = Modifier.weight(1f).widthIn(min = LedgerColumns.MINIMUM_LABEL.dp)
        Text(titles[0], label, style = style, color = quiet())
        HeaderCell(titles[1], LedgerColumns.INCOME)
        HeaderCell(titles[2], LedgerColumns.CHANGE)
        HeaderCell(titles[3], LedgerColumns.BALANCE)
        Spacer(Modifier.width(LedgerColumns.ACTIONS.dp))
    }
}

@Composable
private fun HeaderCell(title: String, width: Int) {
    Text(
        title, Modifier.width(width.dp), style = MaterialTheme.typography.labelMedium, color = quiet(),
        textAlign = TextAlign.End
    )
}

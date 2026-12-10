package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.LedgerColumns
import io.github.scooper4711.chroniclekeeper.screens.LedgerNotes
import io.github.scooper4711.chroniclekeeper.screens.LedgerState

/**
 * The character's gold and purchases (`WealthSection`, R5): the balance on the title's line, notes on what may be
 * wrong with it, then the ledger, oldest first in the order credit was banked. The editor and the money field are
 * the `slots`' (package E2b); the Swift's read of the item data off the main thread before the first purchase is
 * added waits for the editor, which is what reads it.
 */
@Composable
fun WealthSection(
    page: CharacterPageState,
    context: PageContext,
    modifier: Modifier = Modifier,
    slots: LedgerSlots = LedgerSlots.Placeholders
) {
    val ledger = page.ledger
    val editing by context.screen.ledger.editing.collectAsStateWithLifecycle()
    val android = LocalContext.current
    val given = LocalLedgerFolds.current
    val folds = remember(android, given) { given ?: PreferenceLedgerFolds(android) }
    CollapsibleSection(ledger.title, LEDGER_SECTION, modifier, trailing = { Balance(ledger) }) {
        LedgerNotesView(ledger.notes)
        BoxWithConstraints {
            val isColumns = LedgerColumns.fit(maxWidth.value.toInt())
            val line = LedgerLineContext(page.id, context.screen.ledger, slots, isColumns)
            CompositionLocalProvider(
                LocalLedgerCurrency provides ledger.currency, LocalItemGame provides ledger.game,
                LocalLinkPicker provides context.screen.ledger.linkPicker
            ) {
                Column {
                    if (isColumns) LedgerHeader(ledger.columnTitles)
                    for (group in ledger.groups) {
                        // By group, not by place: a session added above must not take another's typed gold.
                        key(group.foldingKey) {
                            HorizontalDivider()
                            LedgerGroupView(group, line, folds, editing)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Balance(ledger: LedgerState) {
    val description = ledger.balanceDescription
    // One reading, "Balance: 12 gp", not the description and then the figure again.
    Row(Modifier.testTag(LEDGER_BALANCE).clearAndSetSemantics { contentDescription = description }) {
        LedgerFigure(ledger.balance)
    }
}

/** Says when the balance went below zero, and how many adventures have no gold entered (R5.2, R5.6). */
@Composable
private fun LedgerNotesView(notes: LedgerNotes) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        notes.overspent?.let {
            Row(
                Modifier.testTag(LEDGER_OVERSPENT), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Warning, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
        notes.missingGold?.let {
            Text(it, Modifier.testTag(LEDGER_MISSING_GOLD), style = MaterialTheme.typography.bodySmall, color = quiet())
        }
    }
}

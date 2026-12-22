package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.record.wealth.Purchase
import io.github.scooper4711.chroniclekeeper.screens.LedgerEditing
import io.github.scooper4711.chroniclekeeper.screens.Folds
import io.github.scooper4711.chroniclekeeper.screens.LedgerGroupState
import io.github.scooper4711.chroniclekeeper.screens.LedgerText
import io.github.scooper4711.chroniclekeeper.screens.PurchaseRow

/**
 * One group of the ledger (`LedgerGroupView`): its title, which folds it, then its opening line, its sales and
 * purchases, and a way to add one. The fold is kept per character and group across launches (R5.13). A locked group
 * is half opaque. The Swift's drops onto a group are the rows' menus here.
 */
@Composable
fun LedgerGroupView(group: LedgerGroupState, context: LedgerLineContext, folds: Folds, editing: LedgerEditing) {
    var isFolded by remember(context.characterId, group.foldingKey) {
        mutableStateOf(folds.isFolded(Folds.ledgerKey(context.characterId, group.foldingKey)))
    }
    Column(Modifier.fillMaxWidth()) {
        GroupTitle(group, isFolded) {
            isFolded = !isFolded
            folds.setFolded(Folds.ledgerKey(context.characterId, group.foldingKey), isFolded)
        }
        if (!isFolded) {
            Column(Modifier.alpha(if (group.isLocked) LOCKED_ALPHA else 1f)) {
                // By line, not by place: a typed amount stays with its own line when one is added above it.
                group.rows.indices.forEach { index ->
                    key(group.rows[index].id) { GroupLine(group, index, context, editing) }
                }
            }
            AddOrEdit(group, context, editing)
        }
    }
}

@Composable
private fun GroupLine(group: LedgerGroupState, index: Int, context: LedgerLineContext, editing: LedgerEditing) {
    val row = group.rows[index]
    val stripe = if (group.isStriped(index)) MaterialTheme.colorScheme.onSurface.copy(alpha = STRIPE_ALPHA) else null
    val base = Modifier.fillMaxWidth().testTag(ledgerRowTag(group.foldingKey, row.id))
    val striped = if (stripe != null) base.background(stripe) else base
    Column(striped.padding(horizontal = 6.dp, vertical = 5.dp)) {
        val isEdited = row is PurchaseRow && editing == LedgerEditing.Editing(context.characterId, row.purchaseId)
        if (row is PurchaseRow && isEdited) {
            Editor(row.purchase, context)
        } else {
            LedgerLine(row, context)
        }
    }
}

@Composable
private fun AddOrEdit(group: LedgerGroupState, context: LedgerLineContext, editing: LedgerEditing) {
    val isAdding = editing == LedgerEditing.Adding(context.characterId, group.id)
    Column(Modifier.padding(6.dp)) {
        if (isAdding) {
            // The same new purchase while the editor is open, so what the editor holds is not made again.
            val fresh = remember(group.id) { Purchase(name = "", unitPrice = 0, boughtAfter = group.id) }
            Editor(fresh, context)
        } else if (group.canAdd) {
            val description = "${LedgerText.ADD_PURCHASE}. ${group.addHint}"
            // Wraps where the two don't fit on one line: a phone with a large font.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    { context.screen.add(context.characterId, group.id) },
                    Modifier.testTag(ledgerAddTag(group.foldingKey)).semantics { contentDescription = description }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, Modifier.size(18.dp))
                    Text(LedgerText.ADD_PURCHASE, Modifier.padding(start = 6.dp))
                }
                SellInventoryButton(group, context)
            }
        }
    }
}

/** Edits a purchase in place; a new one is saved only when the user adds it (`editor(for:)`). */
@Composable
private fun Editor(purchase: Purchase, context: LedgerLineContext) {
    context.slots.editor(purchase, { context.screen.save(context.characterId, it) }, { context.screen.close() })
}

/** A group's name in bold across all the columns, with the character's level there for an adventure. */
@Composable
private fun GroupTitle(group: LedgerGroupState, isFolded: Boolean, onToggle: () -> Unit) {
    val turn by animateFloatAsState(if (isFolded) 0f else OPEN_DEGREES, label = "ledger chevron")
    val value = LedgerText.foldedValue(isFolded, group.summary)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(ledgerGroupTag(group.foldingKey))
            .clickable(onClickLabel = LedgerText.foldedAction(isFolded), role = Role.Button, onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = value
            },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                Modifier.size(16.dp).rotate(turn), tint = quiet()
            )
            Text(
                group.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )
            group.levelText?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet()) }
        }
        if (isFolded) {
            Text(
                group.summary, Modifier.padding(start = 24.dp), style = tabular(MaterialTheme.typography.bodySmall),
                color = quiet()
            )
        }
    }
}

private const val OPEN_DEGREES = 90f
private const val LOCKED_ALPHA = 0.5f
private const val STRIPE_ALPHA = 0.05f

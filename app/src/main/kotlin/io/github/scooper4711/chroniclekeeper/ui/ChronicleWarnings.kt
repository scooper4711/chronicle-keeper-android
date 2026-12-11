package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.ElsewhereState
import io.github.scooper4711.chroniclekeeper.screens.SheetWarningState

// What a sheet's reading says against the record (`SheetWarningViews`, `SheetElsewhereRow`): nothing is blocked, and
// the user clears a warning once satisfied.

/** One warning about a sheet, in words, with its buttons. */
@Composable
fun SheetWarningRow(
    warning: SheetWarningState,
    onUseSheetAmount: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().testTag(SHEET_WARNING), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SheetWarningText(warning.message)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (warning.offersSheetAmount) {
                OutlinedButton(onClick = onUseSheetAmount, Modifier.testTag(SHEET_USE_AMOUNT)) {
                    Text(SheetWarningState.USE_AMOUNT)
                }
            }
            OutlinedButton(onClick = onClear, Modifier.testTag(SHEET_CLEAR_WARNING)) { Text(SheetWarningState.CLEAR) }
        }
    }
}

/** A disagreement between the sheet and the record, in words, with the warning's sign. */
@Composable
fun SheetWarningText(text: String, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Default.Warning, contentDescription = null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.tertiary
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Under an unreported sheet: its session seems to be reported for another of the user's characters. Nothing moves on
 * its own; the user moves the sheet, or keeps waiting for a corrected report (R1.15).
 */
@Composable
fun SheetElsewhereRow(elsewhere: ElsewhereState, onMove: () -> Unit, onKeepWaiting: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag(SHEET_ELSEWHERE), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SheetWarningText(elsewhere.text)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onMove, Modifier.testTag(SHEET_MOVE)) { Text(elsewhere.moveText) }
            OutlinedButton(onClick = onKeepWaiting, Modifier.testTag(SHEET_KEEP_WAITING)) {
                Text(ElsewhereState.KEEP_WAITING)
            }
        }
    }
}

const val SHEET_WARNING = "sheet-warning"
const val SHEET_USE_AMOUNT = "sheet-use-amount"
const val SHEET_CLEAR_WARNING = "sheet-clear-warning"
const val SHEET_ELSEWHERE = "sheet-elsewhere"
const val SHEET_MOVE = "sheet-move"
const val SHEET_KEEP_WAITING = "sheet-keep-waiting"

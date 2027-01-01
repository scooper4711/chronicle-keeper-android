package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.AdventureRowState
import io.github.scooper4711.chroniclekeeper.screens.ChronicleNumberEntry
import io.github.scooper4711.chroniclekeeper.screens.ChronicleNumberState
import io.github.scooper4711.chroniclekeeper.screens.ChronicleNumberText
import io.github.scooper4711.chroniclekeeper.screens.TypedOutcome

/**
 * A session's Chronicle number on its page (`ChronicleNumberField`): the one the player typed or, in gray, the one
 * the app counts, with where it comes from under it. Emptied, the field goes back to counting. It saves when the
 * ledger's amounts do (`KeptTextField`).
 */
@Composable
fun ChronicleNumberField(number: ChronicleNumberState, onCommit: (Int?) -> Unit) {
    var isRefused by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        KeptTextField(
            KeptEntry(number.known, ChronicleNumberEntry.shown(number.known)) {
                ChronicleNumberEntry.commit(it, number.known)
            },
            KeptFieldLook(number.counted, KeyboardType.Number, TextAlign.Start),
            Modifier.widthIn(max = if (isLargeText()) LARGE_WIDTH else WIDTH).testTag(CHRONICLE_NUMBER)
                .semantics { contentDescription = FIELD_LABEL }
        ) { outcome ->
            isRefused = outcome is TypedOutcome.Refused
            if (outcome is TypedOutcome.Saved) onCommit(outcome.value)
            if (outcome == TypedOutcome.Cleared) onCommit(null)
        }
        if (isRefused) {
            Text(
                ChronicleNumberText.REFUSED, color = MaterialTheme.colorScheme.error,
                // TalkBack reads it as it appears: the cursor has left the field by then.
                modifier = Modifier.testTag(CHRONICLE_NUMBER_REFUSED)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
        val note = number.note(rememberDayFormats())
        if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodyMedium, color = quiet())
    }
}

/** The Chronicle's number in the adventures table's column, which the session's page lets the player change. */
@Composable
fun ChronicleNumberCell(row: AdventureRowState, modifier: Modifier) =
    Text(row.number, modifier.semantics { contentDescription = row.numberLabel }, style = tabular())

/** The tag of the field, and of what it says of text that is no number a Chronicle can have. */
const val CHRONICLE_NUMBER = "chronicle-number"
const val CHRONICLE_NUMBER_REFUSED = "chronicle-number-refused"

private const val FIELD_LABEL = "Chronicle number"
private val WIDTH = 120.dp
private val LARGE_WIDTH = 200.dp

package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.record.wealth.AccessLink
import io.github.scooper4711.chroniclekeeper.screens.AccessLinkRow
import io.github.scooper4711.chroniclekeeper.screens.LinkPickerScreen
import io.github.scooper4711.chroniclekeeper.screens.LinkPickerState
import io.github.scooper4711.chroniclekeeper.screens.LinkPickerText

/** The ledger's link picker, which `WealthSection` provides for the slot to draw. */
val LocalLinkPicker = compositionLocalOf<LinkPickerScreen?> { null }

/**
 * Chooses the boon or the Chronicle Sheet that makes a purchase legal (`AccessLinkPicker`, R5.10), in a dialog over
 * the page. `onClose` is called once the picker has closed: a choice made, Cancel, or the purchase gone.
 */
@Composable
fun LinkPicker(characterId: String, purchaseId: String, onClose: () -> Unit) {
    val screen = LocalLinkPicker.current ?: return
    LaunchedEffect(screen, characterId, purchaseId) { screen.open(characterId, purchaseId) }
    DisposableEffect(screen) { onDispose { screen.close() } }
    val state by screen.state.collectAsStateWithLifecycle()
    var wasShown by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state != null) wasShown = true else if (wasShown) onClose()
    }
    state?.let { shown -> LinkPickerDialog(shown, screen) }
}

@Composable
private fun LinkPickerDialog(state: LinkPickerState, screen: LinkPickerScreen) {
    Dialog(onDismissRequest = screen::close) {
        Surface(
            Modifier.widthIn(max = DIALOG_MAX_WIDTH.dp).heightIn(max = DIALOG_MAX_HEIGHT.dp).testTag(LINK_PICKER),
            shape = MaterialTheme.shapes.large
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    TextButton(screen::close, Modifier.testTag(LINK_PICKER_CANCEL)) { Text(LinkPickerText.CANCEL) }
                }
                Controls(state, screen)
                OptionList(state, screen)
            }
        }
    }
    state.moveQuestion?.let { question -> MoveQuestion(question, screen) }
}

@Composable
private fun Controls(state: LinkPickerState, screen: LinkPickerScreen) {
    val kinds = listOf(
        AccessLink.Kind.Boon to LinkPickerText.BOONS,
        AccessLink.Kind.Chronicle to LinkPickerText.CHRONICLES
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        kinds.forEachIndexed { index, (kind, label) ->
            SegmentedButton(
                selected = state.picking.kind == kind,
                onClick = { screen.setKind(kind) },
                shape = SegmentedButtonDefaults.itemShape(index, kinds.size)
            ) { Text(label) }
        }
    }
    // The text is kept here, as it is typed: the screen's copy comes back through the store's lane, a beat late.
    var search by rememberSaveable { mutableStateOf(state.picking.search) }
    OutlinedTextField(
        value = search,
        onValueChange = {
            search = it
            screen.setSearch(it)
        },
        modifier = Modifier.fillMaxWidth().testTag(LINK_PICKER_SEARCH),
        placeholder = { Text(LinkPickerText.SEARCH) },
        singleLine = true
    )
    Text(state.note, style = MaterialTheme.typography.bodySmall, color = quiet())
}

@Composable
private fun OptionList(state: LinkPickerState, screen: LinkPickerScreen) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        state.emptyText?.let { text -> item { Text(text, color = quiet()) } }
        for (group in state.groups) {
            item(key = "group-${group.characterName}") {
                Text(
                    group.characterName, Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelLarge, color = quiet()
                )
            }
            items(group.rows, key = { it.option.id }) { row -> OptionRow(row) { screen.pick(row.option) } }
        }
    }
}

/** One boon or Chronicle Sheet, dimmed when choosing it takes it from another purchase. */
@Composable
private fun OptionRow(row: AccessLinkRow, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = row.hint, role = Role.Button, onClick = onPick)
            .padding(vertical = 6.dp).testTag(linkOptionTag(row.option.id)),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.option.title, color = if (row.hint == null) MaterialTheme.colorScheme.onSurface else quiet())
            row.option.day?.let { day ->
                Text(
                    rememberDayFormats().abbreviated.format(day),
                    style = MaterialTheme.typography.bodySmall,
                    color = quiet()
                )
            }
        }
        row.uses?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet()) }
    }
}

@Composable
private fun MoveQuestion(question: String, screen: LinkPickerScreen) {
    AlertDialog(
        onDismissRequest = screen::cancelMove,
        title = { Text(LinkPickerText.MOVE_TITLE) },
        text = { Text(question) },
        confirmButton = {
            TextButton(screen::confirmMove, Modifier.testTag(LINK_PICKER_MOVE)) { Text(LinkPickerText.MOVE) }
        },
        dismissButton = { TextButton(screen::cancelMove) { Text(LinkPickerText.CANCEL) } }
    )
}

fun linkOptionTag(optionId: String): String = "ledger.link.option.$optionId"

const val LINK_PICKER = "ledger.link"
const val LINK_PICKER_CANCEL = "ledger.link.cancel"
const val LINK_PICKER_SEARCH = "ledger.link.search"
const val LINK_PICKER_MOVE = "ledger.link.move"

private const val DIALOG_MAX_WIDTH = 560
private const val DIALOG_MAX_HEIGHT = 640

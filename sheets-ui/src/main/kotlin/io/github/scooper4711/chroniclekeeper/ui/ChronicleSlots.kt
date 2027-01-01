package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.record.sheets.SheetField
import io.github.scooper4711.chroniclekeeper.screens.ChronicleScreen
import io.github.scooper4711.chroniclekeeper.screens.SheetConfirmationState
import java.time.Instant

/** What the confirmation does: type in a field, choose the day played, Keep, or Cancel (`SheetConfirmation`). */
class SheetConfirmationActions(
    val type: (field: SheetField, text: String) -> Unit,
    val setDay: (day: Instant) -> Unit,
    val keep: () -> Unit,
    val cancel: () -> Unit
)

/**
 * The confirmation screen (`SheetConfirmation`): the sheet's page beside the fields the user types its values into,
 * and Keep and Cancel. The app draws `SheetConfirmation`; the tests may draw the placeholder.
 */
typealias ChronicleConfirmationSlot = @Composable (
    state: SheetConfirmationState, actions: SheetConfirmationActions
) -> Unit

/** The slot the app and the tests draw the confirmation with. */
object ChronicleSlots {
    /** The candidate's title and a Keep and a Cancel button; they do what the real confirmation's do. */
    val Placeholder: ChronicleConfirmationSlot = { state, actions ->
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(state.adventure, Modifier.testTag(CONFIRMATION_TITLE))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = actions.cancel, Modifier.testTag(CONFIRMATION_CANCEL)) { Text(state.cancelText) }
                Button(
                    onClick = actions.keep, enabled = state.canKeep, modifier = Modifier.testTag(CONFIRMATION_KEEP)
                ) { Text(state.keepText) }
            }
        }
    }

    /** What the app draws: the confirmation screen. */
    val App: ChronicleConfirmationSlot = { state, actions -> SheetConfirmation(state, actions) }
}

/**
 * The confirmation over whatever page is shown, as the Swift's full-screen cover (`sheetConfirmation`): a session's
 * sheet, or a new one from "Add Chronicle...". Shown while the screen holds one; Back is Cancel.
 */
@Composable
fun ChronicleConfirmationHost(screen: ChronicleScreen, slot: ChronicleConfirmationSlot) {
    val state = screen.confirmation.collectAsStateWithLifecycle().value ?: return
    val actions = SheetConfirmationActions(screen::type, screen::setDay, screen::keep, screen::cancel)
    // Drawn edge to edge with the safe area as padding, the keyboard's included: the browser's imePadding doesn't reach
    // a dialog's window, and the fields sit low on a phone.
    val properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    Dialog(onDismissRequest = screen::cancel, properties = properties) {
        Surface(Modifier.fillMaxSize().testTag(CONFIRMATION)) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) { slot(state, actions) }
        }
    }
}

const val CONFIRMATION = "chronicle-confirmation"
const val CONFIRMATION_TITLE = "chronicle-confirmation-title"
const val CONFIRMATION_KEEP = "sheet-keep"
const val CONFIRMATION_CANCEL = "sheet-cancel"

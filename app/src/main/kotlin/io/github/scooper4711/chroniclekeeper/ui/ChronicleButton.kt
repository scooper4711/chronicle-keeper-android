package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageScreen
import io.github.scooper4711.chroniclekeeper.screens.ChronicleButtonState
import io.github.scooper4711.chroniclekeeper.screens.ChronicleItem
import io.github.scooper4711.chroniclekeeper.screens.ChronicleSheetState

/** The buttons beside the adventures' titles, by session, and what a tap does: open the session's page. */
class ChronicleButtons(val buttons: Map<String, ChronicleButtonState>, val onOpen: (sessionId: String) -> Unit)

/** Set by the adventures table; null draws no button (the session page has the sheet's own section). */
val LocalChronicleButtons = compositionLocalOf<ChronicleButtons?> { null }

/**
 * A session's chronicle sheet as a small button beside the adventure's title (`ChronicleButton`). While the sheet has
 * warnings the user hasn't cleared, it is the warning's sign (R1.12). The Swift's button is the sheet's menu; here a
 * tap opens the session's page, where the menu is, and the warning is read.
 */
@Composable
fun ChronicleButton(sessionId: String, chronicle: ChronicleButtons, modifier: Modifier = Modifier) {
    val state = chronicle.buttons[sessionId] ?: ChronicleButtonState(isAttached = false, hasWarnings = false)
    val (icon, tint) = when (state.kind) {
        ChronicleButtonState.Kind.Warning -> Icons.Default.Warning to MaterialTheme.colorScheme.tertiary
        ChronicleButtonState.Kind.Attached -> Icons.Default.Check to MaterialTheme.colorScheme.onSurfaceVariant
        ChronicleButtonState.Kind.Add -> Icons.Default.Add to MaterialTheme.colorScheme.onSurfaceVariant
    }
    // TalkBack says the label once; the help is the long press's, as the Swift's `.help`.
    Explained(state.help, modifier) {
        IconButton(
            onClick = { chronicle.onOpen(sessionId) },
            Modifier.size(BUTTON_SIDE).testTag(chronicleButtonTag(sessionId))
                .semantics { contentDescription = state.label }
        ) { Icon(icon, contentDescription = null, Modifier.size(ICON_SIDE), tint = tint) }
    }
}

/**
 * "Add Chronicle..." in the adventures section's title (`AddChronicleMenu`): a sheet for a session paizo.com doesn't
 * list yet, attached and confirmed like any other (R1.14).
 */
@Composable
fun AddChronicleButton(characterId: String, screen: CharacterPageScreen, modifier: Modifier = Modifier) {
    var isOpen by rememberSaveable(characterId) { mutableStateOf(false) }
    val sources = rememberSheetSources(screen) { screen.chronicle.addChronicle(characterId, it) }
    Box(modifier) {
        OutlinedButton(onClick = { isOpen = true }, Modifier.testTag(ADD_CHRONICLE)) {
            Text(ChronicleSheetState.NO_SHEET)
        }
        ChronicleItems(ChronicleItem.adding(sources.hasCamera), isOpen, onDismiss = { isOpen = false }) { item ->
            isOpen = false
            sources.open(item)
        }
    }
}

fun chronicleButtonTag(sessionId: String): String = "chronicle-button.$sessionId"

const val ADD_CHRONICLE = "add-chronicle"
private val BUTTON_SIDE = 36.dp
private val ICON_SIDE = 18.dp

package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.PlayedAsChoice
import io.github.scooper4711.chroniclekeeper.screens.PlayedAsState

/**
 * Who played the session (`PlayedAsMenu`): the character, or a pregen of one of the adventure's levels (R2.13), as
 * the track menu beside it is drawn.
 */
@Composable
fun PlayedAsMenu(sessionId: String, playedAs: PlayedAsState, choose: (level: Int?) -> Unit) {
    var isOpen by rememberSaveable(sessionId) { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { isOpen = true },
            modifier = Modifier.testTag(PLAYED_AS),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            Text(playedAs.label, maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (choice in playedAs.choices) {
                PlayedAsItem(choice) {
                    isOpen = false
                    choose(choice.level)
                }
            }
        }
    }
}

@Composable
private fun PlayedAsItem(choice: PlayedAsChoice, onChoose: () -> Unit) {
    DropdownMenuItem(
        text = { Text(choice.text) },
        leadingIcon = {
            if (choice.isChecked) {
                Icon(Icons.Default.Check, contentDescription = null)
            } else {
                Box(Modifier.width(24.dp))
            }
        },
        onClick = onChoose,
        modifier = Modifier.testTag(playedAsChoiceTag(choice.text))
            .semantics { selected = choice.isChecked }
    )
}

/** The menu's button, the Swift's `played-as`. */
const val PLAYED_AS = "session.played-as"

/** The tag of one choice, `session.played-as.<choice>`. */
fun playedAsChoiceTag(choice: String): String = "$PLAYED_AS.$choice"

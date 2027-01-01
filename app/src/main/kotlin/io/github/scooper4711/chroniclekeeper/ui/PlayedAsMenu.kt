package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.scooper4711.chroniclekeeper.screens.PlayedAsState

/**
 * Who played the session (`PlayedAsMenu`): the character, or a pregen of one of the levels offered (R2.13).
 */
@Composable
fun PlayedAsMenu(sessionId: String, playedAs: PlayedAsState, choose: (level: Int?) -> Unit) {
    var isOpen by rememberSaveable(sessionId) { mutableStateOf(false) }
    Box {
        ChoiceButton(playedAs.label, Modifier.testTag(PLAYED_AS)) { isOpen = true }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (choice in playedAs.choices) {
                ChoiceItem(choice.text, choice.isChecked, Modifier.testTag(playedAsChoiceTag(choice.text))) {
                    isOpen = false
                    choose(choice.level)
                }
            }
        }
    }
}

/** The menu's button, the Swift's `played-as`. */
const val PLAYED_AS = "session.played-as"

/** The tag of one choice, `session.played-as.<choice>`. */
fun playedAsChoiceTag(choice: String): String = "$PLAYED_AS.$choice"

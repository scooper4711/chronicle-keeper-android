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
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.screens.CreditTimingState

/**
 * When a credit given to a 1st-level character below the adventure's range applies (`CreditTimingMenu`, R2.13): now,
 * or held until the level it would wait for, drawn as the "Played As" menu above it is.
 */
@Composable
fun CreditTimingMenu(sessionId: String, timing: CreditTimingState, choose: (CreditTiming) -> Unit) {
    var isOpen by rememberSaveable(sessionId) { mutableStateOf(false) }
    Box {
        ChoiceButton(timing.label, Modifier.testTag(CREDIT_TIMING)) { isOpen = true }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (choice in timing.choices) {
                ChoiceItem(choice.text, choice.isChecked, Modifier.testTag(creditTimingChoiceTag(choice.timing))) {
                    isOpen = false
                    choose(choice.timing)
                }
            }
        }
    }
}

/** The menu's button, the Swift's `credit-timing`. */
const val CREDIT_TIMING = "session.credit-timing"

/** The tag of one choice, `session.credit-timing.<raw value>`. */
fun creditTimingChoiceTag(timing: CreditTiming): String = "$CREDIT_TIMING.${timing.rawValue}"

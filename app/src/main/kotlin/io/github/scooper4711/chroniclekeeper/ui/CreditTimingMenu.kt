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
import io.github.scooper4711.chroniclekeeper.record.wealth.CreditTiming
import io.github.scooper4711.chroniclekeeper.screens.CreditTimingChoice
import io.github.scooper4711.chroniclekeeper.screens.CreditTimingState

/**
 * When a credit given to a 1st-level character below the adventure's range applies (`CreditTimingMenu`, R2.13): now,
 * or held until the level it would wait for, drawn as the "Played As" menu above it is.
 */
@Composable
fun CreditTimingMenu(sessionId: String, timing: CreditTimingState, choose: (CreditTiming) -> Unit) {
    var isOpen by rememberSaveable(sessionId) { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { isOpen = true },
            modifier = Modifier.testTag(CREDIT_TIMING),
            contentPadding = PaddingValues(horizontal = 4.dp)
        ) {
            Text(timing.label, maxLines = 1)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (choice in timing.choices) {
                CreditTimingItem(choice) {
                    isOpen = false
                    choose(choice.timing)
                }
            }
        }
    }
}

@Composable
private fun CreditTimingItem(choice: CreditTimingChoice, onChoose: () -> Unit) {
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
        modifier = Modifier.testTag(creditTimingChoiceTag(choice.timing))
            .semantics { selected = choice.isChecked }
    )
}

/** The menu's button, the Swift's `credit-timing`. */
const val CREDIT_TIMING = "session.credit-timing"

/** The tag of one choice, `session.credit-timing.<raw value>`. */
fun creditTimingChoiceTag(timing: CreditTiming): String = "$CREDIT_TIMING.${timing.rawValue}"

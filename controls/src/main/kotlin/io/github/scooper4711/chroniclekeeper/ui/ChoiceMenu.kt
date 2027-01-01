package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A fact the user can change, as an outlined button with a menu's arrow (`ChoiceLabel`, `choiceButton`). Between facts
 * that can't be changed, a menu's plain text reads as one of them.
 */
@Composable
fun ChoiceButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    // The room above and below shows only at large font sizes: at the usual ones the button's least height is more.
    val room = PaddingValues(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)
    OutlinedButton(onClick, modifier, contentPadding = room) {
        Text(label, Modifier.weight(1f, fill = false))
        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
    }
}

/** One choice of a menu, with a check mark on the current one, which the screen reader hears as selected. */
@Composable
fun ChoiceItem(text: String, isChecked: Boolean, modifier: Modifier, onChoose: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = {
            if (isChecked) {
                Icon(Icons.Default.Check, contentDescription = null)
            } else {
                Box(Modifier.width(24.dp))
            }
        },
        onClick = onChoose,
        modifier = modifier.semantics { selected = isChecked }
    )
}

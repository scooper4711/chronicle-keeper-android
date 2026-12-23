package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.screens.Destination
import io.github.scooper4711.chroniclekeeper.screens.LedgerText
import io.github.scooper4711.chroniclekeeper.screens.MenuItem

/** What a choice in a row's menu does: the item itself, or a place chosen under Move To or Sell After. */
class MenuActions(val onItem: (MenuItem) -> Unit, val onPlace: (MenuItem, Destination) -> Unit)

/**
 * A row's menu (`Menu` and `contextMenu`): its items, where the Swift's Move To and Sell After open a menu of their
 * own. Android has no nested menus, so choosing one shows the places in the same menu, over a way back.
 */
@Composable
fun LedgerMenu(purchaseId: String, label: String, items: List<MenuItem>, actions: MenuActions) {
    var isOpen by remember { mutableStateOf(false) }
    var places by remember { mutableStateOf<MenuItem?>(null) }
    IconButton({ isOpen = true }, Modifier.size(LEDGER_MENU_BUTTON.dp).testTag(ledgerMenuTag(purchaseId))) {
        Icon(Icons.Default.MoreVert, contentDescription = label)
    }
    DropdownMenu(isOpen, { isOpen = false; places = null }) {
        val shown = places
        if (shown == null) {
            items.forEach { item ->
                MenuChoice(purchaseId, item) { choose(item, actions, { places = it }) { isOpen = false } }
            }
        } else {
            val exits = PlaceExits(back = { places = null }) { isOpen = false; places = null }
            PlaceChoices(purchaseId, shown, actions, exits)
        }
    }
}

private fun choose(item: MenuItem, actions: MenuActions, showPlaces: (MenuItem) -> Unit, close: () -> Unit) {
    val hasPlaces = item is MenuItem.SellAfter || item is MenuItem.MoveTo || item is MenuItem.MoveSaleTo
    if (hasPlaces) {
        showPlaces(item)
    } else {
        close()
        actions.onItem(item)
    }
}

@Composable
private fun MenuChoice(purchaseId: String, item: MenuItem, onClick: () -> Unit) {
    val title = LedgerText.title(item)
    val color = if (item == MenuItem.Remove) MaterialTheme.colorScheme.error else Color.Unspecified
    DropdownMenuItem(
        text = { Text(title, color = color) }, onClick = onClick,
        modifier = Modifier.testTag(ledgerChoiceTag(purchaseId, title))
    )
}

/** The two ways out of a menu of places: `back` to the row's items, and `done` once a place is chosen. */
private class PlaceExits(val back: () -> Unit, val done: () -> Unit)

@Composable
private fun PlaceChoices(purchaseId: String, item: MenuItem, actions: MenuActions, exits: PlaceExits) {
    val title = LedgerText.title(item)
    DropdownMenuItem(
        text = { Text("\u2039 ${LedgerText.BACK}: $title") }, onClick = exits.back,
        modifier = Modifier.testTag(ledgerChoiceTag(purchaseId, LedgerText.BACK))
    )
    val places = when (item) {
        is MenuItem.SellAfter -> item.places
        is MenuItem.MoveTo -> item.places
        is MenuItem.MoveSaleTo -> item.places
        else -> emptyList()
    }
    // A purchase whose adventure paizo.com no longer lists can't be placed against the others.
    if (places.isEmpty()) DropdownMenuItem(text = { Text(LedgerText.NO_DESTINATION) }, onClick = {}, enabled = false)
    places.forEach { place ->
        DropdownMenuItem(
            text = { Text(place.title) },
            onClick = {
                exits.done()
                actions.onPlace(item, place)
            },
            modifier = Modifier.testTag(ledgerChoiceTag(purchaseId, place.id.ifEmpty { "start" }))
        )
    }
}

private const val LEDGER_MENU_BUTTON = 40

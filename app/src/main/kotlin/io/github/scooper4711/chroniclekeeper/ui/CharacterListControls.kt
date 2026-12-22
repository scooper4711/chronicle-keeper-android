package io.github.scooper4711.chroniclekeeper.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.roster.CharacterSort
import io.github.scooper4711.chroniclekeeper.record.roster.LevelEnds
import io.github.scooper4711.chroniclekeeper.screens.BrowserScreen
import io.github.scooper4711.chroniclekeeper.screens.ChoiceStore
import io.github.scooper4711.chroniclekeeper.screens.ListMenuState
import io.github.scooper4711.chroniclekeeper.screens.SidebarState
import kotlinx.coroutines.Dispatchers

/** The list's search field and its sort and filter menu, above the characters (`searchable`, `CharacterListMenu`). */
@Composable
fun CharacterListBar(browser: BrowserScreen, sidebar: SidebarState) {
    // Read in the frame it was typed in, as the sign-in fields are (`SignInView`): the sidebar comes from the lane.
    val searchText by browser.searchText.collectAsStateWithLifecycle(context = Dispatchers.Main.immediate)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = searchText,
            onValueChange = browser::search,
            modifier = Modifier.weight(1f).testTag(CHARACTER_SEARCH),
            placeholder = { Text(stringResource(R.string.character_search)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchText.isNotEmpty()) {
                    IconButton(onClick = { browser.search("") }) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear_search))
                    }
                }
            },
            singleLine = true,
        )
        CharacterListMenu(browser, sidebar.menu)
    }
}

/** The tags the device tests find the search field and the menu by. */
const val CHARACTER_SEARCH = "characterSearch"
const val CHARACTER_MENU = "characterMenu"

@Composable
private fun CharacterListMenu(browser: BrowserScreen, menu: ListMenuState) {
    var isOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.sort_and_filter)
    val filtered = stringResource(R.string.filtered)
    Box {
        IconButton(
            onClick = { isOpen = true },
            modifier = Modifier.testTag(CHARACTER_MENU).semantics {
                contentDescription = label
                if (menu.isNarrowing) stateDescription = filtered
            },
        ) {
            BadgedBox(badge = { if (menu.isNarrowing) Badge() }) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
            }
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            SortChoices(menu.sort) { browser.sortBy(it); isOpen = false }
            GameChoices(browser, menu)
            LevelChoices(browser, menu) { isOpen = false }
            if (menu.isNarrowing) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.show_all_characters)) },
                    onClick = { browser.clearFilters(); isOpen = false },
                )
            }
        }
    }
}

@Composable
private fun SortChoices(sort: CharacterSort, onSort: (CharacterSort) -> Unit) {
    MenuHeading(stringResource(R.string.sort_by))
    for (choice in CharacterSort.entries) {
        DropdownMenuItem(
            text = { Text(choice.displayName) },
            onClick = { onSort(choice) },
            leadingIcon = { Chosen(choice == sort) },
        )
    }
}

/** One game has nothing to choose between, so the section shows only with two or more. */
@Composable
private fun GameChoices(browser: BrowserScreen, menu: ListMenuState) {
    if (menu.games.isEmpty()) return
    HorizontalDivider()
    MenuHeading(stringResource(R.string.games))
    for (game in menu.games) {
        DropdownMenuItem(
            text = { Text(game.name) },
            onClick = { browser.setShown(game.campaign, !game.isShown) },
            leadingIcon = { Chosen(game.isShown) },
        )
    }
}

/** "From Level" and "To Level", each opening a list of "Any" and 1 to 20; a choice closes the menu, as in the Swift. */
@Composable
private fun LevelChoices(browser: BrowserScreen, menu: ListMenuState, onChosen: () -> Unit) {
    HorizontalDivider()
    MenuHeading(stringResource(R.string.levels))
    LevelChoice(stringResource(R.string.from_level), menu.lowest) { browser.setLowestLevel(it); onChosen() }
    LevelChoice(stringResource(R.string.to_level), menu.highest) { browser.setHighestLevel(it); onChosen() }
}

@Composable
private fun LevelChoice(name: String, level: Int, onChoose: (Int) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val any = stringResource(R.string.any_level)
    val levelName = { value: Int -> if (value == 0) any else value.toString() }
    Box {
        // The room of a check, so the words line up with the sort's and the games'.
        DropdownMenuItem(
            text = { Text("$name: ${levelName(level)}") },
            onClick = { isOpen = true },
            leadingIcon = { Chosen(false) },
        )
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (value in listOf(0) + LevelEnds.LEVELS) {
                DropdownMenuItem(
                    text = { Text(levelName(value)) },
                    onClick = { onChoose(value); isOpen = false },
                    leadingIcon = { Chosen(value == level) },
                )
            }
        }
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** A check beside what is chosen, and the same room beside what isn't, so the words line up. */
@Composable
private fun Chosen(isChosen: Boolean) {
    if (isChosen) Icon(Icons.Default.Check, contentDescription = null) else Spacer(Modifier.size(24.dp))
}

/** The quiet line under the list while a game is hidden or the levels are limited (`HiddenCharactersNote`). */
@Composable
fun HiddenCharactersNote(onShowAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.some_characters_hidden),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onShowAll) { Text(stringResource(R.string.show_all_characters)) }
    }
}

/** In place of the list, when the search and the filters leave no character (`NoMatchingCharacters`). */
@Composable
fun NoMatchingCharacters(onShowAll: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.no_matching_characters), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.no_matching_characters_detail),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onShowAll) { Text(stringResource(R.string.show_all_characters)) }
    }
}

/**
 * Keeps the list's choices in the app's own preferences, under the Swift's keys (R3.10). A value saved as another
 * type reads as missing, so `CharacterListChoices` gives its default.
 */
class PreferenceChoiceStore(context: Context) : ChoiceStore {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun text(key: String): String? = runCatching { preferences.getString(key, null) }.getOrNull()

    override fun number(key: String): Int? =
        if (preferences.contains(key)) runCatching { preferences.getInt(key, 0) }.getOrNull() else null

    override fun setText(key: String, text: String) {
        preferences.edit { putString(key, text) }
    }

    override fun setNumber(key: String, number: Int) {
        preferences.edit { putInt(key, number) }
    }

    private companion object {
        const val FILE = "character-list"
    }
}

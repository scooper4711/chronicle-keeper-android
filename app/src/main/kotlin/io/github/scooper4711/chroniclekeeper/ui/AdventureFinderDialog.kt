package io.github.scooper4711.chroniclekeeper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.AdventureFinderScreen
import io.github.scooper4711.chroniclekeeper.screens.AdventureFinderState
import io.github.scooper4711.chroniclekeeper.screens.EmptyFinder

/**
 * "Who can play...?" (`AdventureFinderView`), over the whole window while it is open: the search field and the
 * campaign filter above the adventures that match, and for the adventure picked, the characters who can play it.
 * Choosing a character shows them in the browser and closes it; "Done" closes it, "Other Adventures" goes back to the
 * list. The covers aren't fetched on Android yet, so an initials badge stands in for each.
 */
@Composable
fun AdventureFinderDialog(finder: AdventureFinderScreen, portraits: PortraitStore) {
    val state by finder.state.collectAsStateWithLifecycle()
    if (!state.isOpen) return
    Dialog(onDismissRequest = finder::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag(FINDER)) { FinderPage(state, finder, portraits) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinderPage(state: AdventureFinderState, finder: AdventureFinderScreen, portraits: PortraitStore) {
    val chosen = state.chosen
    BackHandler(enabled = chosen != null, onBack = finder::chooseOther)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (chosen != null) {
                        TextButton(onClick = finder::chooseOther, Modifier.testTag(OTHER_ADVENTURES)) {
                            Text(stringResource(R.string.other_adventures))
                        }
                    }
                },
                actions = {
                    TextButton(onClick = finder::close, Modifier.testTag(FINDER_DONE)) {
                        Text(stringResource(R.string.done))
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (chosen != null) CandidateList(chosen, finder, portraits) else AdventureList(state, finder, portraits)
        }
    }
}

@Composable
private fun AdventureList(state: AdventureFinderState, finder: AdventureFinderScreen, portraits: PortraitStore) {
    Column(Modifier.fillMaxSize()) {
        Filters(state, finder)
        val nothingYet = state.nothingYet
        if (nothingYet != null) {
            NothingYet(nothingYet)
            return
        }
        if (state.matches.isEmpty()) {
            NoResults(state.question.text)
            return
        }
        LazyColumn(Modifier.fillMaxSize().testTag(FINDER_RESULTS)) {
            items(state.matches, key = { it.id }) { entry ->
                AdventureEntryRow(entry, portraits, Modifier.testTag(finderResultTag(entry.id))) {
                    finder.choose(entry.id)
                }
            }
        }
    }
}

/** The search field, and the campaigns to narrow the list to when the player has characters in several. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(state: AdventureFinderState, finder: AdventureFinderScreen) {
    // The text is kept here, as it is typed: the screen's copy comes back through the store's lane, a beat late.
    var text by rememberSaveable { mutableStateOf(state.question.text) }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                finder.setText(it)
            },
            modifier = Modifier.fillMaxWidth().testTag(FINDER_TEXT),
            singleLine = true,
            label = { Text(AdventureFinderState.TEXT_PROMPT) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, capitalization = KeyboardCapitalization.None)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (choice in state.campaigns) {
                FilterChip(
                    selected = choice.campaign == state.question.campaign,
                    onClick = { finder.setCampaign(choice.campaign) },
                    label = { Text(choice.label) },
                    modifier = Modifier.testTag(finderCampaignTag(choice.label))
                )
            }
        }
        if (state.note.isNotEmpty()) {
            Text(state.note, style = MaterialTheme.typography.bodySmall, color = quiet())
        }
    }
}

/** What the list says when nothing was searched for and there are no adventures (the Swift's "No Adventures Yet"). */
@Composable
private fun NothingYet(empty: EmptyFinder) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp).testTag(FINDER_NOTHING_YET),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(empty.title, style = MaterialTheme.typography.titleMedium)
        Text(empty.description, style = MaterialTheme.typography.bodyMedium, color = quiet())
    }
}

/** What the list says when nothing matches (the system's own "no results" view in the Swift). */
@Composable
private fun NoResults(text: String) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp).testTag(FINDER_NO_RESULTS),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.no_results), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.no_results_for, text), style = MaterialTheme.typography.bodyMedium, color = quiet()
        )
    }
}

const val FINDER = "finder"
const val FINDER_TEXT = "finder.text"
const val FINDER_DONE = "finder.done"
const val FINDER_RESULTS = "finder.results"
const val FINDER_NO_RESULTS = "finder.none"
const val FINDER_NOTHING_YET = "finder.nothingYet"
const val OTHER_ADVENTURES = "finder.other"

fun finderResultTag(adventureId: String): String = "finder.result.$adventureId"

fun finderCampaignTag(label: String): String = "finder.campaign.$label"

fun finderCandidateTag(characterId: String): String = "finder.candidate.$characterId"

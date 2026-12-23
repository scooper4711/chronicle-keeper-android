package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.SettingsFormState

/**
 * What the user adds about a character: starting level, default track, a character sheet and notes
 * (`CharacterSettingsForm`). A refresh never touches these. The Swift's "Use Portrait from Demiplane" is left out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterSettingsForm(page: CharacterPageState, context: PageContext, modifier: Modifier = Modifier) {
    CollapsibleSection(stringResource(R.string.notes_and_corrections), id = SETTINGS_SECTION, modifier = modifier) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (page.settings.showsStartingLevel) StartingLevelField(page, context)
            DefaultTrackField(page, context)
        }
        CharacterSheetRow(page, context)
        NotesField(page, context)
    }
}

@Composable
private fun StartingLevelField(page: CharacterPageState, context: PageContext) {
    val settings = page.settings
    val field = ChoiceFieldContent(
        label = stringResource(R.string.starting_level),
        help = stringResource(R.string.starting_level_help),
        choices = settings.startingLevels.map { stringResource(R.string.level_choice, it) },
        selected = settings.startingLevels.indexOf(settings.startingLevel),
        tag = STARTING_LEVEL
    )
    ChoiceField(field) { context.screen.setStartingLevel(page.id, settings.startingLevels[it]) }
}

@Composable
private fun DefaultTrackField(page: CharacterPageState, context: PageContext) {
    val tracks = SettingsFormState.tracks
    val field = ChoiceFieldContent(
        label = stringResource(R.string.default_track),
        help = stringResource(R.string.default_track_help),
        choices = tracks.map { it.displayName },
        selected = tracks.indexOf(page.settings.defaultTrack),
        tag = DEFAULT_TRACK
    )
    ChoiceField(field) { context.screen.setDefaultTrack(page.id, tracks[it]) }
}

/** What a `ChoiceField` shows: its label and help, the `choices` by name, the `selected` one and the field's tag. */
private data class ChoiceFieldContent(
    val label: String,
    val help: String,
    val choices: List<String>,
    val selected: Int,
    val tag: String
)

/**
 * A menu of choices under its label, with the help the Swift shows on hover below it. `selected` is the choice's
 * place in `choices`; a value the list doesn't have (a starting level an older version saved) shows as empty.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceField(content: ChoiceFieldContent, onChoose: (Int) -> Unit) {
    val (label, help, choices, selected, tag) = content
    var isOpen by rememberSaveable(tag) { mutableStateOf(false) }
    ExposedDropdownMenuBox(isOpen, { isOpen = it }, Modifier.widthIn(max = 280.dp)) {
        OutlinedTextField(
            value = choices.getOrElse(selected) { "" },
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            supportingText = { Text(help) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(isOpen) },
            modifier = Modifier.testTag(tag).menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            choices.forEachIndexed { index, choice ->
                DropdownMenuItem(
                    text = { Text(choice) },
                    onClick = { onChoose(index); isOpen = false },
                    modifier = Modifier.testTag(choiceTag(tag, index))
                )
            }
        }
    }
}

/**
 * The notes, several lines, saved as the user pauses (see `CharacterPageScreen.editNotes`); what waits is saved at
 * once when the page goes. The text is the field's own once it is shown, so a save arriving late never moves the
 * cursor.
 */
@Composable
private fun NotesField(page: CharacterPageState, context: PageContext) {
    var text by rememberSaveable(page.id) { mutableStateOf(page.settings.notes) }
    DisposableEffect(page.id) { onDispose { context.screen.flushNotes() } }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            context.screen.editNotes(page.id, it)
        },
        label = { Text(stringResource(R.string.notes)) },
        minLines = NOTES_LINES,
        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp).testTag(NOTES)
    )
}

/** The section's id, which keeps whether it is folded. */
const val SETTINGS_SECTION = "notes"

/** The tags of the fields the tests find. */
/** The tag of a settings menu's choice: the menu's tag and the choice's place, from 0. */
fun choiceTag(menuTag: String, index: Int): String = "$menuTag.choice.$index"

const val STARTING_LEVEL = "startingLevel"
const val DEFAULT_TRACK = "defaultTrack"
const val NOTES = "notes"

private const val NOTES_LINES = 5

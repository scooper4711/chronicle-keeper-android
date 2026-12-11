package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.models.Track
import io.github.scooper4711.chroniclekeeper.screens.AdventureRowState
import io.github.scooper4711.chroniclekeeper.screens.AdventureSort
import io.github.scooper4711.chroniclekeeper.screens.AdventuresState
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState
import io.github.scooper4711.chroniclekeeper.screens.DayFormats

/**
 * Every session the character has, with the track each one counted on and the XP it gave (`AdventuresTable`),
 * sortable by date or by the order credit was banked. A wide section has the five columns, a narrow one two lines per
 * session (`AdventuresState.WIDE_FROM`).
 *
 * The sort is kept per character across a rotation only: the Swift's `@State` isn't kept at all.
 *
 * The adventures section's title has "Add Chronicle..." (`AddChronicleMenu`) and each row has its sheet's button
 * (`ChronicleButton`), which opens the session's page. The Swift's drop of a PDF on a row has no Android counterpart.
 */
@Composable
fun AdventuresTable(
    page: CharacterPageState,
    context: PageContext,
    onOpenSession: (sessionId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val adventures = page.adventures
    var sort by rememberSaveable(page.id) { mutableStateOf(AdventureSort.Date) }
    val formats = rememberDayFormats()
    val buttons by context.screen.chronicle.buttons.collectAsStateWithLifecycle()
    val chronicle = ChronicleButtons(buttons, onOpenSession)
    CollapsibleSection(
        adventures.title, ADVENTURES_SECTION, modifier,
        trailing = { AddChronicleButton(page.id, context.screen) }
    ) {
        SortChoice(sort) { sort = it }
        val note = adventures.emptyNote
        if (note != null) {
            Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag(NO_SESSIONS))
        } else {
            val actions = RowActions(onOpenSession) { row, track ->
                context.screen.setTrackOverride(row.characterId, row.sessionId, track)
            }
            CompositionLocalProvider(LocalChronicleButtons provides chronicle) {
                Rows(adventures.rows(sort), formats, actions)
            }
        }
    }
}

/** What a row's parts do: open the session's details, and set the track of its session. */
class RowActions(
    val openSession: (sessionId: String) -> Unit,
    val chooseTrack: (row: AdventureRowState, track: Track?) -> Unit
)

/** The rows, as columns where the section is wide and as two lines each where it is not. */
@Composable
private fun Rows(rows: List<AdventureRowState>, formats: DayFormats, actions: RowActions) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val isWide = AdventuresState.isWide(maxWidth.value.toInt())
        // Not lazy: a character has tens of sessions, and the page around it scrolls.
        Column(verticalArrangement = Arrangement.spacedBy(ROW_SPACING)) {
            if (isWide) ColumnHeader()
            rows.forEachIndexed { position, row ->
                // Keyed by the session, so a change of sort moves each row's state (an open menu) with it.
                key(row.sessionId) {
                    HorizontalDivider()
                    if (isWide) {
                        WideRow(position, row, formats, actions)
                    } else {
                        CompactRow(position, row, formats, actions)
                    }
                }
            }
        }
    }
}

/** Date or Level, one chosen (`SortChoice`); TalkBack reads the group as "Sort". */
@Composable
private fun SortChoice(sort: AdventureSort, onChoose: (AdventureSort) -> Unit) {
    val label = stringResource(R.string.sort)
    val choices = AdventureSort.entries
    SingleChoiceSegmentedButtonRow(Modifier.semantics { contentDescription = label }) {
        choices.forEachIndexed { index, choice ->
            SegmentedButton(
                selected = choice == sort,
                onClick = { onChoose(choice) },
                shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                modifier = Modifier.testTag(sortTag(choice))
            ) { Text(choice.displayName) }
        }
    }
}

@Composable
fun rememberDayFormats(): DayFormats =
    remember { DayFormats(DatePatterns.abbreviatedDay(), DatePatterns.monthAndDay()) }

/** The section's id, which keeps whether it is folded. */
const val ADVENTURES_SECTION = "adventures"

/** The tag of the note a character without sessions shows. */
const val NO_SESSIONS = "adventure.none"

/** The tag of a sort button, `adventure.sort.<name>`. */
fun sortTag(sort: AdventureSort): String = "adventure.sort.${sort.name}"

/** The tag of the row at `position` (0 is the first shown), `adventure.row.<position>`. */
fun adventureRowTag(position: Int): String = "adventure.row.$position"

private val ROW_SPACING = 8.dp

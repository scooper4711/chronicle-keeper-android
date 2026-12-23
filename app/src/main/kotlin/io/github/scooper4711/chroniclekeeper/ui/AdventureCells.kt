package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.AdventureRowState
import io.github.scooper4711.chroniclekeeper.screens.DayFormats
import io.github.scooper4711.chroniclekeeper.screens.TrackChoice
import kotlinx.coroutines.launch

// The pieces of a session's row (`AdventureCells`), shared by the five columns and the two lines.

/**
 * The date. One paizo.com didn't give is marked with an info symbol (the asterisk already marks held Chronicles in
 * the level) and says why on a tap, a long press and to TalkBack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateCell(position: Int, row: AdventureRowState, formats: DayFormats, modifier: Modifier) {
    val explanation = row.dateExplanation
    if (explanation == null) {
        Text(row.dayText(formats), modifier, style = tabular())
        return
    }
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { RichTooltip { Text(explanation) } },
        state = state,
        modifier = modifier
    ) {
        Row(
            Modifier.testTag(dateInfoTag(position))
                .clickable(role = Role.Button) { scope.launch { state.show() } }
                .semantics(mergeDescendants = true) {
                    contentDescription = row.dateLabel(formats)
                    stateDescription = explanation
                },
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(row.dayText(formats), style = tabular())
            Icon(Icons.Default.Info, contentDescription = null, Modifier.size(14.dp), tint = quiet())
        }
    }
}

/** "3", or "3*" for a held Chronicle, which says why on a long press and to TalkBack. */
@Composable
fun LevelCell(row: AdventureRowState, modifier: Modifier) {
    Explained(row.level.help, modifier) {
        Text(row.level.text, Modifier.semantics { contentDescription = row.level.label }, style = tabular())
    }
}

/**
 * The adventure's title, which opens the session's details, with the small line under it. A session paizo.com doesn't
 * list yet is in another color, says so under its title and has a badge (R1.14).
 */
@Composable
fun TitleBlock(position: Int, row: AdventureRowState, formats: DayFormats, actions: RowActions) {
    val opens = stringResource(R.string.shows_session_details)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Top) {
        Column(
            Modifier.clickable(onClickLabel = opens, role = Role.Button) { actions.openSession(row.sessionId) }
                .testTag(adventureTitleTag(position)),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val ink = if (row.isReported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            Text(row.title, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            row.status(formats)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet()) }
        }
        for (badge in row.badges) SessionBadge(badge)
        ClaimSparkle(row.claimable, sessionSparkleTag(position))
        LocalChronicleButtons.current?.let { ChronicleButton(row.sessionId, it) }
    }
}

/** "Scenario · 4 XP · 2 Rep", small and gray under the title in the columns. */
@Composable
fun CaptionText(row: AdventureRowState) {
    Explained(row.captionHelp) {
        Text(row.caption, style = tabular(MaterialTheme.typography.bodySmall), color = quiet())
    }
}

/** The track the session counted on, with a menu to correct it: "Work It Out" or a track, the current one checked. */
@Composable
fun TrackMenu(position: Int, row: AdventureRowState, actions: RowActions, modifier: Modifier) {
    var isOpen by rememberSaveable(row.sessionId) { mutableStateOf(false) }
    Box(modifier) {
        Explained(row.track.help) {
            TextButton(
                onClick = { isOpen = true },
                modifier = Modifier.testTag(trackButtonTag(position)),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                Text(row.track.label, maxLines = 1)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            for (choice in row.track.choices) {
                TrackChoiceItem(position, choice) {
                    isOpen = false
                    actions.chooseTrack(row, choice.track)
                }
            }
        }
    }
}

@Composable
private fun TrackChoiceItem(position: Int, choice: TrackChoice, onChoose: () -> Unit) {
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
        modifier = Modifier.testTag(trackChoiceTag(position, choice.text))
            .semantics { selected = choice.isChecked }
    )
}

/**
 * "10/12" with a short bar, matching the header's level summary but sized for a table row; a dash alone for a held
 * Chronicle that hasn't applied yet.
 */
@Composable
fun ProgressCell(
    row: AdventureRowState,
    modifier: Modifier,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    color: Color = Color.Unspecified
) {
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = row.progress.label },
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(row.progress.text, style = tabular(style), color = color)
        if (row.progress.isApplied) {
            LinearProgressIndicator(
                progress = { row.progress.fraction.toFloat() },
                modifier = Modifier.width(PROGRESS_BAR.dp)
            )
        }
    }
}

/** What the Swift says on a hover, for a touch screen: a long press shows it, and TalkBack gets it elsewhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Explained(help: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (help.isEmpty()) {
        Box(modifier) { content() }
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { RichTooltip { Text(help) } },
        state = rememberTooltipState(),
        modifier = modifier,
        content = content
    )
}

/** The text style with digits of one width, so numbers line up (the Swift's `monospacedDigit`). */
@Composable
fun tabular(base: TextStyle = MaterialTheme.typography.bodyMedium): TextStyle =
    base.copy(fontFeatureSettings = TABULAR_DIGITS)

/** The gray of small, secondary text (the Swift's `quiet`). */
@Composable
fun quiet(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** The tag of an inferred date's info button, `adventure.date.<position>`. */
fun dateInfoTag(position: Int): String = "adventure.date.$position"

/** The tag of the title that opens the session, `adventure.title.<position>`. */
fun adventureTitleTag(position: Int): String = "adventure.title.$position"

/** The tag of the track menu's button, `adventure.track.<position>`. */
fun trackButtonTag(position: Int): String = "adventure.track.$position"

/** The tag of one choice of the track menu, `adventure.track.<position>.<choice>`. */
fun trackChoiceTag(position: Int, choice: String): String = "adventure.track.$position.$choice"

private const val PROGRESS_BAR = 70

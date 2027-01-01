package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.AdventureRowState
import io.github.scooper4711.chroniclekeeper.screens.DayFormats

// The two layouts of a session (`AdventureRow`, `CompactAdventureRow`), made of the cells in AdventureCells.

/** The six column titles; "No." and "Lv" say what they are for TalkBack (the Swift's help). */
@Composable
fun ColumnHeader() {
    val numberHelp = stringResource(R.string.column_number_help)
    val levelHelp = stringResource(R.string.column_level_help)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP)) {
        HeaderText(R.string.column_date, Modifier.width(DATE_WIDTH))
        HeaderText(R.string.column_number, Modifier.width(NUMBER_WIDTH).semantics { contentDescription = numberHelp })
        HeaderText(R.string.column_level, Modifier.width(LEVEL_WIDTH).semantics { contentDescription = levelHelp })
        HeaderText(R.string.column_adventure, Modifier.weight(1f))
        HeaderText(R.string.column_track, Modifier.width(TRACK_WIDTH))
        HeaderText(R.string.column_progress, Modifier.width(PROGRESS_WIDTH))
    }
}

@Composable
private fun HeaderText(title: Int, modifier: Modifier) = Text(
    stringResource(title), modifier, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onSurfaceVariant
)

/**
 * One session as a row: when and at what level it was played, what it was (its kind, XP and reputation in small gray
 * text under the title, which gets the room), how it counted, and a menu to correct its track.
 */
@Composable
fun WideRow(position: Int, row: AdventureRowState, formats: DayFormats, actions: RowActions) {
    Row(
        Modifier.fillMaxWidth().testTag(adventureRowTag(position)),
        horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DateCell(position, row, formats, Modifier.width(DATE_WIDTH))
        ChronicleNumberCell(row, Modifier.width(NUMBER_WIDTH))
        LevelCell(row, Modifier.width(LEVEL_WIDTH))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TitleBlock(position, row, row.status(formats), actions)
            CaptionText(row)
        }
        TrackMenu(position, row, actions, Modifier.width(TRACK_WIDTH))
        ProgressCell(row, Modifier.width(PROGRESS_WIDTH))
    }
}

/** One session on two lines, for narrow screens: the adventure, then its date, level, kind, reputation, track, XP. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompactRow(position: Int, row: AdventureRowState, formats: DayFormats, actions: RowActions) {
    Column(
        Modifier.fillMaxWidth().testTag(adventureRowTag(position)),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TitleBlock(position, row, row.statusWithNumber(formats), actions)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            DateCell(position, row, formats, Modifier)
            Labeled(R.string.column_level) { LevelCell(row, Modifier) }
            Text(row.kind)
            Labeled(R.string.reputation_short) { Text(row.reputation, style = tabular()) }
            TrackMenu(position, row, actions, Modifier)
            XpAwarded(row)
        }
        ProgressCell(row, Modifier, MaterialTheme.typography.bodySmall, quiet())
    }
}

/** "Lv 3": a small word before a value. */
@Composable
private fun Labeled(label: Int, value: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label))
        value()
    }
}

/** "4 XP", with "(4 lost)" after the XP when some didn't count. */
@Composable
private fun XpAwarded(row: AdventureRowState) {
    Explained(row.xp.help) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(row.xp.text, style = tabular())
            row.xp.lostNote?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = quiet()) }
            Text(stringResource(R.string.xp_short))
        }
    }
}

private val DATE_WIDTH: Dp = 120.dp
private val NUMBER_WIDTH: Dp = 36.dp
private val LEVEL_WIDTH: Dp = 36.dp
private val TRACK_WIDTH: Dp = 104.dp
private val PROGRESS_WIDTH: Dp = 80.dp
private val COLUMN_GAP: Dp = 12.dp

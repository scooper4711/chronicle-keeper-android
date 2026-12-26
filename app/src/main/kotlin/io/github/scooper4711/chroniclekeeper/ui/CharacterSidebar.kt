package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.BrowserScreen
import io.github.scooper4711.chroniclekeeper.screens.CharacterRowState
import io.github.scooper4711.chroniclekeeper.screens.ListNote

/**
 * The search and the menu, then the characters they show, grouped by campaign, then what matched no character
 * (`CharacterSidebar`).
 */
@Composable
fun CharacterSidebar(browser: BrowserScreen, portraits: PortraitStore, modifier: Modifier) {
    val sidebar by browser.sidebar.collectAsStateWithLifecycle()
    Column(modifier) {
        CharacterListBar(browser, sidebar)
        LazyColumn(Modifier.weight(1f).testTag(SIDEBAR)) {
            for (section in sidebar.sections) {
                item(key = "campaign:${section.name}") { SectionHeader(section.name) }
                items(section.rows, key = { it.id }) { row ->
                    CharacterRow(row, portraits, isSelected = row.id == sidebar.selected) { browser.select(row.id) }
                }
            }
            listNote(sidebar.note, browser)
            unmatched(sidebar.unmatched)
        }
    }
}

/** What the list says about the characters it doesn't show, with the way back to them. */
private fun LazyListScope.listNote(note: ListNote, browser: BrowserScreen) {
    when (note) {
        ListNote.SomeHidden -> item(key = "someHidden") { HiddenCharactersNote(browser::clearFilters) }
        ListNote.NoMatches -> item(key = "noMatches") { NoMatchingCharacters(browser::showAllCharacters) }
        ListNote.None -> Unit
    }
}

/** The tag of the sidebar's list, which the tests scroll. */
const val SIDEBAR = "sidebar"

/** The "Not Matched" section, only when something matched no character. */
private fun LazyListScope.unmatched(lines: List<String>) {
    if (lines.isEmpty()) return
    item(key = "notMatched") { SectionHeader(stringResource(R.string.not_matched)) }
    items(lines) { line ->
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(line, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SectionHeader(name: String) {
    Text(
        name,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

/**
 * A character's portrait, name, number and level, and what waits for them (`CharacterRow`). At the largest font sizes
 * the name goes under the portrait, with the row's whole width: beside it, it was cut to a few letters.
 */
@Composable
internal fun CharacterRow(row: CharacterRowState, portraits: PortraitStore, isSelected: Boolean, onClick: () -> Unit) {
    val ground = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val look = Modifier.fillMaxWidth().selectable(selected = isSelected, onClick = onClick).background(ground)
        .padding(horizontal = 16.dp, vertical = 8.dp)
    if (isLargeText()) {
        Column(look, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PortraitView(PortraitLook(row), portraits, side = 36.dp)
            WholeName(row)
            LevelSummary(row)
        }
        return
    }
    Row(look, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        PortraitView(PortraitLook(row), portraits, side = 36.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            NameLine(row)
            LevelSummary(row)
        }
    }
}

/** The name on one line, cut where the badges need the room. */
@Composable
private fun NameLine(row: CharacterRowState) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            row.name, modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Badges(row)
    }
}

/** The name on as many lines as it needs. The badges come after it, on a line of their own where it leaves no room. */
@Composable
private fun WholeName(row: CharacterRowState) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(row.name, style = MaterialTheme.typography.titleMedium)
        Badges(row)
    }
}

@Composable
private fun Badges(row: CharacterRowState) {
    // Still, as a sidebar full of shimmer would be restless.
    row.claimable?.let { summary ->
        SparkleSymbol(Modifier.size(16.dp).semantics { contentDescription = summary }, isStill = true)
    }
    row.unreported?.let { Badge(Icons.Default.Info, it) }
}

/** A small icon that says what it stands for to the screen reader. */
@Composable
private fun Badge(icon: ImageVector, note: String) {
    Icon(
        icon, contentDescription = note, modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.tertiary,
    )
}

/** The number, "Lv 5 · 7/12 XP" and a bar of the way to the next level (`LevelSummary`). */
@Composable
private fun LevelSummary(row: CharacterRowState) {
    val progressLabel = stringResource(R.string.progress_to_level, row.nextLevel)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(row.id, style = MaterialTheme.typography.bodySmall)
        Text(row.levelText, style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { row.progress.toFloat() },
            modifier = Modifier.width(120.dp).semantics { contentDescription = progressLabel },
        )
    }
}

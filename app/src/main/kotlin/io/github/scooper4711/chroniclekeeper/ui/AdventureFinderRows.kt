package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.record.storage.PortraitStore
import io.github.scooper4711.chroniclekeeper.screens.AdventureEntryRowState
import io.github.scooper4711.chroniclekeeper.screens.AdventureFinderScreen
import io.github.scooper4711.chroniclekeeper.screens.CandidateRowState
import io.github.scooper4711.chroniclekeeper.screens.ChosenAdventureState
import io.github.scooper4711.chroniclekeeper.screens.DayFormats

/** An adventure's badge, title, campaign and levels (`AdventureEntryRow`); a tap picks it when `onClick` is given. */
@Composable
fun AdventureEntryRow(
    entry: AdventureEntryRowState,
    portraits: PortraitStore,
    modifier: Modifier = Modifier,
    badgeSide: Dp = 40.dp,
    onClick: (() -> Unit)? = null
) {
    val tappable = if (onClick == null) modifier else modifier.clickable(role = Role.Button, onClick = onClick)
    Row(
        tappable.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The cover's place: covers aren't fetched on Android yet.
        PortraitView(PortraitLook(fileName = "", initials = entry.initials), portraits, badgeSide)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.title)
            Text(entry.details, style = MaterialTheme.typography.bodySmall, color = quiet())
        }
    }
}

/** The adventure, then the characters who can play it, then the rest, dimmed, with the reason they can't. */
@Composable
fun CandidateList(chosen: ChosenAdventureState, finder: AdventureFinderScreen, portraits: PortraitStore) {
    val formats = rememberDayFormats()
    LazyColumn(Modifier.fillMaxWidth().testTag(FINDER_CANDIDATES)) {
        item(key = "adventure") { AdventureEntryRow(chosen.adventure, portraits, badgeSide = 64.dp) }
        item(key = "can") { Header(stringResource(R.string.can_play)) }
        items(chosen.canPlay, key = { "can:" + it.character.id }) { CandidateRow(it, finder, portraits, formats) }
        item(key = "cannot") { Header(stringResource(R.string.cant_play)) }
        items(chosen.cannotPlay, key = { "cannot:" + it.character.id }) {
            CandidateRow(it, finder, portraits, formats)
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary
    )
}

/** A character, and why they can't play when they can't; a tap shows them in the browser. */
@Composable
private fun CandidateRow(
    candidate: CandidateRowState,
    finder: AdventureFinderScreen,
    portraits: PortraitStore,
    formats: DayFormats
) {
    val character = candidate.character
    Row(
        Modifier.fillMaxWidth().testTag(finderCandidateTag(character.id))
            .clickable(role = Role.Button) { finder.choose(candidate) }
            .alpha(if (candidate.canPlay) 1f else DIMMED).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PortraitView(PortraitLook(character), portraits, 36.dp)
        Column(Modifier.weight(1f)) {
            Text(
                character.name, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(character.id, style = MaterialTheme.typography.bodySmall)
            Text(character.levelText, style = MaterialTheme.typography.bodySmall)
        }
        Text(candidate.reason(formats), style = MaterialTheme.typography.bodySmall, color = quiet())
    }
}

/** The Swift's opacity for a character who can't play. */
private const val DIMMED = 0.55f

const val FINDER_CANDIDATES = "finder.candidates"

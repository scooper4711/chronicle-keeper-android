package io.github.scooper4711.chroniclekeeper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.scooper4711.chroniclekeeper.R
import io.github.scooper4711.chroniclekeeper.screens.CharacterPageState

/**
 * Portrait, name, number, campaign and level, with the clock line when sessions are unreported and the sheet's
 * button when the character has a sheet (`CharacterHeader`). The Swift's banner for a level-up and its painted
 * frame are left to the skins.
 */
@Composable
fun CharacterHeader(page: CharacterPageState, context: PageContext, modifier: Modifier = Modifier) {
    HeaderArrangement(modifier.fillMaxWidth(), portrait = { PortraitButton(page, context) }) {
        Identity(page)
        page.unreported?.let { UnreportedLine(it) }
        page.sheet.headerTitle?.let { title ->
            OutlinedButton(onClick = { context.opener.open(page.sheet) }) { Text(title) }
        }
    }
}

/**
 * The portrait with the facts beside it; at the largest font sizes the facts go under it, where a name has the page's
 * width and isn't broken inside its words (the Swift's `arrangement`).
 */
@Composable
internal fun HeaderArrangement(
    modifier: Modifier,
    portrait: @Composable () -> Unit,
    facts: @Composable ColumnScope.() -> Unit
) {
    val gap = Arrangement.spacedBy(16.dp)
    val lines = Arrangement.spacedBy(6.dp)
    if (isLargeText()) {
        Column(modifier, verticalArrangement = gap) {
            portrait()
            Column(verticalArrangement = lines, content = facts)
        }
    } else {
        Row(modifier, horizontalArrangement = gap) {
            portrait()
            Column(Modifier.weight(1f), verticalArrangement = lines, content = facts)
        }
    }
}

/**
 * The name, the campaign and number, and the level, as one heading for the screen reader (the page's title; the
 * tests find it by `CHARACTER_HEADING`).
 */
@Composable
private fun Identity(page: CharacterPageState) {
    val progressLabel = stringResource(R.string.progress_to_level, page.nextLevel)
    Column(
        Modifier.testTag(CHARACTER_HEADING).semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(page.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            page.subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = TABULAR_DIGITS),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(page.levelText, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = TABULAR_DIGITS))
            LinearProgressIndicator(
                progress = { page.progress.toFloat() },
                modifier = Modifier.size(width = 260.dp, height = 4.dp).semantics { contentDescription = progressLabel }
            )
        }
    }
}

/** "Includes 1 session paizo.com doesn't have yet", with a clock, in the accent that marks the unreported. */
@Composable
private fun UnreportedLine(note: String) {
    Row(
        // One node for TalkBack and the tests: the clock says nothing of its own.
        Modifier.testTag(UNREPORTED_TOTALS).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(ClockIcon, contentDescription = null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
        Text(note, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
    }
}

/**
 * The portrait in the header; a tap opens its menu (`PortraitButton`). The Swift says what a click does on hover and
 * while a picture is dragged over it: a touch screen has neither, so the face has a description instead.
 */
@Composable
private fun PortraitButton(page: CharacterPageState, context: PageContext) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var hasClipboardImage by rememberSaveable { mutableStateOf(false) }
    val android = LocalContext.current
    val label = stringResource(if (page.hasPortrait) R.string.change_portrait else R.string.choose_portrait)
    Box {
        Box(
            Modifier.clip(CircleShape).testTag(PORTRAIT_BUTTON)
                .clickable(onClickLabel = label, role = Role.Button) {
                    hasClipboardImage = ClipboardImage.isThere(android)
                    isOpen = true
                }
                .semantics { contentDescription = label }
        ) {
            PortraitView(PortraitLook(page), context.portraits, side = PORTRAIT_SIDE)
        }
        PortraitMenu(
            PortraitMenuOpening(isOpen, hasClipboardImage), page,
            onDismiss = { isOpen = false }, screen = context.screen
        )
    }
}

/** The tag of the clock line of unreported sessions, as the Swift's accessibility identifier. */
const val UNREPORTED_TOTALS = "unreported-totals"

/** The tag of the portrait, which opens the menu. */
const val PORTRAIT_BUTTON = "portraitButton"

private val PORTRAIT_SIDE = 96.dp
